package io.legado.app.ad

import android.app.Activity
import android.content.Context
import android.view.ViewGroup
import androidx.annotation.Keep
import io.legado.app.ad.provider.EmptyAdProvider
import io.legado.app.ad.provider.IAdProvider
import io.legado.app.ad.provider.PangleAdProvider
import io.legado.app.constant.AppLog
import io.legado.app.help.VipManager
import io.legado.app.utils.printOnDebug
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 广告管理器（单例）
 * 统一管理广告的加载、展示和配置
 * 
 * 功能：
 * 1. Provider 注册和切换 - 支持动态切换不同广告提供商
 * 2. VIP 状态检查集成 - VIP 用户免广告
 * 3. 广告配置管理 - 统一管理广告配置参数
 * 4. 广告展示控制 - 根据配置和 VIP 状态决定是否展示广告
 */
@Keep
object AdManager {
    
    private const val TAG = "AdManager"
    
    // 当前广告提供者
    @Volatile
    private var provider: IAdProvider = EmptyAdProvider()
    
    // 广告配置
    @Volatile
    private var config: AdConfig? = null
    
    // 初始化状态
    @Volatile
    private var isInitialized = false
    
    // 应用上下文
    private var appContext: Context? = null
    
    // 上次激励广告请求时间，防止频繁请求触发错误码112
    @Volatile
    private var lastRewardVipAdRequestTime: Long = 0L
    
    /**
     * 初始化广告管理器
     * 
     * @param context 应用上下文
     * @param config 广告配置
     */
    @Synchronized
    fun init(context: Context, config: AdConfig) {
        try {
            if (isInitialized) {
                AppLog.put("$TAG: 广告管理器已初始化，跳过重复初始化")
                return
            }
            
            this.appContext = context.applicationContext
            this.config = config
            
            // 根据配置切换 Provider
            switchProviderByConfig(config)
            
            isInitialized = true
            AppLog.put("$TAG: 广告管理器初始化成功 - provider: ${config.adProvider}")
        } catch (e: Exception) {
            AppLog.put("$TAG: 广告管理器初始化失败: ${e.message}", e)
            e.printOnDebug()
            // 初始化失败时使用空 Provider
            provider = EmptyAdProvider()
            isInitialized = false
        }
    }
    
    /**
     * 设置广告提供者
     * 允许外部手动设置自定义的广告提供者实现
     * 
     * @param provider 广告提供者实现
     */
    @Synchronized
    fun setProvider(provider: IAdProvider) {
        try {
            // 销毁旧的 Provider
            this.provider.destroy()
            
            // 设置新的 Provider
            this.provider = provider
            
            // 如果有配置且有上下文，初始化新 Provider
            val ctx = appContext
            val cfg = config
            if (ctx != null && cfg != null) {
                provider.init(ctx, cfg)
            }
            
            AppLog.put("$TAG: 广告提供者已切换 - ${provider.getProviderName()}")
        } catch (e: Exception) {
            AppLog.put("$TAG: 设置广告提供者失败: ${e.message}", e)
            e.printOnDebug()
            // 失败时使用空 Provider
            this.provider = EmptyAdProvider()
        }
    }
    
    /**
     * 根据配置切换 Provider
     * 
     * @param config 广告配置
     */
    private fun switchProviderByConfig(config: AdConfig) {
        try {
            val ctx = appContext ?: return
            
            // 销毁旧的 Provider
            provider.destroy()
            
            // 根据配置创建新的 Provider
            provider = when (config.adProvider) {
                AdProviderType.NONE.value -> {
                    AppLog.put("$TAG: 使用空广告提供者")
                    EmptyAdProvider()
                }
                AdProviderType.PANGLE.value -> {
                    AppLog.put("$TAG: 使用穿山甲广告提供者")
                    PangleAdProvider()
                }
                AdProviderType.GDT.value -> {
                    AppLog.put("$TAG: 使用优量汇广告提供者")
                    // TODO: 实现优量汇 Provider 后取消注释
                    // GDTAdProvider()
                    EmptyAdProvider()
                }
                AdProviderType.BAIDU.value -> {
                    AppLog.put("$TAG: 使用百度广告提供者")
                    // TODO: 实现百度 Provider 后取消注释
                    // BaiduAdProvider()
                    EmptyAdProvider()
                }
                else -> {
                    AppLog.put("$TAG: 未知的广告提供商: ${config.adProvider}，使用空提供者")
                    EmptyAdProvider()
                }
            }
            
            // 初始化新 Provider
            provider.init(ctx, config)
        } catch (e: Exception) {
            AppLog.put("$TAG: 切换广告提供者失败: ${e.message}", e)
            e.printOnDebug()
            provider = EmptyAdProvider()
        }
    }

    
    /**
     * 检查是否应该显示广告
     * 
     * 检查逻辑：
     * 1. 检查 VIP 状态 - VIP 用户不显示广告
     * 2. 检查配置有效性 - 配置无效不显示广告
     * 3. 检查广告提供商 - 提供商为 none 不显示广告
     * 4. 检查广告类型开关 - 对应类型未启用不显示广告
     * 
     * @param adType 广告类型，如果为 null 则只检查通用条件
     * @return true 表示应该显示广告，false 表示不应该显示
     */
    suspend fun shouldShowAd(adType: AdType? = null): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                android.util.Log.d(TAG, "shouldShowAd 开始检查，adType=$adType")
                
