package io.legado.app.ad.provider

import android.app.Activity
import android.content.Context
import android.view.ViewGroup
import io.legado.app.ad.AdCallback
import io.legado.app.ad.AdConfig

/**
 * 广告提供者接口
 * 
 * 这是一个统一的广告提供者接口，客户可以实现此接口来接入任意广告联盟。
 * 接口定义了广告SDK的完整生命周期管理，包括初始化、加载、展示和销毁。
 * 
 * 支持的广告类型：
 * - 开屏广告 (Splash Ad) - 使用splashAdId
 * - 插屏广告 (Interstitial Ad) - 用于章节结束广告，使用interstitialAdId，类型为全屏插屏广告
 * - Banner广告 (Banner Ad) - 用于底部常驻广告，使用bannerAdId
 * - 激励视频广告 (Reward Video Ad) - 使用rewardAdId
 * - 阅读提醒广告 (Reminder Ad) - 使用rewardAdId，类型为插全屏
 * 
 * 实现示例：
 * ```kotlin
 * class PangleAdProvider : IAdProvider {
 *     override fun init(context: Context, config: AdConfig) {
 *         // 初始化穿山甲SDK
 *     }
 *     
 *     override fun loadSplashAd(activity: Activity, container: ViewGroup, callback: AdCallback) {
 *         // 加载开屏广告
 *     }
 *     
 *     // ... 实现其他方法
 * }
 * ```
 */
interface IAdProvider {
    
    /**
     * 初始化广告SDK
     * 
     * 在使用任何广告功能之前必须先调用此方法进行初始化。
     * 通常在Application的onCreate中调用。
     * 
     * @param context 应用上下文，建议使用ApplicationContext
     * @param config 广告配置，包含AppID、广告位ID等信息
     */
    fun init(context: Context, config: AdConfig)
    
    /**
     * 加载开屏广告
     * 
     * 开屏广告是App启动时展示的全屏广告，通常在启动页展示。
     * 此方法会异步加载广告，加载完成后会自动展示在指定的容器中。
     * 
     * @param activity 当前Activity，用于展示广告
     * @param container 广告容器ViewGroup，广告将被添加到此容器中
     * @param callback 广告回调，用于监听广告的加载、展示、点击等事件
     */
    fun loadSplashAd(
        activity: Activity,
        container: ViewGroup,
        callback: AdCallback
    )
    
    /**
     * 加载插屏广告（全屏插屏类型）
     * 
     * 插屏广告用于章节结束时展示，使用interstitialAdId，类型为全屏插屏广告。
     * 此方法只负责加载广告，不会立即展示。加载成功后需要调用showInterstitialAd来展示。
     * 
     * 建议在需要展示前提前加载，以减少用户等待时间。
     * 
     * @param callback 广告回调，用于监听广告的加载状态
     */
    fun loadInterstitialAd(callback: AdCallback)
    
    /**
     * 展示插屏广告
     * 
     * 展示之前已经加载好的插屏广告。
     * 如果广告未加载或加载失败，会通过callback返回错误。
     * 
     * @param activity 当前Activity，用于展示广告
     * @param callback 广告回调，用于监听广告的展示、点击、关闭等事件
     */
    fun showInterstitialAd(activity: Activity, callback: AdCallback)
    
    /**
     * 加载Banner广告
     * 
     * Banner广告是横幅广告，用于阅读页面底部持续展示。
     * 此方法会异步加载广告，加载完成后会自动展示在指定的容器中。
     * 
     * Banner广告会持续展示，直到容器被移除或调用destroy方法。
     * 
     * @param container 广告容器ViewGroup，广告将被添加到此容器中
     * @param callback 广告回调，用于监听广告的加载、展示、点击等事件
     */
    fun loadBannerAd(container: ViewGroup, callback: AdCallback)
    
    /**
     * 加载激励视频广告
     * 
     * 激励视频广告是用户可以观看以获得奖励的视频广告。
     * 此方法只负责加载广告，不会立即展示。加载成功后需要调用showRewardAd来展示。
     * 
     * 建议在需要展示前提前加载，因为视频广告通常较大，加载时间较长。
     * 
     * @param callback 广告回调，用于监听广告的加载状态
     */
    fun loadRewardAd(callback: AdCallback)
    
    /**
     * 展示激励视频广告
     * 
     * 展示之前已经加载好的激励视频广告。
     * 如果广告未加载或加载失败，会通过callback返回错误。
     * 
     * 用户完整观看视频后，会触发callback的onRewardEarned回调。
     * 
     * @param activity 当前Activity，用于展示广告
     * @param callback 广告回调，用于监听广告的展示、完成、关闭等事件
     */
    fun showRewardAd(activity: Activity, callback: AdCallback)
    
    /**
     * 加载阅读提醒广告（插全屏广告）
     * 
     * 阅读提醒广告使用rewardAdId配置的广告位，类型为插全屏视频广告。
     * 此方法只负责加载广告，不会立即展示。加载成功后需要调用showReminderAd来展示。
     * 
     * @param callback 广告回调，用于监听广告的加载状态
     */
    fun loadReminderAd(callback: AdCallback)
    
    /**
     * 展示阅读提醒广告（插全屏广告）
     * 
     * 展示之前已经加载好的阅读提醒广告。
     * 
     * @param activity 当前Activity，用于展示广告
     * @param callback 广告回调，用于监听广告的展示、点击、关闭等事件
     */
    fun showReminderAd(activity: Activity, callback: AdCallback)
    
    /**
     * 加载免费会员激励视频广告
     * 
     * 使用专门的rewardVipAdId广告位，用于免费会员功能。
     * 
     * @param adId 广告位ID
     * @param callback 广告回调
     */
    fun loadRewardVipAd(adId: String, callback: AdCallback)
    
    /**
     * 展示免费会员激励视频广告
     * 
     * @param activity 当前Activity
     * @param callback 广告回调
     */
    fun showRewardVipAd(activity: Activity, callback: AdCallback)
    
    /**
     * 释放资源
     * 
     * 当不再需要使用广告功能时，调用此方法释放相关资源。
     * 通常在Activity的onDestroy或Application退出时调用。
     * 
     * 释放后如需再次使用，需要重新调用init方法初始化。
     */
    fun destroy()
    
    /**
     * 获取提供者名称
     * 
     * 返回当前广告提供者的名称标识，用于日志记录和调试。
     * 
     * @return 提供者名称，如 "pangle"、"gdt"、"baidu" 等
     */
    fun getProviderName(): String
}
