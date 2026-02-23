package io.legado.app.ad

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.bytedance.sdk.openadsdk.*
import io.legado.app.BuildConfig
import io.legado.app.constant.AppLog
import io.legado.app.utils.printOnDebug
import java.lang.ref.WeakReference

/**
 * Banner 广告预加载器（单例）
 * 
 * 用于在用户进入阅读页之前预先加载 Banner 广告，
 * 进入阅读页时可以直接展示已缓存的广告，提升用户体验。
 * 
 * 使用方式：
 * 1. 在书架页面点击书籍时调用 preload() 预加载广告
 * 2. 在阅读页面调用 showPreloadedAd() 展示预加载的广告
 * 3. 如果预加载的广告不可用，会自动降级为实时加载
 */
object BannerAdPreloader {
    
    private const val TAG = "BannerAdPreloader"
    private const val DEFAULT_BANNER_AD_ID = "901121246"
    
    // 预加载的广告实例
    @Volatile
    private var preloadedAd: TTNativeExpressAd? = null
    
    // 预加载的广告 View
    @Volatile
    private var preloadedAdView: View? = null
    
    // 预加载状态
    @Volatile
    private var isPreloading = false
    
    // 预加载是否成功
    @Volatile
    private var isPreloadSuccess = false
    
    // 预加载时间戳（用于判断广告是否过期）
    @Volatile
    private var preloadTimestamp: Long = 0
    
    // 广告有效期（30分钟）
    private const val AD_EXPIRE_TIME = 30 * 60 * 1000L
    
    // 上下文弱引用
    private var contextRef: WeakReference<Context>? = null
    
    /**
     * 预加载 Banner 广告
     * 
     * 建议在以下时机调用：
     * - 用户点击书籍准备进入阅读页时
     * - 书架页面初始化完成后
     * 
     * @param context 上下文
     */
    fun preload(context: Context) {
        try {
            // 避免重复预加载
            if (isPreloading) {
                AppLog.put("$TAG: 正在预加载中，跳过")
                return
            }
            
            // 如果已有有效的预加载广告，跳过
            if (isPreloadSuccess && !isAdExpired()) {
                AppLog.put("$TAG: 已有有效的预加载广告，跳过")
                return
            }
            
            // 检查广告配置
            val config = AdManager.getConfig()
            if (config == null || !config.bannerEnabled) {
                AppLog.put("$TAG: Banner 广告未启用，跳过预加载")
                return
            }
            
            contextRef = WeakReference(context.applicationContext)
            isPreloading = true
            isPreloadSuccess = false
            
            AppLog.put("$TAG: 开始预加载 Banner 广告")
            
            // 获取广告加载器
            val adNative = TTAdSdk.getAdManager()?.createAdNative(context.applicationContext)
            if (adNative == null) {
                AppLog.put("$TAG: 广告加载器创建失败")
                isPreloading = false
                return
            }
            
            // 获取屏幕宽度
            val displayMetrics = context.resources.displayMetrics
            val widthDp = displayMetrics.widthPixels / displayMetrics.density
            val heightDp = 60f
            
            // 创建广告位
            val bannerAdId = config.bannerAdId?.ifEmpty { DEFAULT_BANNER_AD_ID } ?: DEFAULT_BANNER_AD_ID
            val adSlot = AdSlot.Builder()
                .setCodeId(bannerAdId)
                .setExpressViewAcceptedSize(widthDp, heightDp)
                .setAdCount(1)
                .build()
            
            AppLog.put("$TAG: 预加载参数 - codeId: $bannerAdId, size: ${widthDp}x${heightDp}")
            
            // 加载广告
            adNative.loadBannerExpressAd(adSlot, object : TTAdNative.NativeExpressAdListener {
                override fun onNativeExpressAdLoad(ads: MutableList<TTNativeExpressAd>?) {
                    if (ads.isNullOrEmpty()) {
                        AppLog.put("$TAG: 预加载广告列表为空")
                        isPreloading = false
                        return
                    }
                    
                    val ad = ads[0]
                    preloadedAd = ad
                    
                    // 禁用自动刷新，避免翻页时闪烁
                    try {
                        ad.setSlideIntervalTime(0)
                    } catch (e: Exception) {
                        AppLog.put("$TAG: 设置Banner刷新间隔失败: ${e.message}")
                    }
                    
                    AppLog.put("$TAG: 预加载广告加载成功，开始渲染")
                    
                    // 设置渲染监听
                    ad.setExpressInteractionListener(object : TTNativeExpressAd.ExpressAdInteractionListener {
                        override fun onAdClicked(view: View?, type: Int) {
                            AppLog.put("$TAG: 预加载广告被点击")
                        }
                        
                        override fun onAdShow(view: View?, type: Int) {
                            AppLog.put("$TAG: 预加载广告展示")
                        }
                        
                        override fun onRenderFail(view: View?, msg: String?, code: Int) {
                            AppLog.put("$TAG: 预加载广告渲染失败 - code: $code, msg: $msg")
                            isPreloading = false
                            isPreloadSuccess = false
                        }
                        
                        override fun onRenderSuccess(view: View?, width: Float, height: Float) {
                            AppLog.put("$TAG: 预加载广告渲染成功 - size: ${width}x${height}")
                            preloadedAdView = view ?: ad.expressAdView
                            preloadTimestamp = System.currentTimeMillis()
                            isPreloading = false
                            isPreloadSuccess = true
                            AppLog.put("$TAG: Banner 广告预加载完成")
                        }
                    })
                    
                    // 渲染广告
                    ad.render()
                }
                
                override fun onError(code: Int, message: String?) {
                    AppLog.put("$TAG: 预加载广告失败 - code: $code, msg: $message")
                    isPreloading = false
                    isPreloadSuccess = false
                }
            })
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 预加载异常: ${e.message}", e)
            e.printOnDebug()
            isPreloading = false
            isPreloadSuccess = false
        }
    }
    
