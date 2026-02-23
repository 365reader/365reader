package io.legado.app.help.vip

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import android.util.Base64
import androidx.annotation.Keep
import io.legado.app.constant.AppLog
import io.legado.app.utils.printOnDebug
import splitties.init.appCtx
import java.security.MessageDigest
import java.util.UUID

/**
 * 离线会员管理器
 * 
 * 功能：
 * 1. 生成并管理设备唯一ID
 * 2. 本地存储会员时长（支持离线使用）
 * 3. 购买会员 - 需要与服务器同步
 * 4. 广告观看会员 - 只存本地，不同步（包括开屏、Banner、章节、阅读提醒等所有广告）
 * 5. 数据防篡改机制
 */
@Keep
object OfflineVipManager {
    
    private const val TAG = "OfflineVipManager"
    
    // SharedPreferences配置
    private const val PREFS_NAME = "offline_vip_prefs"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_VIP_EXPIRE_TIME = "vip_expire_time"           // 购买会员过期时间
    private const val KEY_AD_VIP_EXPIRE_TIME = "ad_vip_expire_time"     // 广告观看会员过期时间（仅本地）
    private const val KEY_LAST_SYNC_TIME = "last_sync_time"
    private const val KEY_DATA_SIGNATURE = "data_signature"
    private const val KEY_TODAY_AD_COUNT = "today_ad_count"             // 今日观看广告次数
    private const val KEY_AD_COUNT_DATE = "ad_count_date"               // 广告计数日期（用于凌晨重置）
    
    // 同步间隔（毫秒）- 默认30分钟
    private const val SYNC_INTERVAL = 30 * 60 * 1000L
    
    // 会员状态变更监听器
    private val listeners = mutableListOf<OfflineVipStatusListener>()
    
    /**
     * 会员状态变更监听器接口
     */
    interface OfflineVipStatusListener {
        fun onVipStatusChanged(isVip: Boolean, expireTime: Long, source: VipSource)
    }
    
    /**
     * VIP来源枚举
     */
    enum class VipSource {
        PURCHASED,      // 购买的会员（需同步）
        AD_WATCH,       // 观看广告获得（仅本地，包括所有广告类型）
        SYNCED          // 从服务器同步
    }
    
    private val prefs: SharedPreferences by lazy {
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    
    // ==================== 设备ID管理 ====================
    
    /**
     * 获取设备唯一ID
     */
    @SuppressLint("HardwareIds")
    fun getDeviceId(): String {
        var deviceId = prefs.getString(KEY_DEVICE_ID, null)
        if (deviceId.isNullOrBlank()) {
            deviceId = generateDeviceId()
            prefs.edit().putString(KEY_DEVICE_ID, deviceId).apply()
            AppLog.put("$TAG: 生成新的设备ID: $deviceId")
        }
        return deviceId
    }
    
    /**
     * 生成设备唯一ID
     */
    @SuppressLint("HardwareIds")
    private fun generateDeviceId(): String {
        val sb = StringBuilder()
        
        val androidId = Settings.Secure.getString(
            appCtx.contentResolver, 
            Settings.Secure.ANDROID_ID
        ) ?: ""
        sb.append(androidId)
        sb.append(Build.MANUFACTURER)
        sb.append(Build.MODEL)
        sb.append(Build.BRAND)
        sb.append(Build.FINGERPRINT)
        sb.append(UUID.randomUUID().toString())
        
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val hash = digest.digest(sb.toString().toByteArray())
            hash.joinToString("") { "%02x".format(it) }.take(32)
        } catch (e: Exception) {
            AppLog.put("$TAG: 生成设备ID失败: ${e.message}", e)
            UUID.randomUUID().toString().replace("-", "").take(32)
        }
    }
    
    // ==================== 会员状态检查 ====================
    
