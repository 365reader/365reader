package io.legado.app.ui.book.read

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import com.bytedance.sdk.openadsdk.*
import io.legado.app.R
import io.legado.app.ad.AdCallback
import io.legado.app.ad.AdConfig
import io.legado.app.constant.AppLog
import io.legado.app.ui.vip.VipPurchaseActivity

/**
 * 章节结束广告对话框
 * 
 * 使用穿山甲聚合SDK模板渲染信息流广告展示
 * 展示样式：
 * - 顶部提示文字
 * - 右上角关闭按钮
 * - 免广告按钮
 * - 中间嵌入信息流广告
 */
class ChapterEndAdDialog(
    context: Context,
    private val adConfig: AdConfig?,
    private val callback: AdCallback?
) : Dialog(context, R.style.TransparentDialog) {

    companion object {
        private const val TAG = "ChapterEndAdDialog"
        private const val DEFAULT_INTERSTITIAL_AD_ID = "901121365"
    }

    private lateinit var flAdContainer: FrameLayout
    private lateinit var progressLoading: ProgressBar
    private lateinit var ivClose: ImageView
    private lateinit var tvNoAd: TextView
    private lateinit var tvBottomHint: TextView

    // 原生SDK使用TTNativeExpressAd
    private var expressAd: TTNativeExpressAd? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_chapter_end_ad)
        
        // 设置对话框大小自适应内容
        window?.apply {
            setLayout(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            setGravity(Gravity.CENTER)
            setBackgroundDrawableResource(android.R.color.transparent)
            setDimAmount(0.5f)
        }
        
        setCanceledOnTouchOutside(true)
        
        setOnCancelListener {
            AppLog.put("$TAG: 对话框被取消")
            if (!callbackInvoked) {
                callbackInvoked = true
                callback?.onAdClosed()
            }
        }

        initViews()
        
        // 根据是否使用聚合SDK选择加载方式
        val useMediation = adConfig?.useMediation ?: true
        if (useMediation) {
            loadMediationFeedAd()
        } else {
            loadNativeExpressAd()
        }
    }

    private fun initViews() {
        flAdContainer = findViewById(R.id.fl_ad_container)
        progressLoading = findViewById(R.id.progress_loading)
        ivClose = findViewById(R.id.iv_close)
        tvNoAd = findViewById(R.id.tv_no_ad)
        tvBottomHint = findViewById(R.id.tv_bottom_hint)

        ivClose.setOnClickListener {
            AppLog.put("$TAG: 用户点击关闭按钮")
            dismissAndCallback()
        }

        tvNoAd.setOnClickListener {
            AppLog.put("$TAG: 用户点击免广告按钮")
            dismissAndCallback()
            try {
                VipPurchaseActivity.start(context)
            } catch (e: Exception) {
                AppLog.put("$TAG: 跳转VIP页面失败: ${e.message}")
            }
        }
    }

    /**
     * 加载聚合SDK信息流广告
     * 使用模板渲染方式（loadNativeExpressAd）
     * 注意：穿山甲聚合后台的广告位必须配置为"模板渲染"类型
     */
    private fun loadMediationFeedAd() {
        try {
            if (!TTAdSdk.isSdkReady()) {
                AppLog.put("$TAG: SDK未就绪，关闭对话框")
                dismissAndCallback()
                return
            }

            val adNative = TTAdSdk.getAdManager().createAdNative(context)
            val adId = adConfig?.interstitialAdId?.ifEmpty { DEFAULT_INTERSTITIAL_AD_ID } 
                ?: DEFAULT_INTERSTITIAL_AD_ID

            // 使用dp单位，高度设为0表示自适应
            val displayMetrics = context.resources.displayMetrics
            val screenWidthDp = displayMetrics.widthPixels / displayMetrics.density
            val adWidthDp = screenWidthDp - 48 // 左右各留24dp边距
            val adHeightDp = 0f // 0表示高度自适应

            AppLog.put("$TAG: 开始加载聚合模板信息流广告，adId=$adId, size=${adWidthDp}x${adHeightDp}dp")

            val adSlot = AdSlot.Builder()
                .setCodeId(adId)
                .setExpressViewAcceptedSize(adWidthDp, adHeightDp) // 模板渲染使用dp单位
                .setAdCount(1)
                .build()

            // 使用模板渲染接口loadNativeExpressAd
            adNative.loadNativeExpressAd(adSlot, object : TTAdNative.NativeExpressAdListener {
                override fun onNativeExpressAdLoad(ads: MutableList<TTNativeExpressAd>?) {
                    if (ads.isNullOrEmpty()) {
                        AppLog.put("$TAG: 聚合模板信息流广告列表为空")
                        onAdLoadFailed(-1, "广告列表为空")
                        return
                    }

                    val ad = ads[0]
                    expressAd = ad
                    AppLog.put("$TAG: 聚合模板信息流广告加载成功，开始渲染")
                    
                    ad.setExpressInteractionListener(object : TTNativeExpressAd.ExpressAdInteractionListener {
                        override fun onAdClicked(view: View?, type: Int) {
                            AppLog.put("$TAG: 聚合模板广告点击")
                            callback?.onAdClicked()
                        }

                        override fun onAdShow(view: View?, type: Int) {
                            AppLog.put("$TAG: 聚合模板广告展示")
                            callback?.onAdShow()
                        }

                        override fun onRenderFail(view: View?, msg: String?, code: Int) {
                            AppLog.put("$TAG: 聚合模板广告渲染失败 - code: $code, msg: $msg")
                            onAdLoadFailed(code, msg ?: "渲染失败")
                        }

                        override fun onRenderSuccess(view: View?, width: Float, height: Float) {
                            AppLog.put("$TAG: 聚合模板广告渲染成功 - size: ${width}x${height}")
                            showAdView(view ?: ad.expressAdView)
                        }
                    })
                    
                    ad.render()
                }

                override fun onError(code: Int, message: String?) {
                    AppLog.put("$TAG: 聚合模板信息流广告加载失败 - code: $code, msg: $message")
                    onAdLoadFailed(code, message ?: "加载失败")
                }
            })

        } catch (e: Exception) {
            AppLog.put("$TAG: 加载聚合广告异常: ${e.message}", e)
            onAdLoadFailed(-1, "加载异常: ${e.message}")
        }
    }

    /**
     * 加载原生SDK模板渲染信息流广告（非聚合模式）
     */
    private fun loadNativeExpressAd() {
        try {
            if (!TTAdSdk.isSdkReady()) {
                AppLog.put("$TAG: SDK未就绪，关闭对话框")
                dismissAndCallback()
                return
            }

            val adNative = TTAdSdk.getAdManager().createAdNative(context)
            val adId = adConfig?.interstitialAdId?.ifEmpty { DEFAULT_INTERSTITIAL_AD_ID } 
                ?: DEFAULT_INTERSTITIAL_AD_ID

            val displayMetrics = context.resources.displayMetrics
            val screenWidth = displayMetrics.widthPixels / displayMetrics.density
            val adWidth = screenWidth - 48
            val adHeight = 0f

            AppLog.put("$TAG: 开始加载原生信息流广告，adId=$adId, size=${adWidth}x${adHeight}")

            val adSlot = AdSlot.Builder()
                .setCodeId(adId)
                .setExpressViewAcceptedSize(adWidth, adHeight)
                .setAdCount(1)
                .build()

            adNative.loadNativeExpressAd(adSlot, object : TTAdNative.NativeExpressAdListener {
                override fun onNativeExpressAdLoad(ads: MutableList<TTNativeExpressAd>?) {
                    if (ads.isNullOrEmpty()) {
                        AppLog.put("$TAG: 信息流广告列表为空")
                        onAdLoadFailed(-1, "广告列表为空")
                        return
                    }

                    val ad = ads[0]
                    expressAd = ad
                    AppLog.put("$TAG: 信息流广告加载成功，开始渲染")
                    
                    ad.setExpressInteractionListener(object : TTNativeExpressAd.ExpressAdInteractionListener {
                        override fun onAdClicked(view: View?, type: Int) {
                            AppLog.put("$TAG: 信息流广告点击")
                            callback?.onAdClicked()
                        }

                        override fun onAdShow(view: View?, type: Int) {
                            AppLog.put("$TAG: 信息流广告展示")
                            callback?.onAdShow()
                        }

                        override fun onRenderFail(view: View?, msg: String?, code: Int) {
                            AppLog.put("$TAG: 信息流广告渲染失败 - code: $code, msg: $msg")
                            onAdLoadFailed(code, msg ?: "渲染失败")
                        }

                        override fun onRenderSuccess(view: View?, width: Float, height: Float) {
                            AppLog.put("$TAG: 信息流广告渲染成功 - size: ${width}x${height}")
                            showAdView(view ?: ad.expressAdView)
                        }
                    })
                    
                    ad.render()
                }

                override fun onError(code: Int, message: String?) {
                    AppLog.put("$TAG: 信息流广告加载失败 - code: $code, msg: $message")
                    onAdLoadFailed(code, message ?: "加载失败")
                }
            })

        } catch (e: Exception) {
            AppLog.put("$TAG: 加载广告异常: ${e.message}", e)
            onAdLoadFailed(-1, "加载异常: ${e.message}")
        }
    }

    /**
     * 显示广告视图
     */
    private fun showAdView(adView: View?) {
        progressLoading.visibility = View.GONE
        tvBottomHint.visibility = View.GONE
        
        if (adView != null) {
            (adView.parent as? ViewGroup)?.removeView(adView)
            flAdContainer.removeAllViews()
            flAdContainer.addView(adView)
            callback?.onAdLoaded()
        } else {
            AppLog.put("$TAG: 广告视图为空")
            onAdLoadFailed(-1, "广告视图为空")
        }
    }

    private var callbackInvoked = false

    private fun onAdLoadFailed(code: Int, msg: String) {
        if (!callbackInvoked) {
            callbackInvoked = true
            callback?.onAdLoadFailed(code, msg)
        }
        dismiss()
    }

    private fun dismissAndCallback() {
        if (!callbackInvoked) {
            callbackInvoked = true
            callback?.onAdClosed()
        }
        dismiss()
    }

    override fun dismiss() {
        try {
            expressAd?.destroy()
            expressAd = null
        } catch (e: Exception) {
            AppLog.put("$TAG: 销毁广告异常: ${e.message}")
        }
        super.dismiss()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        AppLog.put("$TAG: 用户按返回键关闭广告")
        dismissAndCallback()
    }
}
