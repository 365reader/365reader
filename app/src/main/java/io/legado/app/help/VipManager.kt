package io.legado.app.help

import androidx.annotation.Keep
import io.legado.app.constant.AppLog
import io.legado.app.help.vip.OfflineVipManager
import io.legado.app.help.vip.VipSyncService
import io.legado.app.network.NetworkClient
import io.legado.app.network.NetworkResult
import io.legado.app.network.dto.VipMemberInfo
import io.legado.app.network.safeApiCall
import io.legado.app.utils.printOnDebug
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

/**
 * 会员管理器
 * 负责会员状态的缓存、查询和验证
 * 
 * 功能：
 * 1. 会员状态缓存 - 减少网络请求，提升性能
 * 2. 会员有效性检查 - 快速判断用户是否为有效会员
 * 3. 会员状态刷新 - 从服务器获取最新会员状态
 * 4. 离线会员支持 - 无网络时使用本地存储的会员状态
 */
@Keep
object VipManager {
    
    private const val TAG = "VipManager"
    
    // 缓存的会员信息
    @Volatile
    private var cachedMemberInfo: VipMemberInfo? = null
    
    // 缓存时间戳（毫秒）
    private val cacheTimestamp = AtomicLong(0L)
    
    // 缓存有效期（5分钟）
    private const val CACHE_VALIDITY_DURATION = 5 * 60 * 1000L
    
    // 广告观看临时VIP过期时间戳（毫秒）
    @Volatile
    private var rewardVipExpireTime: Long = 0L
    
    // 会员状态变更监听器列表
    private val listeners = mutableListOf<VipStatusChangeListener>()
    
    /**
     * 会员状态变更监听器接口
     */
    interface VipStatusChangeListener {
        /**
         * 会员状态发生变化时调用
         * @param memberInfo 最新的会员信息，null表示非会员或获取失败
         */
        fun onVipStatusChanged(memberInfo: VipMemberInfo?)
    }
    
    /**
     * 添加会员状态变更监听器
     */
    fun addListener(listener: VipStatusChangeListener) {
        synchronized(listeners) {
            if (!listeners.contains(listener)) {
                listeners.add(listener)
            }
        }
    }
    
    /**
     * 移除会员状态变更监听器
     */
    fun removeListener(listener: VipStatusChangeListener) {
        synchronized(listeners) {
            listeners.remove(listener)
        }
    }
    
    /**
     * 通知所有监听器会员状态已变更
     */
    private fun notifyListeners(memberInfo: VipMemberInfo?) {
        synchronized(listeners) {
            listeners.forEach { listener ->
                try {
                    listener.onVipStatusChanged(memberInfo)
                } catch (e: Exception) {
                    AppLog.put("通知会员状态监听器失败: ${e.message}", e)
                    e.printOnDebug()
                }
            }
        }
    }
    
    /**
     * 检查缓存是否有效
     * @return true表示缓存有效，false表示缓存已过期或不存在
     */
    private fun isCacheValid(): Boolean {
        val currentTime = System.currentTimeMillis()
        val cachedTime = cacheTimestamp.get()
        return cachedMemberInfo != null && (currentTime - cachedTime) < CACHE_VALIDITY_DURATION
    }
    
    /**
     * 获取会员状态（优先使用缓存）
     * 如果缓存有效，直接返回缓存的会员信息
     * 如果缓存无效，从服务器刷新会员状态
     * 
     * @param forceRefresh 是否强制刷新，默认false
     * @return 会员信息，如果获取失败返回null
     */
    suspend fun getMemberStatus(forceRefresh: Boolean = false): VipMemberInfo? {
        return withContext(Dispatchers.IO) {
            try {
                // 如果不强制刷新且缓存有效，直接返回缓存
                if (!forceRefresh && isCacheValid()) {
                    AppLog.put("$TAG: 使用缓存的会员信息")
                    return@withContext cachedMemberInfo
                }
                
                // 从服务器刷新会员状态
                AppLog.put("$TAG: 从服务器刷新会员状态")
                refreshMemberStatus()
            } catch (e: Exception) {
                AppLog.put("$TAG: 获取会员状态失败: ${e.message}", e)
                e.printOnDebug()
                // 如果获取失败但有缓存，返回缓存（即使已过期）
                cachedMemberInfo
            }
        }
    }
    
