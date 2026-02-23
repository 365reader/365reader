package io.legado.app.help.vip

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.annotation.Keep
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.help.VipManager
import io.legado.app.network.NetworkClient
import io.legado.app.network.NetworkResult
import io.legado.app.network.safeApiCall
import kotlinx.coroutines.*
import splitties.init.appCtx
import java.util.concurrent.atomic.AtomicBoolean

/**
 * VIP会员同步服务
 * 
 * 功能：
 * 1. 监听网络状态变化
 * 2. 有网络时从服务器获取购买会员状态并缓存到本地
 * 
 * 注意：广告观看获得的VIP只存本地，不参与同步
 */
@Keep
object VipSyncService {
    
    private const val TAG = "VipSyncService"
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isSyncing = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var isInitialized = false
    
    /**
     * 初始化同步服务
     */
    fun initialize() {
        if (isInitialized) return
        isInitialized = true
        
        AppLog.put("$TAG: 初始化VIP同步服务")
        registerNetworkCallback()
        
        // 启动时检查是否需要同步
        scope.launch {
            delay(5000)
            checkAndSync()
        }
    }
    
    private fun registerNetworkCallback() {
        try {
            val connectivityManager = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) 
                as? ConnectivityManager ?: return
            
            val networkRequest = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            
            networkCallback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    AppLog.put("$TAG: 网络已连接，检查是否需要同步")
                    scope.launch {
                        delay(2000)
                        checkAndSync()
                    }
                }
            }
            
            connectivityManager.registerNetworkCallback(networkRequest, networkCallback!!)
        } catch (e: Exception) {
            AppLog.put("$TAG: 注册网络状态监听失败: ${e.message}", e)
        }
    }
    
    /**
     * 检查网络是否可用
     */
    fun isNetworkAvailable(): Boolean {
        return try {
            val connectivityManager = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) 
                as? ConnectivityManager ?: return false
            
            val network = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (e: Exception) {
            false
        }
    }
    
    /**
     * 检查并执行同步
     */
    suspend fun checkAndSync(): Boolean {
        if (!OfflineVipManager.needsSync()) {
            return true
        }
        
        if (!isNetworkAvailable()) {
            AppLog.put("$TAG: 网络不可用，跳过同步")
            return false
        }
        
        return syncFromServer()
    }
    
    /**
     * 从服务器获取购买会员状态
     */
    suspend fun syncFromServer(): Boolean {
        if (!isSyncing.compareAndSet(false, true)) {
            return false
        }
        
        return try {
            withContext(Dispatchers.IO) {
                if (!NetworkClient.getInstance().isInitialized()) {
                    return@withContext false
                }
                
                // 检查token
                val authToken = try {
                    appDb.authTokenDao.getAuthToken()
                } catch (e: Exception) { null }
                
                if (authToken == null || authToken.accessToken.isBlank() || authToken.isExpired()) {
                    AppLog.put("$TAG: 没有有效token，跳过同步")
                    return@withContext false
                }
                
                // 从服务器获取会员状态
                val vipApi = NetworkClient.getInstance().getVipApi()
                val result = safeApiCall { vipApi.getMemberStatus() }
                
                when (result) {
                    is NetworkResult.Success -> {
                        val memberInfo = result.data
                        val serverExpireTime = parseExpireTime(memberInfo.expireTime)
                        
                        // 同步到本地（仅购买会员）
                        OfflineVipManager.syncFromServer(serverExpireTime)
                        VipManager.setCachedMemberInfo(memberInfo)
                        
                        AppLog.put("$TAG: 同步成功，isVip=${memberInfo.isVip}")
                        true
                    }
                    else -> {
                        AppLog.put("$TAG: 同步失败")
                        false
                    }
                }
            }
        } catch (e: Exception) {
            AppLog.put("$TAG: 同步异常: ${e.message}", e)
            false
        } finally {
            isSyncing.set(false)
            OfflineVipManager.updateSyncTime()
        }
    }
    
    private fun parseExpireTime(expireTimeStr: String?): Long {
        if (expireTimeStr.isNullOrBlank()) return 0L
        return try {
            val format = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
            format.parse(expireTimeStr)?.time ?: 0L
        } catch (e: Exception) { 0L }
    }
    
    /**
     * 手动触发同步
     */
    fun triggerSync() {
        scope.launch { syncFromServer() }
    }
    
    /**
     * 销毁服务
     */
    fun destroy() {
        try {
            networkCallback?.let { callback ->
                val connectivityManager = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) 
                    as? ConnectivityManager
                connectivityManager?.unregisterNetworkCallback(callback)
            }
            networkCallback = null
            scope.cancel()
            isInitialized = false
        } catch (e: Exception) {
            AppLog.put("$TAG: 销毁服务失败: ${e.message}", e)
        }
    }
}
