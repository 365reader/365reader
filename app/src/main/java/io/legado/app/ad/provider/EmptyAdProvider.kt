package io.legado.app.ad.provider

import android.app.Activity
import android.content.Context
import android.view.ViewGroup
import io.legado.app.ad.AdCallback
import io.legado.app.ad.AdConfig

/**
 * 空广告提供者实现
 * 
 * 这是一个空实现，用于无广告场景（ad_provider='none'）。
 * 所有方法都不执行任何实际操作，不会加载或展示任何广告。
 * 
 * 使用场景：
 * 1. 后台配置广告提供商为 "none" 时
 * 2. VIP用户免广告时
 * 3. 广告SDK初始化失败时的降级方案
 * 4. 测试环境中不需要真实广告时
 * 
 * 特点：
 * - 所有加载方法立即返回，不执行任何操作
 * - 不会触发任何回调
 * - 不消耗任何系统资源
 * - 线程安全
 */
class EmptyAdProvider : IAdProvider {
    
    /**
     * 初始化广告SDK
     * 空实现，不执行任何操作
     */
    override fun init(context: Context, config: AdConfig) {
        // 空实现，无需初始化
    }
    
    /**
     * 加载开屏广告
     * 空实现，不加载任何广告
     */
    override fun loadSplashAd(
        activity: Activity,
        container: ViewGroup,
        callback: AdCallback
    ) {
        // 空实现，不加载广告
    }
    
    /**
     * 加载插屏广告
     * 空实现，不加载任何广告
     */
    override fun loadInterstitialAd(callback: AdCallback) {
        // 空实现，不加载广告
    }
    
    /**
     * 展示插屏广告
     * 空实现，不展示任何广告
     */
    override fun showInterstitialAd(activity: Activity, callback: AdCallback) {
        // 空实现，不展示广告
    }
    
    /**
     * 加载Banner广告
     * 空实现，不加载任何广告
     */
    override fun loadBannerAd(container: ViewGroup, callback: AdCallback) {
        // 空实现，不加载广告
    }
    
    /**
     * 加载激励视频广告
     * 空实现，不加载任何广告
     */
    override fun loadRewardAd(callback: AdCallback) {
        // 空实现，不加载广告
    }
    
    /**
     * 展示激励视频广告
     * 空实现，不展示任何广告
     */
    override fun showRewardAd(activity: Activity, callback: AdCallback) {
        // 空实现，不展示广告
    }
    
    /**
     * 加载阅读提醒广告（插全屏广告）
     * 空实现，不加载任何广告
     */
    override fun loadReminderAd(callback: AdCallback) {
        // 空实现，不加载广告
    }
    
    /**
     * 展示阅读提醒广告（插全屏广告）
     * 空实现，不展示任何广告
     */
    override fun showReminderAd(activity: Activity, callback: AdCallback) {
        // 空实现，不展示广告
    }
    
    /**
     * 加载免费会员激励视频广告
     * 空实现，不加载任何广告
     */
    override fun loadRewardVipAd(adId: String, callback: AdCallback) {
        // 空实现，不加载广告
    }
    
    /**
     * 展示免费会员激励视频广告
     * 空实现，不展示任何广告
     */
    override fun showRewardVipAd(activity: Activity, callback: AdCallback) {
        // 空实现，不展示广告
    }
    
    /**
     * 释放资源
     * 空实现，无需释放任何资源
     */
    override fun destroy() {
        // 空实现，无需释放资源
    }
    
    /**
     * 获取提供者名称
     * @return 返回 "none" 表示无广告提供者
     */
    override fun getProviderName(): String {
        return "none"
    }
}
