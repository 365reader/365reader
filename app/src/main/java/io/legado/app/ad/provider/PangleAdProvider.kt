package io.legado.app.ad.provider

import android.app.Activity
import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import com.bytedance.sdk.openadsdk.*
import io.legado.app.BuildConfig
import io.legado.app.ad.AdCallback
import io.legado.app.ad.AdConfig
import io.legado.app.constant.AppLog
import io.legado.app.utils.printOnDebug

/**
 * 穿山甲广告提供者实现（SDK 7.4版本）
 * 
 * 这是穿山甲广告SDK的完整集成实现，作为示例供客户参考。
 * 客户可以参考此实现接入其他广告联盟（如优量汇、百度联盟等）。
 * 
 * 功能特性：
 * - 支持开屏广告（Splash Ad）- 使用splashAdId
 * - 支持插屏广告（Interstitial Ad）- 用于章节结束广告，使用interstitialAdId，类型为全屏插屏广告
 * - 支持Banner广告（Banner Ad）- 使用bannerAdId
 * - 支持激励视频广告（Reward Ad）- 使用rewardAdId
 * - 支持阅读提醒广告（Reminder Ad）- 使用rewardAdId，类型为插全屏
 * 
 * 注意事项：
 * 1. 需要在AndroidManifest.xml中配置必要的权限和组件
 * 2. 需要在local.properties中配置PANGLE_APP_ID
 * 3. 广告ID需要在穿山甲平台创建并配置
 */
class PangleAdProvider : IAdProvider {
    
    companion object {
        private const val TAG = "PangleAdProvider"
        
        // 默认广告位ID（如果配置中没有指定）
        private const val DEFAULT_SPLASH_AD_ID = "801121648"
        private const val DEFAULT_INTERSTITIAL_AD_ID = "901121073"  // 全屏插屏广告位ID
        private const val DEFAULT_BANNER_AD_ID = "901121246"
        private const val DEFAULT_REWARD_AD_ID = "901121365"
    }
    
    // 广告加载器
    private var adNative: TTAdNative? = null
    
    // 当前配置
    private var currentConfig: AdConfig? = null
    
    // 广告实例
    private var splashAd: CSJSplashAd? = null
    private var interstitialAd: TTFullScreenVideoAd? = null
    private var bannerAd: TTNativeExpressAd? = null
    private var rewardAd: TTRewardVideoAd? = null
    private var reminderAd: TTFullScreenVideoAd? = null  // 阅读提醒广告（插全屏）
    
    override fun getProviderName(): String = "Pangle"
    