                // 1. 检查 VIP 状态 - VIP 用户免广告
                // 不强制刷新，优先使用缓存/本地状态，避免网络异常导致非VIP用户看不到广告
                val isVip = VipManager.isValidMember(forceRefresh = false)
                android.util.Log.d(TAG, "VIP检查结果: isVip=$isVip")
                if (isVip) {
                    AppLog.put("$TAG: VIP 用户，不显示广告")
                    android.util.Log.d(TAG, "VIP用户，不显示广告")
                    return@withContext false
                }
                
                // 2. 检查配置
                val cfg = config
                android.util.Log.d(TAG, "当前配置: provider=${cfg?.adProvider}, splashAdId=${cfg?.splashAdId}, splashEnabled=${cfg?.splashEnabled}, useMediation=${cfg?.useMediation}")
                if (cfg == null) {
                    AppLog.put("$TAG: 广告配置为空，不显示广告")
                    android.util.Log.d(TAG, "广告配置为空，不显示广告")
                    return@withContext false
                }
                
                // 3. 检查配置有效性
                val isValid = cfg.isValid()
                android.util.Log.d(TAG, "配置有效性: isValid=$isValid")
                if (!isValid) {
                    AppLog.put("$TAG: 广告配置无效，不显示广告")
                    android.util.Log.d(TAG, "广告配置无效，不显示广告")
                    return@withContext false
                }
                
                // 4. 检查广告提供商
                if (cfg.adProvider == AdProviderType.NONE.value) {
                    AppLog.put("$TAG: 广告提供商为 none，不显示广告")
                    android.util.Log.d(TAG, "广告提供商为none，不显示广告")
                    return@withContext false
                }
                
                // 5. 检查广告类型开关
                if (adType != null) {
                    val enabled = when (adType) {
                        AdType.SPLASH -> cfg.splashEnabled
                        AdType.CHAPTER_END -> cfg.chapterEndEnabled
                        AdType.BANNER -> cfg.bannerEnabled
                        AdType.REMINDER -> cfg.reminderEnabled
                    }
                    android.util.Log.d(TAG, "${adType.description}开关: enabled=$enabled")
                    
                    if (!enabled) {
                        AppLog.put("$TAG: ${adType.description} 未启用，不显示广告")
                        android.util.Log.d(TAG, "${adType.description}未启用，不显示广告")
                        return@withContext false
                    }
                }
                
