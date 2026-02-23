package io.legado.app.ui.book.read

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bytedance.sdk.openadsdk.AdSlot
import com.bytedance.sdk.openadsdk.TTAdNative
import com.bytedance.sdk.openadsdk.TTAdSdk
import com.bytedance.sdk.openadsdk.TTNativeExpressAd
import io.legado.app.R
import io.legado.app.ad.AdConfig
import io.legado.app.ad.AdManager
import io.legado.app.constant.AppLog
import io.legado.app.ui.vip.VipPurchaseActivity
import kotlin.math.abs

/**
 * 章节结束广告页面
 * 
 * 使用信息流广告（模板渲染）内嵌显示
 * 支持左滑关闭页面
 */
class ChapterEndAdActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "ChapterEndAdActivity"
        private const val DEFAULT_FEED_AD_ID = "901121253"
        private const val SWIPE_THRESHOLD = 100  // 滑动阈值
        private const val SWIPE_VELOCITY_THRESHOLD = 100  // 速度阈值
        
        const val RESULT_AD_CLOSED = 1001
        const val RESULT_AD_FAILED = 1002
        const val RESULT_AD_COMPLETED = 1003
        const val RESULT_SKIPPED = 1004
        
        fun start(activity: Activity, requestCode: Int = 0) {
            val intent = Intent(activity, ChapterEndAdActivity::class.java)
            if (requestCode > 0) {
                activity.startActivityForResult(intent, requestCode)
            } else {
                activity.startActivity(intent)
            }
        }
    }

    private lateinit var ivBack: ImageView
    private lateinit var tvNoAd: TextView
    private lateinit var tvClose: TextView
    private lateinit var flAdContainer: FrameLayout
    private lateinit var btnContinue: TextView
    private lateinit var rootLayout: FrameLayout
    private lateinit var tvQuote: TextView
    private lateinit var tvQuoteAuthor: TextView
    private lateinit var llVipBanner: LinearLayout
    private lateinit var llAdPlaceholder: LinearLayout

    private var expressAd: TTNativeExpressAd? = null
    private var adConfig: AdConfig? = null
    
    // 手势检测器
    private lateinit var gestureDetector: GestureDetector
    
    // 名言警句列表
    private val quotes = listOf(
        Pair("书籍是人类进步的阶梯。", "高尔基"),
        Pair("读书破万卷，下笔如有神。", "杜甫"),
        Pair("书山有路勤为径，学海无涯苦作舟。", "韩愈"),
        Pair("读一本好书，就是和许多高尚的人谈话。", "歌德"),
        Pair("书是人类进步的阶梯。", "高尔基"),
        Pair("知识就是力量。", "培根"),
        Pair("学而不思则罔，思而不学则殆。", "孔子"),
        Pair("读书使人充实，思考使人深邃。", "富兰克林"),
        Pair("书籍是全世界的营养品。", "莎士比亚"),
        Pair("立身以立学为先，立学以读书为本。", "欧阳修"),
        Pair("黑发不知勤学早，白首方悔读书迟。", "颜真卿"),
        Pair("旧书不厌百回读，熟读深思子自知。", "苏轼"),
        Pair("读书有三到：心到、眼到、口到。", "朱熹"),
        Pair("腹有诗书气自华。", "苏轼"),
        Pair("书到用时方恨少。", "陆游")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chapter_end_ad)
        
        adConfig = AdManager.getConfig()
        initGestureDetector()
        initViews()
        loadFeedAd()
    }
    
    /**
     * 初始化手势检测器
     */
    private fun initGestureDetector() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
                
                val diffX = e2.x - e1.x
                val diffY = e2.y - e1.y
                
                // 检测水平滑动手势（水平滑动距离大于垂直滑动距离）
                if (abs(diffX) > abs(diffY) && abs(diffX) > SWIPE_THRESHOLD && abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                    if (diffX < 0) {
                        // 左滑 → 页面向左退出
                        AppLog.put("$TAG: 用户左滑关闭")
                        closeWithSwipe(swipeLeft = true)
                        return true
                    } else {
                        // 右滑 → 页面向右退出
                        AppLog.put("$TAG: 用户右滑关闭")
                        closeWithSwipe(swipeLeft = false)
                        return true
                    }
                }
                return false
            }
        })
    }

    private fun initViews() {
        rootLayout = findViewById(R.id.root_layout)
        ivBack = findViewById(R.id.iv_back)
        tvNoAd = findViewById(R.id.tv_no_ad)
        tvClose = findViewById(R.id.iv_close)
        flAdContainer = findViewById(R.id.fl_ad_container)
        btnContinue = findViewById(R.id.btn_continue)
        tvQuote = findViewById(R.id.tv_quote)
        tvQuoteAuthor = findViewById(R.id.tv_quote_author)
        llVipBanner = findViewById(R.id.ll_vip_banner)
        llAdPlaceholder = findViewById(R.id.ll_ad_placeholder)

        // 随机显示名言
        showRandomQuote()
        
        // 启动会员横幅动画
        llVipBanner.post {
            startVipBannerAnimation()
        }

        // 设置根布局的触摸监听（用于检测滑动手势）
        rootLayout.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }

        // 返回按钮
        ivBack.setOnClickListener {
            AppLog.put("$TAG: 用户点击返回按钮")
            closeAndReturn()
        }

        // 关闭按钮
        tvClose.setOnClickListener {
            AppLog.put("$TAG: 用户点击关闭按钮")
            closeAndReturn()
        }

        // 免广告按钮
        tvNoAd.setOnClickListener {
            AppLog.put("$TAG: 用户点击免广告按钮")
            try {
                VipPurchaseActivity.start(this)
            } catch (e: Exception) {
                AppLog.put("$TAG: 跳转VIP页面失败: ${e.message}")
            }
        }

        // 会员推广横幅
        llVipBanner.setOnClickListener {
            AppLog.put("$TAG: 用户点击会员推广横幅")
            try {
                VipPurchaseActivity.start(this)
            } catch (e: Exception) {
                AppLog.put("$TAG: 跳转VIP页面失败: ${e.message}")
            }
        }

        // 提示文字点击也可以关闭
        btnContinue.setOnClickListener {
            AppLog.put("$TAG: 用户点击继续阅读")
            closeWithCompleted()
        }
    }
    
    /**
     * 随机显示一条名言
     */
    private fun showRandomQuote() {
        val quote = quotes.random()
        tvQuote.text = "「${quote.first}」"
        tvQuoteAuthor.text = "—— ${quote.second}"
    }
    
    /**
     * 启动会员横幅呼吸动画（放大缩小）
     */
    private fun startVipBannerAnimation() {
        val scaleX = ObjectAnimator.ofFloat(llVipBanner, "scaleX", 1f, 1.05f, 1f)
        val scaleY = ObjectAnimator.ofFloat(llVipBanner, "scaleY", 1f, 1.05f, 1f)
        
        val animatorSet = AnimatorSet()
        animatorSet.playTogether(scaleX, scaleY)
        animatorSet.duration = 1500
        animatorSet.interpolator = AccelerateDecelerateInterpolator()
        animatorSet.addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
                // 动画结束后重新开始
                if (!isFinishing && !isDestroyed) {
                    llVipBanner.postDelayed({
                        if (!isFinishing && !isDestroyed) {
                            startVipBannerAnimation()
                        }
                    }, 500)
                }
            }
        })
        animatorSet.start()
    }

    private fun showLoading() {
        llAdPlaceholder.visibility = View.VISIBLE
    }

    private fun hideLoading() {
        llAdPlaceholder.visibility = View.GONE
    }

    /**
     * 加载信息流广告（模板渲染）
     */
    private fun loadFeedAd() {
        showLoading()
        
        try {
            if (!TTAdSdk.isSdkReady()) {
                AppLog.put("$TAG: SDK未就绪")
                onAdLoadFailed(-1, "SDK未就绪")
                return
            }

            val adManager = TTAdSdk.getAdManager()
            if (adManager == null) {
                AppLog.put("$TAG: AdManager为空")
                onAdLoadFailed(-1, "AdManager为空")
                return
            }
            
            val adNative = adManager.createAdNative(this)
            val adId = adConfig?.interstitialAdId?.ifEmpty { DEFAULT_FEED_AD_ID } 
                ?: DEFAULT_FEED_AD_ID

            AppLog.put("$TAG: 开始加载信息流广告，adId=$adId")

            // 获取屏幕宽度
            val displayMetrics = resources.displayMetrics
            val screenWidthDp = (displayMetrics.widthPixels / displayMetrics.density).toInt()
            // 高度设为0表示自适应
            val adHeightDp = 0f

            val adSlot = AdSlot.Builder()
                .setCodeId(adId)
                .setAdCount(1)
                .setExpressViewAcceptedSize(screenWidthDp.toFloat(), adHeightDp)
                .build()

            adNative.loadNativeExpressAd(adSlot, object : TTAdNative.NativeExpressAdListener {
                override fun onNativeExpressAdLoad(ads: MutableList<TTNativeExpressAd>?) {
                    if (ads.isNullOrEmpty()) {
                        AppLog.put("$TAG: 广告列表为空")
                        onAdLoadFailed(-1, "广告列表为空")
                        return
                    }
                    
                    AppLog.put("$TAG: 信息流广告加载成功")
                    expressAd = ads[0]
                    renderAd()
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
     * 渲染广告
     */
    private fun renderAd() {
        val ad = expressAd ?: return
        
        ad.setExpressInteractionListener(object : TTNativeExpressAd.ExpressAdInteractionListener {
            override fun onAdClicked(view: View?, type: Int) {
                AppLog.put("$TAG: 广告被点击")
            }

            override fun onAdShow(view: View?, type: Int) {
                AppLog.put("$TAG: 广告展示")
                hideLoading()
            }

            override fun onRenderFail(view: View?, msg: String?, code: Int) {
                AppLog.put("$TAG: 广告渲染失败 - code: $code, msg: $msg")
                onAdLoadFailed(code, msg ?: "渲染失败")
            }

            override fun onRenderSuccess(view: View?, width: Float, height: Float) {
                AppLog.put("$TAG: 广告渲染成功 - width: $width, height: $height, view=${view != null}, expressAdView=${ad.expressAdView != null}")
                // 获取广告视图（优先使用回调的view，否则使用expressAdView）
                val adView = view ?: ad.expressAdView
                // 确保在主线程执行UI操作
                runOnUiThread {
                    hideLoading()
                    showAdView(adView)
                }
            }
        })

        // 开始渲染
        ad.render()
    }
    
    /**
     * 显示广告视图到容器
     */
    private fun showAdView(adView: View?) {
        AppLog.put("$TAG: showAdView 被调用, adView=${adView != null}")
        
        if (adView == null) {
            AppLog.put("$TAG: 广告视图为空，无法显示")
            return
        }
        
        try {
            AppLog.put("$TAG: 广告视图类型: ${adView.javaClass.name}, 宽度: ${adView.width}, 高度: ${adView.height}")
            
            // 隐藏占位符
            llAdPlaceholder.visibility = View.GONE
            
            // 先从父视图移除（如果有的话）
            val parent = adView.parent
            if (parent != null) {
                AppLog.put("$TAG: 广告视图有父视图: ${parent.javaClass.name}, 正在移除...")
                (parent as? android.view.ViewGroup)?.removeView(adView)
            }
            
            // 添加广告视图
            flAdContainer.addView(adView)
            
            // 强制重新布局
            adView.requestLayout()
            flAdContainer.requestLayout()
            
            AppLog.put("$TAG: 广告视图已添加到容器, 容器子视图数量: ${flAdContainer.childCount}")
        } catch (e: Exception) {
            AppLog.put("$TAG: 添加广告视图失败: ${e.message}", e)
        }
    }

    private fun onAdLoadFailed(code: Int, msg: String) {
        AppLog.put("$TAG: 广告加载失败 - code: $code, msg: $msg")
        runOnUiThread {
            hideLoading()
            // 广告加载失败时不立即关闭页面，而是显示名言和会员推广内容
            // 让用户可以手动点击继续阅读，避免"闪退"体验
            AppLog.put("$TAG: 广告加载失败，保留页面展示名言和会员推广")
            // 隐藏广告容器，只保留名言和会员推广
            flAdContainer.visibility = View.GONE
        }
    }

    private fun closeAndReturn() {
        setResult(RESULT_AD_CLOSED)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.anim_stay, R.anim.slide_out_left)
    }
    
    private fun closeWithCompleted() {
        setResult(RESULT_AD_COMPLETED)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.anim_stay, R.anim.slide_out_left)
    }
    
    /**
     * 滑动关闭，根据滑动方向选择退出动画
     */
    private fun closeWithSwipe(swipeLeft: Boolean) {
        setResult(RESULT_AD_COMPLETED)
        finish()
        @Suppress("DEPRECATION")
        if (swipeLeft) {
            overridePendingTransition(R.anim.anim_stay, R.anim.slide_out_left)
        } else {
            overridePendingTransition(R.anim.anim_stay, R.anim.slide_out_right)
        }
    }

    override fun onBackPressed() {
        AppLog.put("$TAG: 用户按返回键")
        closeAndReturn()
    }

    override fun onDestroy() {
        expressAd?.destroy()
        expressAd = null
        super.onDestroy()
    }
}