    override fun init(context: Context, config: AdConfig) {
        try {
            currentConfig = config
            
            // 获取App ID
            val appId = config.appId?.ifEmpty { BuildConfig.PANGLE_APP_ID } ?: BuildConfig.PANGLE_APP_ID
            
            if (appId.isEmpty() || appId == "pangle_app_id_here") {
                AppLog.put("$TAG: 穿山甲App ID未配置")
                android.util.Log.e(TAG, "穿山甲App ID未配置")
                return
            }
            
            val useMediation = config.useMediation ?: true
            android.util.Log.d(TAG, "开始初始化穿山甲SDK，appId=$appId, useMediation=$useMediation")
            AppLog.put("$TAG: 开始初始化穿山甲SDK，appId=$appId, useMediation=$useMediation")
            
            // 检查SDK是否已初始化并启动
            if (TTAdSdk.isInitSuccess()) {
                AppLog.put("$TAG: 穿山甲SDK已初始化，检查是否已启动")
                android.util.Log.d(TAG, "穿山甲SDK已初始化，isSdkReady=${TTAdSdk.isSdkReady()}, 期望聚合状态=$useMediation")
                
                // 注意：useMediation参数只在首次初始化时生效，如果之前以useMediation=false初始化过，
                // 即使现在设置为true也不会生效，需要清除应用数据重新安装
                AppLog.put("$TAG: ⚠️ 注意：如果广告加载失败(44406)，请清除应用数据重新安装，确保useMediation=true生效")
                
                if (TTAdSdk.isSdkReady()) {
                    // SDK已完全就绪
                    adNative = TTAdSdk.getAdManager().createAdNative(context)
                    AppLog.put("$TAG: SDK已就绪，adNative创建成功")
                } else {
                    // SDK已初始化但未启动，需要调用start
                    AppLog.put("$TAG: SDK已初始化但未启动，调用start()")
                    TTAdSdk.start(object : TTAdSdk.Callback {
                        override fun success() {
                            AppLog.put("$TAG: 穿山甲SDK start成功")
                            android.util.Log.d(TAG, "穿山甲SDK start成功")
                            adNative = TTAdSdk.getAdManager().createAdNative(context)
                        }
                        
                        override fun fail(code: Int, msg: String?) {
                            AppLog.put("$TAG: 穿山甲SDK start失败 - code: $code, msg: $msg")
                            android.util.Log.e(TAG, "穿山甲SDK start失败 - code: $code, msg: $msg")
                        }
                    })
                }
                return
            }
            
            // 配置SDK - 注意：useMediation必须在首次初始化时设置，之后无法更改
            AppLog.put("$TAG: 首次初始化SDK，useMediation=$useMediation")
            val adConfig = TTAdConfig.Builder()
                .appId(appId)
                .appName(context.packageName)
                .allowShowNotify(true) // 允许显示通知
                .debug(BuildConfig.DEBUG) // 测试阶段打开，可以通过日志排查问题
                .supportMultiProcess(false) // 是否支持多进程
                .useMediation(useMediation) // 开启聚合功能（支持聚合代码位）
                // 荣耀审核合规：通过TTCustomController限制SDK的隐私信息采集行为
                .customController(object : TTCustomController() {
                    // 禁止SDK主动获取地理位置，减少不必要的权限调用
                    override fun isCanUseLocation(): Boolean = false
                    // 禁止SDK获取电话状态（IMEI等），合规要求
                    override fun isCanUsePhoneState(): Boolean = false
                    // 禁止SDK获取WiFi状态（MAC地址等），荣耀审核要求
                    override fun isCanUseWifiState(): Boolean = false
                    // 禁止SDK写入外部存储
                    override fun isCanUseWriteExternal(): Boolean = false
                    // 禁止SDK获取AndroidId
                    override fun isCanUseAndroidId(): Boolean = false
                    // 禁止SDK获取录音权限
                    override fun isCanUsePermissionRecordAudio(): Boolean = false
                    // 禁止SDK读取短信
                    override fun isCanUseMessage(): Boolean = false
                    // 返回空MAC地址，防止SDK收集
                    override fun getMacAddress(): String = ""
                    // 返回空IMEI，防止SDK收集
                    override fun getDevImei(): String = ""
                    // 返回空AndroidId
                    override fun getAndroidId(): String = ""
                })
                .build()
            
            // 初始化SDK（SDK 7.4版本的init方法是同步的，返回boolean）
            val initSuccess = TTAdSdk.init(context, adConfig)
            android.util.Log.d(TAG, "TTAdSdk.init() 结果: $initSuccess, useMediation=$useMediation")
            AppLog.put("$TAG: TTAdSdk.init() 结果: $initSuccess, useMediation=$useMediation")
            
            if (initSuccess) {
                AppLog.put("$TAG: 穿山甲SDK初始化成功，开始start")
                android.util.Log.d(TAG, "穿山甲SDK初始化成功，开始调用start()")
                
                // SDK 7.4版本需要调用start()才能真正完成初始化
                TTAdSdk.start(object : TTAdSdk.Callback {
                    override fun success() {
                        AppLog.put("$TAG: 穿山甲SDK start成功，useMediation=$useMediation")
                        android.util.Log.d(TAG, "穿山甲SDK start成功，useMediation=$useMediation")
                        adNative = TTAdSdk.getAdManager().createAdNative(context)
                    }
                    
                    override fun fail(code: Int, msg: String?) {
                        AppLog.put("$TAG: 穿山甲SDK start失败 - code: $code, msg: $msg")
                        android.util.Log.e(TAG, "穿山甲SDK start失败 - code: $code, msg: $msg")
                    }
                })
            } else {
                AppLog.put("$TAG: 穿山甲SDK初始化失败")
                android.util.Log.e(TAG, "穿山甲SDK初始化失败")
            }
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 初始化失败: ${e.message}", e)
            android.util.Log.e(TAG, "初始化失败", e)
            e.printOnDebug()
        }
    }
    
