package io.legado.app.help

import android.content.Context
import io.legado.app.utils.LogUtils
import splitties.init.appCtx

/**
 * 隐私协议管理器
 * 管理用户是否已同意隐私协议的状态
 * 华为应用市场要求：在用户同意隐私协议之前，不得初始化任何涉及个人信息采集的SDK
 */
object PrivacyManager {

    private const val TAG = "PrivacyManager"
    private const val PREF_NAME = "privacy_config"
    private const val KEY_PRIVACY_AGREED = "privacy_agreed"

    private var sdkInitialized = false

    /**
     * 用户是否已同意隐私协议
     */
    fun isPrivacyAgreed(): Boolean {
        // 兼容检查：PrivacyManager 自身状态 或 LocalConfig 中的旧状态
        val prefs = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PRIVACY_AGREED, false)
            || io.legado.app.help.config.LocalConfig.privacyPolicyOk
    }

    /**
     * 标记用户已同意隐私协议
     */
    fun markPrivacyAgreed() {
        val prefs = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PRIVACY_AGREED, true).apply()
        // 同步设置 LocalConfig，避免 MainActivity 再次弹出隐私协议弹窗
        io.legado.app.help.config.LocalConfig.privacyPolicyOk = true
        LogUtils.d(TAG, "用户已同意隐私协议")
    }

    /**
     * 用户同意隐私协议后，初始化所有需要延迟加载的SDK
     * 包括：认证系统、网络层、广告SDK等
     */
    fun onPrivacyAgreed(context: Context) {
        markPrivacyAgreed()
        initSdksAfterConsent(context)
    }

    /**
     * 初始化需要用户同意后才能加载的SDK
     * 可重复调用，内部有防重入保护
     */
    fun initSdksAfterConsent(context: Context) {
        if (sdkInitialized) {
            LogUtils.d(TAG, "SDK已初始化，跳过")
            return
        }
        if (!isPrivacyAgreed()) {
            LogUtils.d(TAG, "用户未同意隐私协议，不初始化SDK")
            return
        }
        sdkInitialized = true
        LogUtils.d(TAG, "开始初始化需要隐私授权的SDK")

        // 1. 初始化认证系统
        io.legado.app.lib.auth.AuthInitializer.initialize(context)

        // 2. 初始化广告系统（内部包含网络请求和穿山甲SDK）
        initAdSystem(context)

        // 3. 初始化离线会员同步服务
        io.legado.app.help.vip.VipSyncService.initialize()

        LogUtils.d(TAG, "隐私授权SDK初始化完成")
    }

    /**
     * 初始化广告系统（从App.kt迁移过来）
     */
    private fun initAdSystem(context: Context) {
        try {
            io.legado.app.constant.AppLog.put("PrivacyManager: 开始初始化广告系统")

            // 1. 确保网络层已初始化
            try {
                if (!io.legado.app.network.NetworkClient.getInstance().isInitialized()) {
                    val baseUrl = io.legado.app.network.NetworkConfig.getBaseUrl()
                    io.legado.app.network.NetworkClient.getInstance().initialize(context, baseUrl)
                    io.legado.app.constant.AppLog.put("PrivacyManager: 网络层初始化成功")
                }
            } catch (e: Exception) {
                io.legado.app.constant.AppLog.put("PrivacyManager: 网络层初始化失败: ${e.message}", e)
            }

            // 2. 同步获取广告配置
            var adConfig: io.legado.app.ad.AdConfig? = null
            try {
                adConfig = fetchAdConfigSync(context)
                if (adConfig != null) {
                    io.legado.app.constant.AppLog.put("PrivacyManager: 从后台获取广告配置成功 - useMediation=${adConfig.useMediation}")
                }
            } catch (e: Exception) {
                io.legado.app.constant.AppLog.put("PrivacyManager: 从后台获取广告配置异常: ${e.message}", e)
            }

            // 3. 尝试本地缓存
            if (adConfig == null) {
                adConfig = io.legado.app.ad.sync.AdConfigSync.loadCachedConfigStatic(context)
            }

            // 4. 使用默认配置
            if (adConfig == null) {
                adConfig = io.legado.app.ad.AdConfig(
                    adProvider = "pangle",
                    appId = io.legado.app.BuildConfig.PANGLE_APP_ID,
                    splashAdId = "your_splash_ad_id_here",
                    splashEnabled = true,
                    reminderThreshold = 120,
                    rewardExtension = 60,
                    configRefreshInterval = 60,
                    useMediation = true
                )
            }

            // 5. 初始化AdManager
            io.legado.app.ad.AdManager.init(context, adConfig)

            // 6. 启动后台定时同步
            io.legado.app.ad.sync.AdConfigSync.initialize()
            io.legado.app.constant.AppLog.put("PrivacyManager: 广告系统初始化完成")
        } catch (e: Exception) {
            io.legado.app.constant.AppLog.put("PrivacyManager: 广告系统初始化失败: ${e.message}", e)
        }
    }

    private fun fetchAdConfigSync(context: Context): io.legado.app.ad.AdConfig? {
        return try {
            if (!io.legado.app.network.NetworkClient.getInstance().isInitialized()) {
                return null
            }
            val adApi = io.legado.app.network.NetworkClient.getInstance().getAdApi()
            val response = adApi.getAppConfigSync().execute()
            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse?.isSuccess() == true) {
                    val config = apiResponse.data?.toAdConfig()
                    if (config != null) {
                        io.legado.app.ad.sync.AdConfigSync.saveCachedConfigStatic(context, config)
                    }
                    return config
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }
}