    /**
     * 检查本地会员是否有效（购买会员 或 广告观看会员）
     */
    fun isLocalVipValid(): Boolean {
        return isPurchasedVipValid() || isAdVipValid()
    }
    
    /**
     * 检查购买的会员是否有效
     */
    fun isPurchasedVipValid(): Boolean {
        if (!verifyDataIntegrity()) return false
        val expireTime = prefs.getLong(KEY_VIP_EXPIRE_TIME, 0L)
        return expireTime > System.currentTimeMillis()
    }
    
    /**
     * 检查广告观看会员是否有效（仅本地存储）
     * 包括：开屏广告、Banner广告、章节广告、阅读提醒广告等
     */
    fun isAdVipValid(): Boolean {
        if (!verifyDataIntegrity()) return false
        val expireTime = prefs.getLong(KEY_AD_VIP_EXPIRE_TIME, 0L)
        return expireTime > System.currentTimeMillis()
    }
    
    /**
     * 获取购买会员的过期时间
     */
    fun getPurchasedVipExpireTime(): Long {
        if (!verifyDataIntegrity()) return 0L
        return prefs.getLong(KEY_VIP_EXPIRE_TIME, 0L)
    }
    
    /**
     * 获取广告观看会员的过期时间
     */
    fun getAdVipExpireTime(): Long {
        if (!verifyDataIntegrity()) return 0L
        return prefs.getLong(KEY_AD_VIP_EXPIRE_TIME, 0L)
    }
    
    /**
     * 获取本地会员剩余时间（分钟）
     */
    fun getLocalVipRemainingMinutes(): Long {
        val purchasedExpire = getPurchasedVipExpireTime()
        val adExpire = getAdVipExpireTime()
        val expireTime = maxOf(purchasedExpire, adExpire)
        val currentTime = System.currentTimeMillis()
        if (expireTime <= currentTime) return 0L
        return (expireTime - currentTime) / 60000
    }
    
    // ==================== 购买会员管理（需同步） ====================
    
    /**
     * 设置购买会员的过期时间
     */
    fun setPurchasedVipExpireTime(expireTime: Long) {
        prefs.edit()
            .putLong(KEY_VIP_EXPIRE_TIME, expireTime)
            .apply()
        updateDataSignature()
        
        AppLog.put("$TAG: 设置购买会员过期时间: ${formatTime(expireTime)}")
        notifyListeners(isLocalVipValid(), expireTime, VipSource.PURCHASED)
    }
    
    /**
     * 添加购买会员时长（天）
     */
    fun addPurchasedVipDuration(durationDays: Int) {
        val currentExpireTime = getPurchasedVipExpireTime()
        val currentTime = System.currentTimeMillis()
        val durationMillis = durationDays * 24 * 60 * 60 * 1000L
        
        val newExpireTime = if (currentExpireTime > currentTime) {
            currentExpireTime + durationMillis
        } else {
            currentTime + durationMillis
        }
        
        setPurchasedVipExpireTime(newExpireTime)
        AppLog.put("$TAG: 添加购买会员时长 $durationDays 天")
    }
    
    /**
     * 从服务器同步购买会员状态
     */
    fun syncFromServer(serverExpireTime: Long) {
        val localExpireTime = getPurchasedVipExpireTime()
        val finalExpireTime = maxOf(serverExpireTime, localExpireTime)
        
        prefs.edit()
            .putLong(KEY_VIP_EXPIRE_TIME, finalExpireTime)
            .putLong(KEY_LAST_SYNC_TIME, System.currentTimeMillis())
            .apply()
        updateDataSignature()
        
        AppLog.put("$TAG: 从服务器同步，服务器: ${formatTime(serverExpireTime)}，最终: ${formatTime(finalExpireTime)}")
        notifyListeners(isLocalVipValid(), finalExpireTime, VipSource.SYNCED)
    }
    
    // ==================== 广告观看会员管理（仅本地） ====================
    