    override fun loadSplashAd(activity: Activity, container: ViewGroup, callback: AdCallback) {
        try {
            android.util.Log.d(TAG, "loadSplashAd 开始")
            
            // 检查 SDK 是否已经初始化成功
            if (!TTAdSdk.isInitSuccess()) {
                android.util.Log.e(TAG, "SDK未初始化成功")
                callback.onAdLoadFailed(-1, "广告SDK未初始化")
                return
            }
            
            // 如果 adNative 为空，尝试重新创建
            var native = adNative
            if (native == null) {
                android.util.Log.d(TAG, "adNative为空，尝试重新创建")
                native = TTAdSdk.getAdManager().createAdNative(activity)
                adNative = native
            }
            
            if (native == null) {
                android.util.Log.e(TAG, "创建AdNative失败")
                callback.onAdLoadFailed(-1, "广告加载器创建失败")
                return
            }
            
            val adId = currentConfig?.splashAdId?.ifEmpty { DEFAULT_SPLASH_AD_ID } ?: DEFAULT_SPLASH_AD_ID
            android.util.Log.d(TAG, "开始加载开屏广告，adId=$adId, useMediation=${currentConfig?.useMediation}")
            
            // 获取广告容器的实际尺寸（支持底部logo区域）
            val widthPixels: Int
            val heightPixels: Int
            
            if (container.width > 0 && container.height > 0) {
                // 容器已经测量完成，使用容器尺寸
                widthPixels = container.width
                heightPixels = container.height
                android.util.Log.d(TAG, "使用容器尺寸: ${widthPixels}x${heightPixels}")
            } else {
                // 容器未测量，使用屏幕尺寸减去底部logo区域高度（约100dp）
                val displayMetrics = activity.resources.displayMetrics
                widthPixels = displayMetrics.widthPixels
                val logoAreaHeight = (100 * displayMetrics.density).toInt() // 底部logo区域约100dp
                heightPixels = displayMetrics.heightPixels - logoAreaHeight
                android.util.Log.d(TAG, "使用计算尺寸: ${widthPixels}x${heightPixels} (屏幕高度${displayMetrics.heightPixels} - logo区域${logoAreaHeight})")
            }
            
            // 创建广告位（聚合模式下只需要设置聚合广告位ID，SDK会自动处理）
            val adSlot = AdSlot.Builder()
                .setCodeId(adId)
                .setImageAcceptedSize(widthPixels, heightPixels)
                .build()
            
            // 加载开屏广告
            native.loadSplashAd(adSlot, object : TTAdNative.CSJSplashAdListener {
                override fun onSplashLoadSuccess(ad: CSJSplashAd?) {
                    AppLog.put("$TAG: 开屏广告加载成功(onSplashLoadSuccess)")
                    android.util.Log.d(TAG, "开屏广告加载成功(onSplashLoadSuccess)")
                }
                
                override fun onSplashRenderSuccess(ad: CSJSplashAd?) {
                    AppLog.put("$TAG: 开屏广告渲染成功")
                    android.util.Log.d(TAG, "开屏广告渲染成功")
                    
                    if (ad == null) {
                        callback.onAdLoadFailed(-1, "广告对象为空")
                        return
                    }
                    
                    splashAd = ad
                    
                    // 设置广告交互监听
                    ad.setSplashAdListener(object : CSJSplashAd.SplashAdListener {
                        override fun onSplashAdShow(ad: CSJSplashAd?) {
                            AppLog.put("$TAG: 开屏广告展示")
                            callback.onAdShow()
                        }
                        
                        override fun onSplashAdClick(ad: CSJSplashAd?) {
                            AppLog.put("$TAG: 开屏广告点击")
                            callback.onAdClicked()
                        }
                        
                        override fun onSplashAdClose(ad: CSJSplashAd?, type: Int) {
                            AppLog.put("$TAG: 开屏广告关闭 - type: $type")
                            callback.onAdClosed()
                        }
                    })
                    
                    // 渲染成功后显示广告
                    val splashView = ad.splashView
                    if (splashView != null) {
                        container.removeAllViews()
                        container.addView(splashView)
                    } else {
                        ad.showSplashView(container)
                    }
                    callback.onAdLoaded()
                }
                
                override fun onSplashLoadFail(error: CSJAdError?) {
                    val errorMsg = error?.msg ?: "未知错误"
                    val errorCode = error?.code ?: -1
                    AppLog.put("$TAG: 开屏广告加载失败 - code: $errorCode, msg: $errorMsg")
                    android.util.Log.e(TAG, "开屏广告加载失败 - code: $errorCode, msg: $errorMsg")
                    callback.onAdLoadFailed(errorCode, errorMsg)
                }
                
                override fun onSplashRenderFail(ad: CSJSplashAd?, error: CSJAdError?) {
                    val errorMsg = error?.msg ?: "未知错误"
                    val errorCode = error?.code ?: -1
                    AppLog.put("$TAG: 开屏广告渲染失败 - code: $errorCode, msg: $errorMsg")
                    android.util.Log.e(TAG, "开屏广告渲染失败 - code: $errorCode, msg: $errorMsg")
                    callback.onAdLoadFailed(errorCode, errorMsg)
                }
            }, 3500) // 超时时间3.5秒
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 加载开屏广告异常: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "加载异常: ${e.message}")
        }
    }
    
    override fun loadInterstitialAd(callback: AdCallback) {
        try {
            val native = adNative
            if (native == null) {
                callback.onAdLoadFailed(-1, "广告加载器未初始化")
                return
            }
            
            // 创建广告位
            val adSlot = AdSlot.Builder()
                .setCodeId(currentConfig?.interstitialAdId?.ifEmpty { DEFAULT_INTERSTITIAL_AD_ID } ?: DEFAULT_INTERSTITIAL_AD_ID)
                .setOrientation(TTAdConstant.VERTICAL) // 竖屏
                .build()
            
            // 加载全屏视频广告（用作插屏）
            native.loadFullScreenVideoAd(adSlot, object : TTAdNative.FullScreenVideoAdListener {
                override fun onFullScreenVideoAdLoad(ad: TTFullScreenVideoAd?) {
                    if (ad == null) {
                        callback.onAdLoadFailed(-1, "广告对象为空")
                        return
                    }
                    
                    interstitialAd = ad
                    AppLog.put("$TAG: 插屏广告加载成功")
                    callback.onAdLoaded()
                }
                
                override fun onFullScreenVideoCached() {
                    AppLog.put("$TAG: 插屏广告缓存完成")
                }
                
                override fun onFullScreenVideoCached(ad: TTFullScreenVideoAd?) {
                    AppLog.put("$TAG: 插屏广告缓存完成")
                }
                
                override fun onError(code: Int, message: String?) {
                    AppLog.put("$TAG: 插屏广告加载失败 - code: $code, msg: $message")
                    callback.onAdLoadFailed(code, message ?: "加载失败")
                }
            })
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 加载插屏广告异常: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "加载异常: ${e.message}")
        }
    }
    
    override fun showInterstitialAd(activity: Activity, callback: AdCallback) {
        try {
            val ad = interstitialAd
            if (ad == null) {
                callback.onAdLoadFailed(-1, "广告未加载")
                return
            }
            
            // 设置广告交互监听
            ad.setFullScreenVideoAdInteractionListener(object : TTFullScreenVideoAd.FullScreenVideoAdInteractionListener {
                override fun onAdShow() {
                    AppLog.put("$TAG: 插屏广告展示")
                    callback.onAdShow()
                }
                
                override fun onAdVideoBarClick() {
                    AppLog.put("$TAG: 插屏广告点击")
                    callback.onAdClicked()
                }
                
                override fun onAdClose() {
                    AppLog.put("$TAG: 插屏广告关闭")
                    callback.onAdClosed()
                    interstitialAd = null
                }
                
                override fun onVideoComplete() {
                    AppLog.put("$TAG: 插屏广告视频播放完成")
                }
                
                override fun onSkippedVideo() {
                    AppLog.put("$TAG: 插屏广告视频跳过")
                }
            })
            
            // 显示广告
            ad.showFullScreenVideoAd(activity)
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 显示插屏广告异常: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "显示异常: ${e.message}")
        }
    }
    
    override fun loadBannerAd(container: ViewGroup, callback: AdCallback) {
        try {
            val native = adNative
            if (native == null) {
                callback.onAdLoadFailed(-1, "广告加载器未初始化")
                return
            }
            
            // 获取容器宽度和高度
            val displayMetrics = container.context.resources.displayMetrics
            val widthDp = displayMetrics.widthPixels / displayMetrics.density
            val heightDp = 60f // Banner高度（模板渲染推荐60dp）
            
            // 创建广告位 - 使用聚合SDK的方式加载Banner广告
            val adSlot = AdSlot.Builder()
                .setCodeId(currentConfig?.bannerAdId?.ifEmpty { DEFAULT_BANNER_AD_ID } ?: DEFAULT_BANNER_AD_ID)
                .setExpressViewAcceptedSize(widthDp, heightDp)
                .setAdCount(1)
                .build()
            
            AppLog.put("$TAG: 开始加载Banner广告 - codeId: ${currentConfig?.bannerAdId}, size: ${widthDp}x${heightDp}")
            
            // 使用聚合SDK加载Banner广告（支持模板和非模板渲染）
            native.loadBannerExpressAd(adSlot, object : TTAdNative.NativeExpressAdListener {
                override fun onNativeExpressAdLoad(ads: MutableList<TTNativeExpressAd>?) {
                    if (ads.isNullOrEmpty()) {
                        AppLog.put("$TAG: Banner广告列表为空")
                        callback.onAdLoadFailed(-1, "广告列表为空")
                        return
                    }
                    
                    val ad = ads[0]
                    bannerAd = ad
                    
                    // 禁用自动刷新，避免翻页时闪烁
                    try {
                        ad.setSlideIntervalTime(0) // 设置为0禁用自动轮播/刷新
                    } catch (e: Exception) {
                        AppLog.put("$TAG: 设置Banner刷新间隔失败: ${e.message}")
                    }
                    
                    AppLog.put("$TAG: Banner广告加载成功，开始渲染")
                    
                    // 设置广告交互监听
                    ad.setExpressInteractionListener(object : TTNativeExpressAd.ExpressAdInteractionListener {
                        override fun onAdClicked(view: View?, type: Int) {
                            AppLog.put("$TAG: Banner广告点击")
                            callback.onAdClicked()
                        }
                        
                        override fun onAdShow(view: View?, type: Int) {
                            AppLog.put("$TAG: Banner广告展示")
                            callback.onAdShow()
                        }
                        
                        override fun onRenderFail(view: View?, msg: String?, code: Int) {
                            AppLog.put("$TAG: Banner广告渲染失败 - code: $code, msg: $msg")
                            callback.onAdLoadFailed(code, msg ?: "渲染失败")
                        }
                        
                        override fun onRenderSuccess(view: View?, width: Float, height: Float) {
                            AppLog.put("$TAG: Banner广告渲染成功 - size: ${width}x${height}, view=${view != null}")
                            
                            // 优先使用回调的view，如果为null则尝试从ad获取expressAdView
                            val adView = view ?: ad.expressAdView
                            if (adView != null) {
                                // 只有当容器为空或广告View不同时才更新，避免不必要的布局变化
                                if (container.childCount == 0 || container.getChildAt(0) != adView) {
                                    container.removeAllViews()
                                    container.addView(adView)
                                }
                                callback.onAdLoaded()
                            } else {
                                AppLog.put("$TAG: Banner广告view为空，无法显示")
                                callback.onAdLoadFailed(-1, "广告视图为空")
                            }
                        }
                    })
                    
                    // 渲染广告
                    ad.render()
                }
                
                override fun onError(code: Int, message: String?) {
                    AppLog.put("$TAG: Banner广告加载失败 - code: $code, msg: $message")
                    callback.onAdLoadFailed(code, message ?: "加载失败")
                }
            })
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 加载Banner广告异常: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "加载异常: ${e.message}")
        }
    }
    
    override fun loadRewardAd(callback: AdCallback) {
        try {
            val native = adNative
            if (native == null) {
                callback.onAdLoadFailed(-1, "广告加载器未初始化")
                return
            }
            
            // 创建广告位
            val adSlot = AdSlot.Builder()
                .setCodeId(currentConfig?.rewardAdId?.ifEmpty { DEFAULT_REWARD_AD_ID } ?: DEFAULT_REWARD_AD_ID)
                .setOrientation(TTAdConstant.VERTICAL) // 竖屏
                .build()
            
            // 加载激励视频广告
            native.loadRewardVideoAd(adSlot, object : TTAdNative.RewardVideoAdListener {
                override fun onRewardVideoAdLoad(ad: TTRewardVideoAd?) {
                    if (ad == null) {
                        callback.onAdLoadFailed(-1, "广告对象为空")
                        return
                    }
                    
                    rewardAd = ad
                    AppLog.put("$TAG: 激励视频广告加载成功")
                    callback.onAdLoaded()
                }
                
                override fun onRewardVideoCached() {
                    AppLog.put("$TAG: 激励视频广告缓存完成")
                }
                
                override fun onRewardVideoCached(ad: TTRewardVideoAd?) {
                    AppLog.put("$TAG: 激励视频广告缓存完成")
                }
                
                override fun onError(code: Int, message: String?) {
                    AppLog.put("$TAG: 激励视频广告加载失败 - code: $code, msg: $message")
                    callback.onAdLoadFailed(code, message ?: "加载失败")
                }
            })
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 加载激励视频广告异常: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "加载异常: ${e.message}")
        }
    }
    
    override fun showRewardAd(activity: Activity, callback: AdCallback) {
        try {
            val ad = rewardAd
            if (ad == null) {
                callback.onAdLoadFailed(-1, "广告未加载")
                return
            }
            
            // 防止奖励重复发放的标志
            var rewardGranted = false
            
            // 设置广告交互监听
            ad.setRewardAdInteractionListener(object : TTRewardVideoAd.RewardAdInteractionListener {
                override fun onAdShow() {
                    AppLog.put("$TAG: 激励视频广告展示")
                    callback.onAdShow()
                }
                
                override fun onAdVideoBarClick() {
                    AppLog.put("$TAG: 激励视频广告点击")
                    callback.onAdClicked()
                }
                
                override fun onAdClose() {
                    AppLog.put("$TAG: 激励视频广告关闭")
                    callback.onAdClosed()
                    rewardAd = null
                }
                
                override fun onVideoComplete() {
                    AppLog.put("$TAG: 激励视频播放完成")
                }
                
                override fun onVideoError() {
                    AppLog.put("$TAG: 激励视频播放错误")
                    callback.onAdLoadFailed(-1, "视频播放错误")
                }
                
                override fun onRewardVerify(
                    rewardVerify: Boolean,
                    rewardAmount: Int,
                    rewardName: String?,
                    errorCode: Int,
                    errorMsg: String?
                ) {
                    AppLog.put("$TAG: 激励视频奖励验证: verify=$rewardVerify, granted=$rewardGranted")
                    if (rewardVerify && !rewardGranted) {
                        rewardGranted = true
                        AppLog.put("$TAG: 激励视频奖励验证成功 - $rewardName: $rewardAmount")
                        callback.onRewardEarned()
                    } else if (!rewardVerify) {
                        AppLog.put("$TAG: 激励视频奖励验证失败 - code: $errorCode, msg: $errorMsg")
                    }
                }
                
                override fun onRewardArrived(isRewardValid: Boolean, rewardType: Int, extraInfo: android.os.Bundle?) {
                    AppLog.put("$TAG: 激励视频奖励到达: valid=$isRewardValid, granted=$rewardGranted")
                    if (isRewardValid && !rewardGranted) {
                        rewardGranted = true
                        AppLog.put("$TAG: 激励视频奖励到达")
                        callback.onRewardEarned()
                    }
                }
                
                override fun onSkippedVideo() {
                    AppLog.put("$TAG: 激励视频跳过")
                }
            })
            
            // 显示广告
            ad.showRewardVideoAd(activity)
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 显示激励视频广告异常: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "显示异常: ${e.message}")
        }
    }
    
    override fun loadReminderAd(callback: AdCallback) {
        try {
            val native = adNative
            if (native == null) {
                callback.onAdLoadFailed(-1, "广告加载器未初始化")
                return
            }
            
            // 使用rewardAdId作为阅读提醒广告位ID，类型是插全屏
            val adId = currentConfig?.rewardAdId?.ifEmpty { DEFAULT_REWARD_AD_ID } ?: DEFAULT_REWARD_AD_ID
            AppLog.put("$TAG: 开始加载阅读提醒广告（插全屏），adId=$adId")
            
            // 创建广告位
            val adSlot = AdSlot.Builder()
                .setCodeId(adId)
                .setOrientation(TTAdConstant.VERTICAL) // 竖屏
                .build()
            
            // 加载全屏视频广告（插全屏类型）
            native.loadFullScreenVideoAd(adSlot, object : TTAdNative.FullScreenVideoAdListener {
                override fun onFullScreenVideoAdLoad(ad: TTFullScreenVideoAd?) {
                    if (ad == null) {
                        callback.onAdLoadFailed(-1, "广告对象为空")
                        return
                    }
                    
                    reminderAd = ad
                    AppLog.put("$TAG: 阅读提醒广告加载成功")
                    callback.onAdLoaded()
                }
                
                override fun onFullScreenVideoCached() {
                    AppLog.put("$TAG: 阅读提醒广告缓存完成")
                }
                
                override fun onFullScreenVideoCached(ad: TTFullScreenVideoAd?) {
                    AppLog.put("$TAG: 阅读提醒广告缓存完成")
                }
                
                override fun onError(code: Int, message: String?) {
                    AppLog.put("$TAG: 阅读提醒广告加载失败 - code: $code, msg: $message")
                    callback.onAdLoadFailed(code, message ?: "加载失败")
                }
            })
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 加载阅读提醒广告异常: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "加载异常: ${e.message}")
        }
    }
    
    override fun showReminderAd(activity: Activity, callback: AdCallback) {
        try {
            val ad = reminderAd
            if (ad == null) {
                callback.onAdLoadFailed(-1, "广告未加载")
                return
            }
            
            // 设置广告交互监听
            ad.setFullScreenVideoAdInteractionListener(object : TTFullScreenVideoAd.FullScreenVideoAdInteractionListener {
                override fun onAdShow() {
                    AppLog.put("$TAG: 阅读提醒广告展示")
                    callback.onAdShow()
                }
                
                override fun onAdVideoBarClick() {
                    AppLog.put("$TAG: 阅读提醒广告点击")
                    callback.onAdClicked()
                }
                
                override fun onAdClose() {
                    AppLog.put("$TAG: 阅读提醒广告关闭")
                    callback.onAdClosed()
                    reminderAd = null
                }
                
                override fun onVideoComplete() {
                    AppLog.put("$TAG: 阅读提醒广告视频播放完成")
                    // 视频播放完成，触发奖励回调
                    callback.onRewardEarned()
                }
                
                override fun onSkippedVideo() {
                    AppLog.put("$TAG: 阅读提醒广告视频跳过")
                }
            })
            
            // 显示广告
            ad.showFullScreenVideoAd(activity)
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 显示阅读提醒广告异常: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "显示异常: ${e.message}")
        }
    }
    
    // 免费会员激励视频广告
    @Volatile
    private var rewardVipAd: TTRewardVideoAd? = null
    
    override fun loadRewardVipAd(adId: String, callback: AdCallback) {
        loadRewardVipAdWithActivity(null, adId, callback)
    }
    
    /**
     * 使用Activity Context加载免费会员激励广告
     * 聚合模式下某些ADN的Server Bidding需要Activity Context
     */
    fun loadRewardVipAdWithActivity(activity: Activity?, adId: String, callback: AdCallback) {
        try {
            // 聚合模式下优先使用Activity Context创建adNative，避免NullPointerException
            var native = adNative
            if (activity != null && currentConfig?.useMediation == true) {
                try {
                    native = TTAdSdk.getAdManager().createAdNative(activity)
                    AppLog.put("$TAG: 聚合模式下使用Activity Context创建adNative")
                } catch (e: Exception) {
                    AppLog.put("$TAG: 使用Activity Context创建adNative失败，回退到默认: ${e.message}")
                }
            }
            
            if (native == null) {
                AppLog.put("$TAG: AdNative未初始化")
                callback.onAdLoadFailed(-1, "AdNative未初始化")
                return
            }
            
            AppLog.put("$TAG: 开始加载免费会员激励广告，adId=$adId, useMediation=${currentConfig?.useMediation}")
            
            val builder = AdSlot.Builder()
                .setCodeId(adId)
                .setOrientation(TTAdConstant.VERTICAL)
            
            // 尝试开启ADN错误详情（部分SDK版本支持），便于排查聚合模式下各ADN的具体失败原因
            try {
                val method = builder.javaClass.getMethod("setExtraObject", String::class.java, Any::class.java)
                method.invoke(builder, "show_adn_load_error_detail", true)
                AppLog.put("$TAG: 已开启ADN错误详情")
            } catch (_: Exception) {
                // 当前SDK版本不支持此方法，忽略
            }
            
            val adSlot = builder.build()
            
            native.loadRewardVideoAd(adSlot, object : TTAdNative.RewardVideoAdListener {
                override fun onError(code: Int, message: String?) {
                    AppLog.put("$TAG: 免费会员激励广告加载失败: $code - $message")
                    callback.onAdLoadFailed(code, message ?: "加载失败")
                }
                
                override fun onRewardVideoAdLoad(ad: TTRewardVideoAd?) {
                    AppLog.put("$TAG: 免费会员激励广告加载成功")
                    rewardVipAd = ad
                }
                
                override fun onRewardVideoCached() {
                    AppLog.put("$TAG: 免费会员激励广告缓存成功")
                    callback.onAdLoaded()
                }
                
                override fun onRewardVideoCached(ad: TTRewardVideoAd?) {
                    AppLog.put("$TAG: 免费会员激励广告缓存成功(带参数)")
                    rewardVipAd = ad
                    callback.onAdLoaded()
                }
            })
        } catch (e: Exception) {
            AppLog.put("$TAG: 加载免费会员激励广告异常: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "加载异常: ${e.message}")
        }
    }
    
    override fun showRewardVipAd(activity: Activity, callback: AdCallback) {
        try {
            val ad = rewardVipAd
            if (ad == null) {
                AppLog.put("$TAG: 免费会员激励广告未加载")
                callback.onAdLoadFailed(-1, "广告未加载")
                return
            }
            
            // 防止奖励重复发放的标志
            var rewardGranted = false
            
            ad.setRewardAdInteractionListener(object : TTRewardVideoAd.RewardAdInteractionListener {
                override fun onAdShow() {
                    AppLog.put("$TAG: 免费会员激励广告展示")
                    callback.onAdShow()
                }
                
                override fun onAdVideoBarClick() {
                    AppLog.put("$TAG: 免费会员激励广告点击")
                    callback.onAdClicked()
                }
                
                override fun onAdClose() {
                    AppLog.put("$TAG: 免费会员激励广告关闭")
                    callback.onAdClosed()
                    rewardVipAd = null
                }
                
                override fun onVideoComplete() {
                    AppLog.put("$TAG: 免费会员激励广告视频播放完成")
                }
                
                override fun onVideoError() {
                    AppLog.put("$TAG: 免费会员激励广告视频播放错误")
                }
                
                override fun onRewardVerify(
                    rewardVerify: Boolean,
                    rewardAmount: Int,
                    rewardName: String?,
                    errorCode: Int,
                    errorMsg: String?
                ) {
                    AppLog.put("$TAG: 免费会员激励广告奖励验证: verify=$rewardVerify, amount=$rewardAmount, granted=$rewardGranted")
                    if (rewardVerify && !rewardGranted) {
                        rewardGranted = true
                        callback.onRewardEarned()
                    }
                }
                
                override fun onRewardArrived(isRewardValid: Boolean, rewardType: Int, extraInfo: android.os.Bundle?) {
                    AppLog.put("$TAG: 免费会员激励广告奖励到达: valid=$isRewardValid, type=$rewardType, granted=$rewardGranted")
                    if (isRewardValid && !rewardGranted) {
                        rewardGranted = true
                        callback.onRewardEarned()
                    }
                }
                
                override fun onSkippedVideo() {
                    AppLog.put("$TAG: 免费会员激励广告视频跳过")
                }
            })
            
            ad.showRewardVideoAd(activity)
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 显示免费会员激励广告异常: ${e.message}", e)
            e.printOnDebug()
            callback.onAdLoadFailed(-1, "显示异常: ${e.message}")
        }
    }
    
    override fun destroy() {
        try {
            splashAd = null
            interstitialAd = null
            bannerAd?.destroy()
            bannerAd = null
            rewardAd = null
            reminderAd = null
            rewardVipAd = null
            adNative = null
            currentConfig = null
            AppLog.put("$TAG: 资源已释放")
        } catch (e: Exception) {
            AppLog.put("$TAG: 释放资源异常: ${e.message}", e)
            e.printOnDebug()
        }
    }
}
