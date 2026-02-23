package io.legado.app.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.animation.AnimationUtils
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import android.widget.Toast
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityLoginWelcomeBinding
import io.legado.app.integration.AuthIntegrationManager
import io.legado.app.lib.qq.QQAuthManager
import io.legado.app.model.auth.GuestModeManager
import io.legado.app.ui.main.MainActivity
import io.legado.app.utils.LogUtils
import io.legado.app.utils.fullScreen
import io.legado.app.utils.setStatusBarColorAuto
import io.legado.app.utils.startActivity
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 登录欢迎界面
 * 提供微信登录和游客模式入口，展示用户协议
 */
class LoginWelcomeActivity : BaseActivity<ActivityLoginWelcomeBinding>() {

    override val binding by viewBinding(ActivityLoginWelcomeBinding::inflate)
    private val viewModel by viewModels<LoginWelcomeViewModel>()

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, LoginWelcomeActivity::class.java)
            context.startActivity(intent)
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        setupUI()
        setupClickListeners()
        startEntranceAnimation()
        observeViewModel()
    }

    override fun setupSystemBar() {
        fullScreen()
        setStatusBarColorAuto(window.statusBarColor, true, true)
    }

    private fun setupUI() {
        // 初始化UI状态
        binding.apply {
            // 设置初始透明度为0，准备动画
            logoContainer.alpha = 0f
            welcomeText.alpha = 0f
            buttonContainer.alpha = 0f
            agreementContainer.alpha = 0f
            // 未勾选隐私协议时按钮半透明
            btnWechatLogin.alpha = 0.5f
            btnQqLogin.alpha = 0.5f
            btnGuestMode.alpha = 0.5f
        }
    }

    private fun setupClickListeners() {
        binding.apply {
            // 隐私协议复选框状态变化
            cbAgreePrivacy.setOnCheckedChangeListener { _, isChecked ->
                updateButtonState(isChecked)
            }

            // 微信登录按钮
            btnWechatLogin.setOnClickListener {
                if (!cbAgreePrivacy.isChecked) {
                    showPrivacyHint()
                    return@setOnClickListener
                }
                performWechatLogin()
            }

            // QQ登录按钮
            btnQqLogin.setOnClickListener {
                if (!cbAgreePrivacy.isChecked) {
                    showPrivacyHint()
                    return@setOnClickListener
                }
                performQQLogin()
            }

            // 游客模式按钮
            btnGuestMode.setOnClickListener {
                if (!cbAgreePrivacy.isChecked) {
                    showPrivacyHint()
                    return@setOnClickListener
                }
                performGuestLogin()
            }

            // 用户协议链接
            tvUserAgreement.setOnClickListener {
                showUserAgreement()
            }

            // 隐私政策链接
            tvPrivacyPolicy.setOnClickListener {
                showPrivacyPolicy()
            }

            // 开源协议链接
            tvOpensource.setOnClickListener {
                showOpensourceDialog()
            }
        }
    }

    /**
     * 根据复选框状态更新按钮可用性
     */
    private fun updateButtonState(agreed: Boolean) {
        binding.btnWechatLogin.alpha = if (agreed) 1.0f else 0.5f
        binding.btnQqLogin.alpha = if (agreed) 1.0f else 0.5f
        binding.btnGuestMode.alpha = if (agreed) 1.0f else 0.5f
    }

    /**
     * 提示用户需要先同意隐私协议
     */
    private fun showPrivacyHint() {
        Toast.makeText(this, "请先阅读并同意《用户协议》和《隐私政策》", Toast.LENGTH_SHORT).show()
        // 让复选框闪烁提示
        binding.cbAgreePrivacy.animate()
            .scaleX(1.3f).scaleY(1.3f).setDuration(150)
            .withEndAction {
                binding.cbAgreePrivacy.animate()
                    .scaleX(1.0f).scaleY(1.0f).setDuration(150)
                    .start()
            }.start()
    }

    private fun startEntranceAnimation() {
        lifecycleScope.launch {
            // Logo动画
            binding.logoContainer.animate()
                .alpha(1f)
                .setDuration(800)
                .start()

            delay(200)

            // 欢迎文字动画
            binding.welcomeText.animate()
                .alpha(1f)
                .setDuration(600)
                .start()

            delay(300)

            // 按钮容器动画
            binding.buttonContainer.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(600)
                .start()

            delay(200)

            // 协议容器动画
            binding.agreementContainer.animate()
                .alpha(1f)
                .setDuration(500)
                .start()
        }
    }

    private fun performWechatLogin() {
        LogUtils.d("LoginWelcome", "用户点击微信登录")
        
        // 添加点击动画
        val scaleAnimation = AnimationUtils.loadAnimation(this, R.anim.button_click_scale)
        binding.btnWechatLogin.startAnimation(scaleAnimation)
        
        // 显示加载状态
        binding.progressBar.visibility = android.view.View.VISIBLE
        binding.btnWechatLogin.isEnabled = false
        binding.btnQqLogin.isEnabled = false
        binding.btnGuestMode.isEnabled = false
        
        // 用户点击登录即视为同意隐私协议，初始化SDK
        io.legado.app.help.PrivacyManager.onPrivacyAgreed(this)
        
        // 直接调用微信登录
        lifecycleScope.launch {
            try {
                viewModel.loginWithWechat()
            } catch (e: Exception) {
                LogUtils.e("LoginWelcome", "微信登录失败: ${e.message}")
                binding.progressBar.visibility = android.view.View.GONE
                binding.btnWechatLogin.isEnabled = true
                binding.btnQqLogin.isEnabled = true
                binding.btnGuestMode.isEnabled = true
            }
        }
    }

    private fun performQQLogin() {
        LogUtils.d("LoginWelcome", "用户点击QQ登录")

        val qqAuthManager = QQAuthManager.getInstance(this)
        if (!qqAuthManager.isQQInstalled()) {
            Toast.makeText(this, "请先安装QQ", Toast.LENGTH_SHORT).show()
            return
        }

        val scaleAnimation = AnimationUtils.loadAnimation(this, R.anim.button_click_scale)
        binding.btnQqLogin.startAnimation(scaleAnimation)

        binding.progressBar.visibility = android.view.View.VISIBLE
        binding.btnWechatLogin.isEnabled = false
        binding.btnQqLogin.isEnabled = false
        binding.btnGuestMode.isEnabled = false

        io.legado.app.help.PrivacyManager.onPrivacyAgreed(this)

        lifecycleScope.launch {
            try {
                val authIntegrationManager = AuthIntegrationManager.getInstance(this@LoginWelcomeActivity)
                val result = authIntegrationManager.loginWithQQ(this@LoginWelcomeActivity)

                if (result.isSuccess) {
                    LoginFlowManager.markLoginFlowCompleted()
                    io.legado.app.ad.ui.SplashAdActivity.start(this@LoginWelcomeActivity)
                } else {
                    val errorMsg = result.exceptionOrNull()?.message ?: "QQ登录失败"
                    Toast.makeText(this@LoginWelcomeActivity, errorMsg, Toast.LENGTH_SHORT).show()
                    binding.progressBar.visibility = android.view.View.GONE
                    binding.btnWechatLogin.isEnabled = true
                    binding.btnQqLogin.isEnabled = true
                    binding.btnGuestMode.isEnabled = true
                }
            } catch (e: Exception) {
                LogUtils.e("LoginWelcome", "QQ登录失败: ${e.message}")
                binding.progressBar.visibility = android.view.View.GONE
                binding.btnWechatLogin.isEnabled = true
                binding.btnQqLogin.isEnabled = true
                binding.btnGuestMode.isEnabled = true
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        QQAuthManager.getInstance(this).onActivityResult(requestCode, resultCode, data)
    }

    private fun performGuestLogin() {
        LogUtils.d("LoginWelcome", "用户选择游客模式")
        
        // 添加点击动画
        val scaleAnimation = AnimationUtils.loadAnimation(this, R.anim.button_click_scale)
        binding.btnGuestMode.startAnimation(scaleAnimation)
        
        // 用户点击游客模式即视为同意隐私协议，初始化SDK
        io.legado.app.help.PrivacyManager.onPrivacyAgreed(this)
        
        // 启用游客模式
        lifecycleScope.launch {
            try {
                val guestModeManager = GuestModeManager.getInstance(this@LoginWelcomeActivity)
                guestModeManager.switchToGuestMode()
                
                // 标记登录流程完成
                LoginFlowManager.markLoginFlowCompleted()
                
                // 跳转到开屏广告页面
                io.legado.app.ad.ui.SplashAdActivity.start(this@LoginWelcomeActivity)
            } catch (e: Exception) {
                LogUtils.e("LoginWelcome", "切换到游客模式失败: ${e.message}")
            }
        }
    }

    private fun showUserAgreement() {
        UserAgreementActivity.start(this, UserAgreementActivity.TYPE_USER_AGREEMENT)
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
    }

    private fun showPrivacyPolicy() {
        UserAgreementActivity.start(this, UserAgreementActivity.TYPE_PRIVACY_POLICY)
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
    }

    private fun showOpensourceDialog() {
        UserAgreementActivity.start(this, UserAgreementActivity.TYPE_OPENSOURCE)
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
    }

    private fun observeViewModel() {
        // 观察登录状态变化
        viewModel.loginState.observe(this) { state ->
            when (state) {
                is LoginWelcomeViewModel.LoginState.Loading -> {
                    // 显示加载状态
                    binding.progressBar.visibility = android.view.View.VISIBLE
                }
                is LoginWelcomeViewModel.LoginState.Success -> {
                    // 登录成功，标记流程完成并跳转主界面
                    LoginFlowManager.markLoginFlowCompleted()
                    // 跳转到开屏广告页面（会自动处理是否显示广告和后续跳转）
                    io.legado.app.ad.ui.SplashAdActivity.start(this)
                }
                is LoginWelcomeViewModel.LoginState.Error -> {
                    // 显示错误信息
                    binding.progressBar.visibility = android.view.View.GONE
                    // TODO: 显示错误提示
                }
                else -> {
                    binding.progressBar.visibility = android.view.View.GONE
                }
            }
        }
    }
}