    /**
     * 获取今日观看广告次数（凌晨自动重置）
     */
    fun getTodayAdCount(): Int {
        val today = getTodayDateString()
        val savedDate = prefs.getString(KEY_AD_COUNT_DATE, null)
        
        // 如果日期不同，说明跨天了，重置计数
        if (savedDate != today) {
            prefs.edit()
                .putString(KEY_AD_COUNT_DATE, today)
                .putInt(KEY_TODAY_AD_COUNT, 0)
                .apply()
            AppLog.put("$TAG: 跨天重置广告计数，日期: $today")
            return 0
        }
        
        return prefs.getInt(KEY_TODAY_AD_COUNT, 0)
    }
    
    /**
     * 增加今日广告观看次数并返回新的次数
     */
    fun incrementTodayAdCount(): Int {
        val today = getTodayDateString()
        val savedDate = prefs.getString(KEY_AD_COUNT_DATE, null)
        
        val currentCount = if (savedDate != today) {
            // 跨天重置
            0
        } else {
            prefs.getInt(KEY_TODAY_AD_COUNT, 0)
        }
        
        val newCount = currentCount + 1
        prefs.edit()
            .putString(KEY_AD_COUNT_DATE, today)
            .putInt(KEY_TODAY_AD_COUNT, newCount)
            .apply()
        
        AppLog.put("$TAG: 今日广告观看次数: $newCount")
        return newCount
    }
    
    /**
     * 获取今日日期字符串（用于判断跨天）
     */
    private fun getTodayDateString(): String {
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            .format(java.util.Date())
    }
    
    /**
     * 添加广告观看会员时长（分钟）
     * 适用于所有广告类型：开屏广告、Banner广告、章节广告、阅读提醒广告等
     * 注意：广告观看会员只存本地，不同步到服务器
     * 
     * @param durationMinutes 时长（分钟）
     */
    fun addAdVipDuration(durationMinutes: Int) {
        val currentExpireTime = getAdVipExpireTime()
        val currentTime = System.currentTimeMillis()
        val durationMillis = durationMinutes * 60 * 1000L
        
        val newExpireTime = if (currentExpireTime > currentTime) {
            currentExpireTime + durationMillis
        } else {
            currentTime + durationMillis
        }
        
        prefs.edit()
            .putLong(KEY_AD_VIP_EXPIRE_TIME, newExpireTime)
            .apply()
        updateDataSignature()
        
        AppLog.put("$TAG: 添加广告观看会员 $durationMinutes 分钟，过期: ${formatTime(newExpireTime)}")
        notifyListeners(isLocalVipValid(), newExpireTime, VipSource.AD_WATCH)
    }
    
    /**
     * 获取广告观看会员剩余分钟数
     */
    fun getAdVipRemainingMinutes(): Long {
        val expireTime = getAdVipExpireTime()
        val currentTime = System.currentTimeMillis()
        if (expireTime <= currentTime) return 0L
        return (expireTime - currentTime) / 60000
    }
    
    // ==================== 同步相关 ====================
    
