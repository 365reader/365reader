package io.legado.app.ui.welcome

import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import android.view.animation.RotateAnimation
import androidx.core.view.postDelayed
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import io.legado.app.base.BaseActivity
import io.legado.app.constant.PreferKey
import io.legado.app.constant.Theme
import io.legado.app.data.appDb
import io.legado.app.databinding.ActivityWelcomeBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.main.MainActivity
import io.legado.app.utils.BitmapUtils
import io.legado.app.utils.fullScreen
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefString
import io.legado.app.utils.setStatusBarColorAuto
import io.legado.app.utils.startActivity
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.utils.visible
import io.legado.app.utils.windowSize

open class WelcomeActivity : BaseActivity<ActivityWelcomeBinding>() {

    override val binding by viewBinding(ActivityWelcomeBinding::inflate)
    
    private var rotateAnimation: RotateAnimation? = null

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        // 启动圆圈旋转动画
        startLoadingAnimation()
        
        // 添加调试功能：长按启动页面可以测试登录界面
        binding.root.setOnLongClickListener {
            io.legado.app.ui.auth.LoginWelcomeTestActivity.start(this)
            true
        }
        
        // 避免从桌面启动程序后，会重新实例化入口类的activity
        if (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT != 0) {
            finish()
        } else {
            // 对已同意隐私协议的老用户，确保SDK已初始化
            if (io.legado.app.help.PrivacyManager.isPrivacyAgreed()) {
                io.legado.app.help.PrivacyManager.initSdksAfterConsent(this)
            }
            binding.root.postDelayed(1500) { checkLoginAndStart() }
        }
    }
    
    private fun startLoadingAnimation() {
        rotateAnimation = RotateAnimation(
            0f, 360f,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        ).apply {
            duration = 1200
            repeatCount = Animation.INFINITE
            interpolator = LinearInterpolator()
        }
        binding.ivLoadingCircle.startAnimation(rotateAnimation)
    }

    override fun setupSystemBar() {
        fullScreen()
        setStatusBarColorAuto(backgroundColor, true, fullScreen)
        upNavigationBarColor()
    }

    override fun upBackgroundImage() {
        if (getPrefBoolean(PreferKey.customWelcome)) {
            kotlin.runCatching {
                when (ThemeConfig.getTheme()) {
                    Theme.Dark -> getPrefString(PreferKey.welcomeImageDark)?.let { path ->
                        val size = windowManager.windowSize
                        BitmapUtils.decodeBitmap(path, size.widthPixels, size.heightPixels).let {
                            binding.tvLegado.visible(AppConfig.welcomeShowTextDark)
                            binding.ivBook.visible(AppConfig.welcomeShowIconDark)
                            binding.tvGzh.visible(AppConfig.welcomeShowTextDark)
                            window.decorView.background = BitmapDrawable(resources, it)
                            return
                        }
                    }

                    else -> getPrefString(PreferKey.welcomeImage)?.let { path ->
                        val size = windowManager.windowSize
                        BitmapUtils.decodeBitmap(path, size.widthPixels, size.heightPixels).let {
                            binding.tvLegado.visible(AppConfig.welcomeShowText)
                            binding.ivBook.visible(AppConfig.welcomeShowIcon)
                            binding.tvGzh.visible(AppConfig.welcomeShowText)
                            window.decorView.background = BitmapDrawable(resources, it)
                            return
                        }
                    }
                }
            }
        }
        super.upBackgroundImage()
    }

    private fun checkLoginAndStart() {
        // 检查是否需要显示登录界面
        val loginFlowManager = io.legado.app.ui.auth.LoginFlowManager
        
        if (loginFlowManager.shouldShowLoginWelcome()) {
            // 首次使用或未登录，显示登录欢迎界面
            io.legado.app.ui.auth.LoginWelcomeActivity.start(this)
            finish()
        } else {
            // 已登录或已完成登录流程，检查是否显示开屏广告
            checkSplashAdAndStart()
        }
    }
    
    private fun checkSplashAdAndStart() {
        lifecycleScope.launch {
            try {
                // 检查是否应该显示开屏广告
                val shouldShowAd = io.legado.app.ad.AdManager.shouldShowAd(
                    io.legado.app.ad.AdType.SPLASH
                )
                
                if (shouldShowAd) {
                    // 显示开屏广告
                    io.legado.app.ad.ui.SplashAdActivity.start(this@WelcomeActivity)
                    finish()
                } else {
                    // VIP 用户或广告未启用，直接进入主界面
                    startMainActivity()
                }
            } catch (e: Exception) {
                // 检查失败，直接进入主界面
                io.legado.app.constant.AppLog.put("WelcomeActivity: 检查开屏广告失败 - ${e.message}", e)
                startMainActivity()
            }
        }
    }

    private fun startMainActivity() {
        startActivity<MainActivity>()
        if (getPrefBoolean(PreferKey.defaultToRead) && appDb.bookDao.lastReadBook != null) {
            startActivity<ReadBookActivity>()
        }
        finish()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        rotateAnimation?.cancel()
        binding.ivLoadingCircle.clearAnimation()
    }

}

class Launcher1 : WelcomeActivity()
class Launcher2 : WelcomeActivity()
class Launcher3 : WelcomeActivity()
class Launcher4 : WelcomeActivity()
class Launcher5 : WelcomeActivity()
class Launcher6 : WelcomeActivity()