    /**
     * 从服务器刷新会员状态
     * 更新缓存并通知监听器
     * 
     * @return 最新的会员信息，如果获取失败返回null
     */
    suspend fun refreshMemberStatus(): VipMemberInfo? {
        return withContext(Dispatchers.IO) {
            try {
                // 检查NetworkClient是否已初始化
                if (!NetworkClient.getInstance().isInitialized()) {
                    AppLog.put("$TAG: NetworkClient未初始化，跳过刷新会员状态")
                    return@withContext cachedMemberInfo
                }
                
                // 检查是否有有效token，没有token时直接返回null（非VIP）
                // 这样可以避免发送无效请求和JSON解析错误
                val authToken = try {
                    io.legado.app.data.appDb.authTokenDao.getAuthToken()
                } catch (e: Exception) {
                    AppLog.put("$TAG: 获取token失败: ${e.message}")
                    null
                }
                
                // 检查token是否存在且有效（非空、未过期）
                if (authToken == null || authToken.accessToken.isBlank() || authToken.isExpired()) {
                    AppLog.put("$TAG: 没有有效token（token为空或已过期），用户为非VIP")
                    cachedMemberInfo = null
                    cacheTimestamp.set(0L)
                    return@withContext null
                }
                
                val vipApi = NetworkClient.getInstance().getVipApi()
                val result = safeApiCall { vipApi.getMemberStatus() }
                
                when (result) {
                    is NetworkResult.Success -> {
                        val memberInfo = result.data
                        // 更新缓存
                        cachedMemberInfo = memberInfo
                        cacheTimestamp.set(System.currentTimeMillis())
                        
                        AppLog.put("$TAG: 会员状态刷新成功 - isVip: ${memberInfo.isVip}, remainingDays: ${memberInfo.remainingDays}")
                        
                        // 通知监听器
                        notifyListeners(memberInfo)
                        
                        memberInfo
                    }
                    is NetworkResult.Error -> {
                        // 检查是否是token无效错误（游客模式或token过期）
                        if (result.message?.contains("token") == true || 
                            result.message?.contains("C105") == true) {
                            AppLog.put("$TAG: Token无效，用户为非VIP")
                            cachedMemberInfo = null
                            cacheTimestamp.set(0L)
                            return@withContext null
                        }
                        AppLog.put("$TAG: 刷新会员状态失败: ${result.message}")
                        null
                    }
                    is NetworkResult.NetworkError -> {
                        AppLog.put("$TAG: 网络错误: ${result.exception.message}")
                        null
                    }
                    is NetworkResult.Loading -> {
                        AppLog.put("$TAG: 正在加载会员状态...")
                        null
                    }
                }
            } catch (e: Exception) {
                // 捕获JSON解析错误等异常，这通常意味着token无效
                if (e.message?.contains("Expected BEGIN_OBJECT") == true ||
                    e.message?.contains("JsonSyntaxException") == true) {
                    AppLog.put("$TAG: 响应解析失败（可能是token无效），用户为非VIP")
                    cachedMemberInfo = null
                    cacheTimestamp.set(0L)
                    return@withContext null
                }
                AppLog.put("$TAG: 刷新会员状态异常: ${e.message}", e)
                e.printOnDebug()
                null
            }
        }
    }
    
    /**
     * 检查用户是否为有效会员
     * 优先使用缓存，如果缓存无效则从服务器刷新
     * 同时检查广告观看临时VIP权益和离线会员状态
     * 
     * @param forceRefresh 是否强制刷新，默认false
     * @return true表示是有效会员，false表示非会员或会员已过期
     */
    suspend fun isValidMember(forceRefresh: Boolean = false): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                // 1. 先检查广告观看临时VIP权益（内存中）
                if (hasRewardVipBenefit()) {
                    AppLog.put("$TAG: 用户拥有广告观看临时VIP权益")
                    return@withContext true
                }
                
