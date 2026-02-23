package io.legado.app.ad.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.lifecycle.lifecycleScope
import io.legado.app.ad.AdCallback
import io.legado.app.ad.AdManager
import io.legado.app.ad.AdType
import io.legado.app.base.BaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.constant.Theme
import io.legado.app.databinding.ActivitySplashAdBinding
import io.legado.app.ui.main.MainActivity
import io.legado.app.utils.fullScreen
import io.legado.app.utils.setStatusBarColorAuto
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.launch

/**
 * 开屏广告页面
 * 
 * 功能：
 * 1. 展示开屏广告（由穿山甲SDK控制展示时长和跳过按钮）
 * 2. 超时处理（3秒）
 * 3. VIP 用户自动跳过
 * 4. 右上角跳过倒计时按钮
 * 
 * 使用方式：
 * ```kotlin
 * SplashAdActivity.start(context)
 * ```
 */
class SplashAdActivity : BaseActivity<ActivitySplashAdBinding>(
    fullScreen = true,
    theme = Theme.Transparent
) {

    override val binding by viewBinding(ActivitySplashAdBinding::inflate)
    
    private val handler = Handler(Looper.getMainLooper())
    private var hasAdShown = false // 是否已展示广告
    private var isFinishing = false // 是否正在结束
    private var countDownTimer: CountDownTimer? = null // 跳过倒计时
    
    companion object {
        private const val SKIP_COUNTDOWN_SECONDS = 5L // 跳过倒计时秒数
        
        /**
         * 启动开屏广告页面
         * 
         * @param context 上下文
         */
        fun start(context: Context) {
            val intent = Intent(context, SplashAdActivity::class.java)
            // 清除任务栈，作为新的任务根
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            context.startActivity(intent)
        }
    }
    
    // 超时任务
    private val timeoutRunnable = Runnable {
        if (!isFinishing) {
            AppLog.put("SplashAdActivity: 广告加载超时，跳转主页面")
            goToMainActivity()
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        AppLog.put("SplashAdActivity: 开屏广告页面已创建")
        android.util.Log.d("SplashAdActivity", "开屏广告页面已创建")
        
        // 设置跳过按钮点击事件
        binding.tvSkip.setOnClickListener {
            AppLog.put("SplashAdActivity: 用户点击跳过按钮")
            goToMainActivity()
        }
        
        // 检查是否应该显示广告
        lifecycleScope.launch {
            try {
                // 打印当前广告配置
                val config = AdManager.getConfig()
                val logMsg = "SplashAdActivity: 当前广告配置 - provider=${config?.adProvider}, splashAdId=${config?.splashAdId}, splashEnabled=${config?.splashEnabled}"
                AppLog.put(logMsg)
                android.util.Log.d("SplashAdActivity", logMsg)
                
                val isInitialized = AdManager.isInitialized()
                android.util.Log.d("SplashAdActivity", "AdManager.isInitialized=$isInitialized")
                
                val shouldShow = AdManager.shouldShowAd(AdType.SPLASH)
                android.util.Log.d("SplashAdActivity", "shouldShowAd=$shouldShow")
                AppLog.put("SplashAdActivity: shouldShowAd=${shouldShow}")
                
                if (shouldShow) {
                    // 应该显示广告
                    android.util.Log.d("SplashAdActivity", "开始加载广告")
                    loadAndShowAd()
                } else {
                    // 不应该显示广告（VIP用户或广告未启用），直接跳转
                    android.util.Log.d("SplashAdActivity", "不需要显示广告，直接跳转主页面")
                    AppLog.put("SplashAdActivity: 不需要显示广告，直接跳转主页面")
                    goToMainActivity()
                }
            } catch (e: Exception) {
                android.util.Log.e("SplashAdActivity", "检查广告状态异常", e)
                AppLog.put("SplashAdActivity: 检查广告状态异常 - ${e.message}", e)
                goToMainActivity()
            }
        }
    }
    
    /**
     * 加载并展示广告
     */
    private fun loadAndShowAd() {
        try {
            // 启动超时定时器（3秒）
            handler.postDelayed(timeoutRunnable, 3000)
            
            // 加载开屏广告
            AppLog.put("SplashAdActivity: 开始加载开屏广告")
            AdManager.showSplashAd(
                activity = this,
                container = binding.flAdContainer,
                callback = object : AdCallback {
                    override fun onAdLoaded() {
                        AppLog.put("SplashAdActivity: 开屏广告加载成功")
                        // 取消超时定时器
                        handler.removeCallbacks(timeoutRunnable)
                    }
                    
                    override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                        AppLog.put("SplashAdActivity: 开屏广告加载失败 - $errorCode: $errorMsg")
                        // 加载失败，取消超时定时器并跳转
                        handler.removeCallbacks(timeoutRunnable)
                        goToMainActivity()
                    }
                    
                    override fun onAdShow() {
                        AppLog.put("SplashAdActivity: 开屏广告展示成功")
                        hasAdShown = true
                        // 显示跳过按钮并开始倒计时
                        startSkipCountdown()
                    }
                    
                    override fun onAdShowFailed(errorCode: Int, errorMsg: String) {
                        AppLog.put("SplashAdActivity: 开屏广告展示失败 - $errorCode: $errorMsg")
                        goToMainActivity()
                    }
                    
                    override fun onAdClicked() {
                        AppLog.put("SplashAdActivity: 开屏广告被点击")
                    }
                    
                    override fun onAdClosed() {
                        AppLog.put("SplashAdActivity: 开屏广告关闭")
                        goToMainActivity()
                    }
                    
                    override fun onAdSkipped() {
                        AppLog.put("SplashAdActivity: 开屏广告被跳过")
                        goToMainActivity()
                    }
                }
            )
        } catch (e: Exception) {
            AppLog.put("SplashAdActivity: 加载广告异常 - ${e.message}", e)
            goToMainActivity()
        }
    }
    
    /**
     * 开始跳过倒计时
     */
    private fun startSkipCountdown() {
        // 显示跳过按钮
        binding.tvSkip.visibility = View.VISIBLE
        binding.tvSkip.text = "跳过 $SKIP_COUNTDOWN_SECONDS"
        
        // 开始倒计时
        countDownTimer = object : CountDownTimer(SKIP_COUNTDOWN_SECONDS * 1000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val secondsLeft = (millisUntilFinished / 1000) + 1
                binding.tvSkip.text = "跳过 $secondsLeft"
            }
            
            override fun onFinish() {
                binding.tvSkip.text = "跳过"
                // 倒计时结束，自动跳转
                goToMainActivity()
            }
        }.start()
    }
    
    /**
     * 跳转到主页面
     */
    private fun goToMainActivity() {
        if (isFinishing) return
        isFinishing = true
        
        // 清理定时器
        handler.removeCallbacks(timeoutRunnable)
        countDownTimer?.cancel()
        countDownTimer = null
        
        // 跳转到主页面
        MainActivity.start(this)
        finish()
    }

    override fun setupSystemBar() {
        fullScreen()
        setStatusBarColorAuto(android.graphics.Color.TRANSPARENT, true, fullScreen)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // 清理定时器
        handler.removeCallbacks(timeoutRunnable)
        countDownTimer?.cancel()
        countDownTimer = null
    }
    
    override fun onBackPressed() {
        // 禁用返回键
        // 开屏广告期间不允许用户返回
    }
}
