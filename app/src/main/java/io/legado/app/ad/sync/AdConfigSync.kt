package io.legado.app.ad.sync

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import io.legado.app.ad.AdConfig
import io.legado.app.ad.AdManager
import io.legado.app.network.NetworkClient
import io.legado.app.utils.printOnDebug
import kotlinx.coroutines.*
import splitties.init.appCtx
import java.util.concurrent.TimeUnit

/**
 * 广告配置同步器
 * 负责从后台同步广告配置并缓存到本地
 * 
 * 功能：
 * 1. 启动时同步配置
 * 2. 定时刷新配置
 * 3. 本地缓存机制
 * 4. 网络失败时使用缓存
 */
object AdConfigSync {
    
    private const val PREFS_NAME = "ad_config_prefs"
    private const val KEY_AD_CONFIG = "ad_config_json"
    private const val KEY_LAST_SYNC_TIME = "last_sync_time"
    
    private val prefs: SharedPreferences by lazy {
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    
    private val gson = Gson()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncJob: Job? = null
    
    /**
     * 静态方法：从本地缓存加载配置
     * 用于App启动时在AdConfigSync初始化之前获取缓存配置
     */
    fun loadCachedConfigStatic(context: Context): AdConfig? {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val json = prefs.getString(KEY_AD_CONFIG, null)
            if (!json.isNullOrBlank()) {
                Gson().fromJson(json, AdConfig::class.java)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printOnDebug()
            null
        }
    }
    
    /**
     * 静态方法：保存配置到本地缓存
     * 用于App启动时保存从后台获取的配置
     */
    fun saveCachedConfigStatic(context: Context, config: AdConfig) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val json = Gson().toJson(config)
            prefs.edit {
                putString(KEY_AD_CONFIG, json)
            }
        } catch (e: Exception) {
            e.printOnDebug()
        }
    }
    
    /**
     * 初始化配置同步器
     * 在应用启动时调用（AdManager已初始化后）
     */
    fun initialize() {
        io.legado.app.constant.AppLog.put("AdConfigSync: 开始初始化广告配置同步器")
        
        // 启动定时同步（不再需要立即同步，因为App.kt已经同步过了）
        startPeriodicSync()
        io.legado.app.constant.AppLog.put("AdConfigSync: 广告配置同步器初始化完成，已启动定时同步")
    }
    
    /**
     * 立即同步配置
     * @return 同步是否成功
     */
    fun syncNow(): Boolean {
        var success = false
        runBlocking {
            try {
                val config = fetchConfigFromBackend()
                if (config != null) {
                    // 保存到缓存
                    saveCachedConfig(config)
                    // 更新到 AdManager
                    AdManager.updateConfig(config)
                    // 记录同步时间
                    saveLastSyncTime()
                    success = true
                    io.legado.app.constant.AppLog.put("AdConfigSync: syncNow成功")
                } else {
                    io.legado.app.constant.AppLog.put("AdConfigSync: syncNow返回null，保持现有配置")
                }
            } catch (e: Exception) {
                io.legado.app.constant.AppLog.put("AdConfigSync: syncNow异常 - ${e.message}", e)
                e.printOnDebug()
                // 同步失败时保持现有配置，不做任何更改
            }
        }
        return success
    }
    
    /**
     * 启动定时同步
     */
    private fun startPeriodicSync() {
        // 取消之前的定时任务
        syncJob?.cancel()
        
        // 获取当前配置的刷新间隔
        val config = AdManager.getConfig()
        val intervalMinutes = config?.configRefreshInterval ?: 60
        val intervalMillis = TimeUnit.MINUTES.toMillis(intervalMinutes.toLong())
        
        syncJob = scope.launch {
            while (isActive) {
                delay(intervalMillis)
                try {
                    val newConfig = fetchConfigFromBackend()
                    if (newConfig != null) {
                        saveCachedConfig(newConfig)
                        AdManager.updateConfig(newConfig)
                        saveLastSyncTime()
                        
                        // 如果刷新间隔改变了，重启定时任务
                        if (newConfig.configRefreshInterval != intervalMinutes) {
                            startPeriodicSync()
                            break
                        }
                    }
                } catch (e: Exception) {
                    e.printOnDebug()
                    // 同步失败，继续使用当前配置
                }
            }
        }
    }
    
    /**
     * 从后台获取配置
     */
    private suspend fun fetchConfigFromBackend(): AdConfig? {
        return withContext(Dispatchers.IO) {
            try {
                // 检查NetworkClient是否已初始化
                if (!NetworkClient.getInstance().isInitialized()) {
                    io.legado.app.constant.AppLog.put("AdConfigSync: NetworkClient未初始化，跳过从后台同步配置")
                    return@withContext null
                }
                
                val adApi = NetworkClient.getInstance().getAdApi()
                val response = adApi.getAppConfig()
                
                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.isSuccess() == true) {
                        return@withContext apiResponse.data?.toAdConfig()
                    }
                }
                null
            } catch (e: Exception) {
                e.printOnDebug()
                null
            }
        }
    }
    
    /**
     * 保存配置到本地缓存
     */
    private fun saveCachedConfig(config: AdConfig) {
        try {
            val json = gson.toJson(config)
            prefs.edit {
                putString(KEY_AD_CONFIG, json)
            }
        } catch (e: Exception) {
            e.printOnDebug()
        }
    }
    
    /**
     * 从本地缓存加载配置
     */
    private fun loadCachedConfig(): AdConfig? {
        return try {
            val json = prefs.getString(KEY_AD_CONFIG, null)
            if (!json.isNullOrBlank()) {
                gson.fromJson(json, AdConfig::class.java)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printOnDebug()
            null
        }
    }
    
    /**
     * 保存最后同步时间
     */
    private fun saveLastSyncTime() {
        prefs.edit {
            putLong(KEY_LAST_SYNC_TIME, System.currentTimeMillis())
        }
    }
    
    /**
     * 获取最后同步时间
     */
    fun getLastSyncTime(): Long {
        return prefs.getLong(KEY_LAST_SYNC_TIME, 0L)
    }
    
    /**
     * 清除缓存配置
     */
    fun clearCache() {
        prefs.edit {
            remove(KEY_AD_CONFIG)
            remove(KEY_LAST_SYNC_TIME)
        }
    }
    
    /**
     * 停止同步
     */
    fun stop() {
        syncJob?.cancel()
        syncJob = null
    }
}