    /**
     * 展示预加载的广告
     * 
     * @param container 广告容器
     * @param callback 广告回调
     * @return true 表示使用了预加载的广告，false 表示需要实时加载
     */
    fun showPreloadedAd(container: ViewGroup, callback: AdCallback): Boolean {
        try {
            // 检查预加载广告是否可用
            if (!isPreloadSuccess || isAdExpired()) {
                AppLog.put("$TAG: 预加载广告不可用或已过期，需要实时加载")
                clearPreloadedAd()
                return false
            }
            
            val adView = preloadedAdView
            if (adView == null) {
                AppLog.put("$TAG: 预加载广告 View 为空，需要实时加载")
                clearPreloadedAd()
                return false
            }
            
            // 从旧的父容器移除
            (adView.parent as? ViewGroup)?.removeView(adView)
            
            // 添加到新容器
            container.removeAllViews()
            container.addView(adView)
            
            AppLog.put("$TAG: 使用预加载的广告展示成功")
            
            // 通知回调
            callback.onAdLoaded()
            callback.onAdShow()
            
            // 设置点击监听（重新设置以确保回调正确）
            preloadedAd?.setExpressInteractionListener(object : TTNativeExpressAd.ExpressAdInteractionListener {
                override fun onAdClicked(view: View?, type: Int) {
                    AppLog.put("$TAG: 预加载广告点击回调触发，准备调用外部callback")
                    callback.onAdClicked()
                    AppLog.put("$TAG: 预加载广告点击回调已调用外部callback")
                }
                
                override fun onAdShow(view: View?, type: Int) {
                    // 已经通知过了
                }
                
                override fun onRenderFail(view: View?, msg: String?, code: Int) {
                    // 预加载时已渲染成功，这里不应该触发
                }
                
                override fun onRenderSuccess(view: View?, width: Float, height: Float) {
                    // 预加载时已渲染成功
                }
            })
            
            // 标记已使用，下次需要重新预加载
            isPreloadSuccess = false
            
            return true
            
        } catch (e: Exception) {
            AppLog.put("$TAG: 展示预加载广告异常: ${e.message}", e)
            e.printOnDebug()
            clearPreloadedAd()
            return false
        }
    }
    
    /**
     * 检查是否有可用的预加载广告
     */
    fun hasPreloadedAd(): Boolean {
        return isPreloadSuccess && !isAdExpired() && preloadedAdView != null
    }
    
    /**
     * 检查广告是否过期
     */
    private fun isAdExpired(): Boolean {
        if (preloadTimestamp == 0L) return true
        return System.currentTimeMillis() - preloadTimestamp > AD_EXPIRE_TIME
    }
    
    /**
     * 清除预加载的广告
     */
    fun clearPreloadedAd() {
        try {
            preloadedAd?.destroy()
            preloadedAd = null
            preloadedAdView = null
            isPreloadSuccess = false
            preloadTimestamp = 0
            AppLog.put("$TAG: 预加载广告已清除")
        } catch (e: Exception) {
            AppLog.put("$TAG: 清除预加载广告异常: ${e.message}", e)
        }
    }
    
    /**
     * 销毁预加载器
     */
    fun destroy() {
        clearPreloadedAd()
        contextRef = null
        isPreloading = false
    }
}