                // 所有检查通过，应该显示广告
                android.util.Log.d(TAG, "所有检查通过，应该显示广告")
                true
            } catch (e: Exception) {
                AppLog.put("$TAG: 检查是否显示广告失败: ${e.message}", e)
                android.util.Log.e(TAG, "检查是否显示广告失败", e)
                e.printOnDebug()
                // 出错时默认显示广告（对非VIP用户更合理，VIP用户本地缓存会正确判断）
                true
            }
        }
    }
    
    /**
     * 显示开屏广告
     * 
     * @param activity 当前 Activity
     * @param container 广告容器
     * @param callback 广告回调
     */
    fun showSplashAd(activity: Activity, container: ViewGroup, callback: AdCallback) {
        try {
            AppLog.put("$TAG: 请求显示开屏广告")
            provider.loadSplashAd(activity, container, callback)
        } catch (e: Exception) {
            AppLog.put("$TAG: 显示开屏广告失败: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "显示开屏广告异常: ${e.message}")
        }
    }
    
    /**
     * 显示章节结束广告
     * 
     * 使用全屏页面展示，包含：
     * - 顶部：返回、提示文字、免广告、看视频免广告、反馈、关闭
     * - 中间：全屏信息流广告
     * - 底部：看小视频赚金币、滑动可继续阅读
     * 
     * @param activity 当前 Activity
     * @param callback 广告回调（可选，页面关闭时通过 onActivityResult 处理）
     */
    fun showChapterEndAd(activity: Activity, callback: AdCallback) {
        try {
            AppLog.put("$TAG: 请求显示章节结束广告（全屏页面）")
            
            // 使用全屏Activity展示章节结束广告
            io.legado.app.ui.book.read.ChapterEndAdActivity.start(activity)
            
            // 立即回调onAdShow，表示广告页面已启动
            callback.onAdShow()
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 显示章节结束广告失败: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "显示章节结束广告异常: ${e.message}")
        }
    }
    
    /**
     * 显示底部 Banner 广告
     * 
     * @param container 广告容器
     * @param callback 广告回调
     */
    fun showBannerAd(container: ViewGroup, callback: AdCallback) {
        try {
            AppLog.put("$TAG: 请求显示 Banner 广告")
            provider.loadBannerAd(container, callback)
        } catch (e: Exception) {
            AppLog.put("$TAG: 显示 Banner 广告失败: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "显示 Banner 广告异常: ${e.message}")
        }
    }
    
    /**
     * 显示阅读提醒广告（插全屏广告）
     * 
     * 使用rewardAdId配置的广告位，类型为插全屏视频广告
     * 
     * @param activity 当前 Activity
     * @param callback 广告回调
     */
    fun showReminderAd(activity: Activity, callback: AdCallback) {
        try {
            AppLog.put("$TAG: 请求显示阅读提醒广告（插全屏）")
            // 先加载阅读提醒广告
            provider.loadReminderAd(object : AdCallback {
                override fun onAdLoaded() {
                    // 加载成功后展示
                    provider.showReminderAd(activity, callback)
                }
                
                override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                    callback.onAdLoadFailed(errorCode, errorMsg)
                }
            })
        } catch (e: Exception) {
            AppLog.put("$TAG: 显示阅读提醒广告失败: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "显示阅读提醒广告异常: ${e.message}")
        }
    }
    
    /**
     * 更新配置
     * 更新配置后会自动切换到对应的广告提供者
     * 
     * @param config 新的广告配置
     */
    @Synchronized
    fun updateConfig(config: AdConfig) {
        try {
            val oldProvider = this.config?.adProvider
            val newProvider = config.adProvider
            
            this.config = config
            
            // 如果提供商发生变化，切换 Provider
            if (oldProvider != newProvider) {
                AppLog.put("$TAG: 广告提供商变更: $oldProvider -> $newProvider")
                switchProviderByConfig(config)
            } else {
                // 提供商未变化，只更新配置
                val ctx = appContext
                if (ctx != null) {
                    provider.init(ctx, config)
                }
            }
            
            AppLog.put("$TAG: 广告配置已更新")
        } catch (e: Exception) {
            AppLog.put("$TAG: 更新广告配置失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 显示视频激励广告获取VIP权益
     * 用户观看完整视频激励广告后，授予临时VIP权益
     * 
     * @param activity 当前 Activity
     * @param callback 广告回调，onRewardEarned 时授予VIP权益
     */
    fun showRewardVipAd(activity: Activity, callback: AdCallback) {
        try {
            // 防止短时间内重复请求（错误码112：无效重复请求）
            val now = System.currentTimeMillis()
            if (now - lastRewardVipAdRequestTime < 5000) {
                AppLog.put("$TAG: 视频激励广告请求过于频繁，请稍后再试")
                callback.onAdLoadFailed(-1, "请求过于频繁，请稍后再试")
                return
            }
            lastRewardVipAdRequestTime = now
            
            // 先同步最新配置
            AppLog.put("$TAG: 视频激励广告开始前，同步最新配置")
            io.legado.app.ad.sync.AdConfigSync.syncNow()
            
            val cfg = config
            if (cfg == null || !cfg.rewardVipEnabled) {
                AppLog.put("$TAG: 视频激励广告VIP权益未启用")
                callback.onAdLoadFailed(-1, "视频激励广告VIP权益未启用")
                return
            }
            
            AppLog.put("$TAG: 请求显示视频激励广告获取VIP权益")
            
            // 使用专门的免费会员激励广告位ID
            val rewardVipAdId = cfg.rewardVipAdId
            if (rewardVipAdId.isNullOrEmpty()) {
                AppLog.put("$TAG: 免费会员激励广告位ID未配置")
                callback.onAdLoadFailed(-1, "免费会员激励广告位ID未配置")
                return
            }
            
            // 聚合模式下使用Activity Context加载广告，避免NullPointerException
            val pangleProvider = provider as? io.legado.app.ad.provider.PangleAdProvider
            if (pangleProvider != null) {
                pangleProvider.loadRewardVipAdWithActivity(activity, rewardVipAdId, object : AdCallback {
                    override fun onAdLoaded() {
                        provider.showRewardVipAd(activity, object : AdCallback {
                            override fun onAdShow() {
                                callback.onAdShow()
                            }
                            
                            override fun onAdClicked() {
                                callback.onAdClicked()
                            }
                            
                            override fun onAdClosed() {
                                callback.onAdClosed()
                            }
                            
                            override fun onRewardEarned() {
                                val todayCount = io.legado.app.help.vip.OfflineVipManager.incrementTodayAdCount()
                                val duration = cfg.getRewardVipDuration(todayCount)
                                
                                if (duration > 0) {
                                    io.legado.app.help.VipManager.grantRewardVipBenefit(duration)
                                    AppLog.put("$TAG: 视频激励广告观看完成，今日第${todayCount}次，授予${duration}分钟VIP权益")
                                }
                                callback.onRewardEarned()
                            }
                            
                            override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                                callback.onAdLoadFailed(errorCode, errorMsg)
                            }
                        })
                    }
                    
                    override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                        callback.onAdLoadFailed(errorCode, errorMsg)
                    }
                })
            } else {
                // 非Pangle provider，使用原有逻辑
                provider.loadRewardVipAd(rewardVipAdId, object : AdCallback {
                    override fun onAdLoaded() {
                        provider.showRewardVipAd(activity, object : AdCallback {
                            override fun onAdShow() {
                                callback.onAdShow()
                            }
                            
                            override fun onAdClicked() {
                                callback.onAdClicked()
                            }
                            
                            override fun onAdClosed() {
                                callback.onAdClosed()
                            }
                            
                            override fun onRewardEarned() {
                                val todayCount = io.legado.app.help.vip.OfflineVipManager.incrementTodayAdCount()
                                val duration = cfg.getRewardVipDuration(todayCount)
                                
                                if (duration > 0) {
                                    io.legado.app.help.VipManager.grantRewardVipBenefit(duration)
                                    AppLog.put("$TAG: 视频激励广告观看完成，今日第${todayCount}次，授予${duration}分钟VIP权益")
                                }
                                callback.onRewardEarned()
                            }
                            
                            override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                                callback.onAdLoadFailed(errorCode, errorMsg)
                            }
                        })
                    }
                    
                    override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                        callback.onAdLoadFailed(errorCode, errorMsg)
                    }
                })
            }
        } catch (e: Exception) {
            AppLog.put("$TAG: 显示视频激励广告VIP权益失败: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "显示视频激励广告VIP权益异常: ${e.message}")
        }
    }
    
    /**
     * 获取今日广告观看次数
     */
    fun getTodayAdCount(): Int {
        return io.legado.app.help.vip.OfflineVipManager.getTodayAdCount()
    }
    
    /**
     * 检查视频激励广告VIP权益是否启用
     */
    fun isRewardVipEnabled(): Boolean {
        return config?.rewardVipEnabled ?: false
    }
    
    /**
     * 获取所有启用的激励档位列表
     * @return 启用的档位列表，每个元素为 Pair(广告数量, VIP时长)
     */
    fun getEnabledRewardTiers(): List<Pair<Int, Int>> {
        return config?.getEnabledRewardTiers() ?: emptyList()
    }
    
    /**
     * 根据观看广告数量获取对应的VIP时长
     * @param adCount 观看的广告数量(1-5)
     * @return VIP时长(分钟)，0表示该档位未启用
     */
    fun getRewardVipDuration(adCount: Int): Int {
        return config?.getRewardVipDuration(adCount) ?: 0
    }
    
    /**
     * 获取当前配置
     * 
     * @return 当前广告配置，如果未初始化返回 null
     */
    fun getConfig(): AdConfig? {
        return config
    }
    
    /**
     * 获取当前广告提供者
     * 
     * @return 当前广告提供者
     */
    fun getProvider(): IAdProvider {
        return provider
    }
    
    /**
     * 检查是否已初始化
     * 
     * @return true 表示已初始化，false 表示未初始化
     */
    fun isInitialized(): Boolean {
        return isInitialized
    }
    
    /**
     * 销毁广告管理器
     * 释放所有资源
     */
    @Synchronized
    fun destroy() {
        try {
            provider.destroy()
            provider = EmptyAdProvider()
            config = null
            isInitialized = false
            appContext = null
            AppLog.put("$TAG: 广告管理器已销毁")
        } catch (e: Exception) {
            AppLog.put("$TAG: 销毁广告管理器失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
}