                // 2. 检查离线存储的会员状态（支持无网络使用）
                if (OfflineVipManager.isLocalVipValid()) {
                    // 添加详细日志，区分是购买会员还是广告会员
                    val isPurchased = OfflineVipManager.isPurchasedVipValid()
                    val isAdVip = OfflineVipManager.isAdVipValid()
                    AppLog.put("$TAG: 用户拥有本地存储的有效会员 (购买会员:$isPurchased, 广告会员:$isAdVip)")
                    // 如果有网络且需要同步，触发后台同步
                    if (VipSyncService.isNetworkAvailable() && OfflineVipManager.needsSync()) {
                        VipSyncService.triggerSync()
                    }
                    return@withContext true
                }
                
                // 3. 尝试从服务器获取会员状态
                val memberInfo = getMemberStatus(forceRefresh)
                val isValid = memberInfo?.isValid() ?: false
                
                // 4. 如果服务器返回有效会员，同步到本地存储
                if (isValid && memberInfo != null) {
                    val expireTime = parseExpireTime(memberInfo.expireTime)
                    if (expireTime > 0) {
                        OfflineVipManager.syncFromServer(expireTime)
                    }
                }
                
                isValid
            } catch (e: Exception) {
                AppLog.put("$TAG: 检查会员有效性失败: ${e.message}", e)
                e.printOnDebug()
                // 网络异常时，回退到本地存储的会员状态
                OfflineVipManager.isLocalVipValid()
            }
        }
    }
    
    /**
     * 解析过期时间字符串为时间戳
     */
    private fun parseExpireTime(expireTimeStr: String?): Long {
        if (expireTimeStr.isNullOrBlank()) return 0L
        return try {
            val format = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
            format.parse(expireTimeStr)?.time ?: 0L
        } catch (e: Exception) {
            0L
        }
    }
    
    /**
     * 检查会员是否即将过期（剩余天数小于等于7天）
     * 
     * @return true表示会员即将过期，false表示会员未过期或非会员
     */
    suspend fun isExpiringSoon(): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val memberInfo = getMemberStatus()
                memberInfo?.isExpiringSoon() ?: false
            } catch (e: Exception) {
                AppLog.put("$TAG: 检查会员过期状态失败: ${e.message}", e)
                e.printOnDebug()
                false
            }
        }
    }
    
    /**
     * 获取会员剩余天数
     * 
     * @return 剩余天数，如果非会员或获取失败返回null
     */
    suspend fun getRemainingDays(): Long? {
        return withContext(Dispatchers.IO) {
            try {
                val memberInfo = getMemberStatus()
                memberInfo?.remainingDays
            } catch (e: Exception) {
                AppLog.put("$TAG: 获取会员剩余天数失败: ${e.message}", e)
                e.printOnDebug()
                null
            }
        }
    }
    
    /**
     * 获取会员状态描述
     * 
     * @return 会员状态描述文本
     */
    suspend fun getStatusDescription(): String {
        return withContext(Dispatchers.IO) {
            try {
                val memberInfo = getMemberStatus()
                memberInfo?.getStatusDescription() ?: "非会员"
            } catch (e: Exception) {
                AppLog.put("$TAG: 获取会员状态描述失败: ${e.message}", e)
                e.printOnDebug()
                "非会员"
            }
        }
    }
    
    /**
     * 清除会员状态缓存
     * 用于用户登出或需要强制刷新的场景
     */
    fun clearCache() {
        cachedMemberInfo = null
        cacheTimestamp.set(0L)
        AppLog.put("$TAG: 会员状态缓存已清除")
        
        // 通知监听器缓存已清除
        notifyListeners(null)
    }
    
    /**
     * 获取缓存的会员信息（不触发网络请求）
     * 
     * @return 缓存的会员信息，如果缓存不存在返回null
     */
    fun getCachedMemberInfo(): VipMemberInfo? {
        return cachedMemberInfo
    }
    
    /**
     * 手动设置会员信息到缓存
     * 用于支付成功后立即更新会员状态，避免等待服务器同步
     * 
     * @param memberInfo 会员信息
     */
    fun setCachedMemberInfo(memberInfo: VipMemberInfo) {
        cachedMemberInfo = memberInfo
        cacheTimestamp.set(System.currentTimeMillis())
        AppLog.put("$TAG: 手动设置会员信息到缓存")
        
        // 通知监听器
        notifyListeners(memberInfo)
    }
    
    // ==================== 广告观看临时VIP权益相关 ====================
    
    /**
     * 授予广告观看VIP权益
     * 用户观看任意广告后调用此方法（开屏、Banner、章节、阅读提醒等）
     * 同时保存到本地存储，支持离线使用
     * 
     * @param durationMinutes VIP权益时长（分钟）
     */
    fun grantRewardVipBenefit(durationMinutes: Int) {
        val currentTime = System.currentTimeMillis()
        val durationMillis = durationMinutes * 60 * 1000L
        
        // 如果当前已有临时VIP权益且未过期，则在现有基础上累加
        if (rewardVipExpireTime > currentTime) {
            rewardVipExpireTime += durationMillis
            AppLog.put("$TAG: 广告VIP权益累加，新过期时间: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(rewardVipExpireTime))}")
        } else {
            rewardVipExpireTime = currentTime + durationMillis
            AppLog.put("$TAG: 授予广告VIP权益，过期时间: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(rewardVipExpireTime))}")
        }
        
        // 同时保存到本地存储（支持离线使用）
        OfflineVipManager.addAdVipDuration(durationMinutes)
        
        // 通知监听器VIP状态可能已变更
        notifyListeners(cachedMemberInfo)
    }
    
    /**
     * 检查是否拥有广告观看临时VIP权益
     * 同时检查内存缓存和本地持久化存储
     * 
     * @return true表示拥有有效的临时VIP权益
     */
    fun hasRewardVipBenefit(): Boolean {
        // 先检查内存中的过期时间
        val memoryValid = rewardVipExpireTime > System.currentTimeMillis()
        if (memoryValid) {
            val remainingMinutes = (rewardVipExpireTime - System.currentTimeMillis()) / 60000
            AppLog.put("$TAG: 广告VIP权益有效（内存），剩余 $remainingMinutes 分钟")
            return true
        }
        
        // 内存中没有，检查本地持久化存储
        val localValid = OfflineVipManager.isAdVipValid()
        if (localValid) {
            // 从本地存储恢复到内存
            val localExpireTime = OfflineVipManager.getAdVipExpireTime()
            rewardVipExpireTime = localExpireTime
            val remainingMinutes = OfflineVipManager.getAdVipRemainingMinutes()
            AppLog.put("$TAG: 广告VIP权益有效（本地存储恢复），剩余 $remainingMinutes 分钟")
            return true
        }
        
        return false
    }
    
    /**
     * 获取广告观看临时VIP权益剩余时间（分钟）
     * 同时检查内存缓存和本地持久化存储
     * 
     * @return 剩余分钟数，如果没有权益返回0
     */
    fun getRewardVipRemainingMinutes(): Int {
        val currentTime = System.currentTimeMillis()
        
        // 先检查内存中的过期时间
        if (rewardVipExpireTime > currentTime) {
            return ((rewardVipExpireTime - currentTime) / 60000).toInt()
        }
        
        // 内存中没有，检查本地持久化存储
        val localRemainingMinutes = OfflineVipManager.getAdVipRemainingMinutes()
        if (localRemainingMinutes > 0) {
            // 从本地存储恢复到内存
            rewardVipExpireTime = OfflineVipManager.getAdVipExpireTime()
            return localRemainingMinutes.toInt()
        }
        
        return 0
    }
    
    /**
     * 清除广告观看临时VIP权益
     */
    fun clearRewardVipBenefit() {
        rewardVipExpireTime = 0L
        AppLog.put("$TAG: 广告VIP权益已清除")
    }
}