    /**
     * 检查是否需要同步（仅针对购买会员）
     */
    fun needsSync(): Boolean {
        val lastSyncTime = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)
        return (System.currentTimeMillis() - lastSyncTime) > SYNC_INTERVAL
    }
    
    fun getLastSyncTime(): Long = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)
    
    fun updateSyncTime() {
        prefs.edit().putLong(KEY_LAST_SYNC_TIME, System.currentTimeMillis()).apply()
    }
    
    // ==================== 数据完整性验证 ====================
    
    private fun updateDataSignature() {
        try {
            val dataToSign = buildDataString()
            val signature = generateSignature(dataToSign)
            prefs.edit().putString(KEY_DATA_SIGNATURE, signature).apply()
        } catch (e: Exception) {
            AppLog.put("$TAG: 更新数据签名失败: ${e.message}", e)
        }
    }
    
    private fun verifyDataIntegrity(): Boolean {
        return try {
            val storedSignature = prefs.getString(KEY_DATA_SIGNATURE, null)
            if (storedSignature.isNullOrBlank()) return true
            val expectedSignature = generateSignature(buildDataString())
            storedSignature == expectedSignature
        } catch (e: Exception) {
            false
        }
    }
    
    private fun buildDataString(): String {
        val deviceId = prefs.getString(KEY_DEVICE_ID, "") ?: ""
        val vipExpireTime = prefs.getLong(KEY_VIP_EXPIRE_TIME, 0L)
        val adExpireTime = prefs.getLong(KEY_AD_VIP_EXPIRE_TIME, 0L)
        return "$deviceId|$vipExpireTime|$adExpireTime"
    }
    
    private fun generateSignature(data: String): String {
        val saltedData = "$data|${getDeviceId()}|legado_vip_salt_2024"
        val hash = MessageDigest.getInstance("SHA-256").digest(saltedData.toByteArray())
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }
    
    // ==================== 清理和重置 ====================
    
    fun clearLocalVipData() {
        prefs.edit()
            .remove(KEY_VIP_EXPIRE_TIME)
            .remove(KEY_AD_VIP_EXPIRE_TIME)
            .remove(KEY_DATA_SIGNATURE)
            .apply()
        AppLog.put("$TAG: 本地会员数据已清除")
        notifyListeners(false, 0L, VipSource.PURCHASED)
    }
    
    fun fullReset() {
        prefs.edit().clear().apply()
        AppLog.put("$TAG: 离线会员管理器已完全重置")
    }
    
    // ==================== 监听器管理 ====================
    
    fun addListener(listener: OfflineVipStatusListener) {
        synchronized(listeners) {
            if (!listeners.contains(listener)) listeners.add(listener)
        }
    }
    
    fun removeListener(listener: OfflineVipStatusListener) {
        synchronized(listeners) { listeners.remove(listener) }
    }
    
    private fun notifyListeners(isVip: Boolean, expireTime: Long, source: VipSource) {
        synchronized(listeners) {
            listeners.forEach { it.onVipStatusChanged(isVip, expireTime, source) }
        }
    }
    
    // ==================== 工具方法 ====================
    
    /**
     * 清除所有本地会员数据（用于调试或重置）
     */
    fun clearAllVipData() {
        prefs.edit()
            .remove(KEY_VIP_EXPIRE_TIME)
            .remove(KEY_AD_VIP_EXPIRE_TIME)
            .remove(KEY_LAST_SYNC_TIME)
            .remove(KEY_DATA_SIGNATURE)
            .apply()
        AppLog.put("$TAG: 已清除所有本地会员数据")
        notifyListeners(false, 0L, VipSource.SYNCED)
    }
    
    /**
     * 仅清除购买会员数据
     */
    fun clearPurchasedVipData() {
        prefs.edit()
            .remove(KEY_VIP_EXPIRE_TIME)
            .apply()
        updateDataSignature()
        AppLog.put("$TAG: 已清除购买会员数据")
        notifyListeners(isLocalVipValid(), 0L, VipSource.SYNCED)
    }
    
    private fun formatTime(timestamp: Long): String {
        if (timestamp <= 0) return "无"
        return try {
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
                .format(java.util.Date(timestamp))
        } catch (e: Exception) { timestamp.toString() }
    }
    
    fun getStatusSummary(): String = buildString {
        appendLine("=== 离线会员状态 ===")
        appendLine("设备ID: ${getDeviceId()}")
        appendLine("本地会员有效: ${isLocalVipValid()}")
        appendLine("购买会员过期: ${formatTime(getPurchasedVipExpireTime())}")
        appendLine("广告会员过期: ${formatTime(getAdVipExpireTime())} (仅本地)")
        appendLine("剩余时间: ${getLocalVipRemainingMinutes()} 分钟")
    }
}
