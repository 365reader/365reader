package io.legado.app.ui.login

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityWechatLoginBinding
import io.legado.app.integration.AuthIntegrationManager
import io.legado.app.lib.qq.QQAuthManager
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.wechat.WechatAuthManager
import io.legado.app.ui.main.MainActivity
import io.legado.app.utils.LogUtils
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.launch

/**
 * 微信登录Activity
 * 提供微信授权登录功能
 */
class WechatLoginActivity : BaseActivity<ActivityWechatLoginBinding>() {

    override val binding by viewBinding(ActivityWechatLoginBinding::inflate)
    private val viewModel by viewModels<WechatLoginViewModel>()
    private lateinit var authIntegrationManager: AuthIntegrationManager
    private lateinit var wechatAuthManager: WechatAuthManager
    private lateinit var qqAuthManager: QQAuthManager

    companion object {
        const val EXTRA_SHOW_GUEST_MODE = "show_guest_mode"
        const val EXTRA_FROM_WELCOME = "from_welcome"

        fun start(context: Context, showGuestMode: Boolean = true, fromWelcome: Boolean = false) {
            context.startActivity<WechatLoginActivity> {
                putExtra(EXTRA_SHOW_GUEST_MODE, showGuestMode)
                putExtra(EXTRA_FROM_WELCOME, fromWelcome)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initManagers()
        initView()
        observeViewModel()
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        // BaseActivity要求实现的方法
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // singleTask模式下复用实例时，重新读取参数刷新游客按钮状态
        updateGuestModeVisibility()
        // 重置loading和按钮状态
        hideLoading()
        viewModel.setLoginState(WechatLoginViewModel.LoginState.Idle)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        // QQ SDK回调处理
        qqAuthManager.onActivityResult(requestCode, resultCode, data)
    }

    private fun initManagers() {
        authIntegrationManager = AuthIntegrationManager.getInstance(this)
        wechatAuthManager = WechatAuthManager.getInstance(this)
        qqAuthManager = QQAuthManager.getInstance(this)
    }

    /**
     * 根据intent参数更新游客模式按钮的显示状态
     */
    private fun updateGuestModeVisibility() {
        val showGuestMode = intent.getBooleanExtra(EXTRA_SHOW_GUEST_MODE, true)
        if (showGuestMode) {
            binding.btnGuestMode.visibility = android.view.View.VISIBLE
            binding.btnGuestMode.isEnabled = true
        } else {
            binding.btnGuestMode.visibility = android.view.View.GONE
        }
    }

    private fun initView() {
        binding.apply {
            // 设置标题栏返回按钮
            titleBar.setOnClickListener {
                finish()
            }
            
            // 显示/隐藏游客模式按钮
            updateGuestModeVisibility()

            // 设置点击事件
            btnWechatLogin.setOnClickListener {
                performWechatLogin()
            }

            btnQqLogin.setOnClickListener {
                performQQLogin()
            }

            btnGuestMode.setOnClickListener {
                enterGuestMode()
            }

            tvUserAgreement.setOnClickListener {
                showUserAgreement()
            }

            tvPrivacyPolicy.setOnClickListener {
                showPrivacyPolicy()
            }

            tvOpensource.setOnClickListener {
                showOpensource()
            }
        }
    }

    private fun observeViewModel() {
        // 观察登录状态
        viewModel.loginState.observe(this) { state ->
            when (state) {
                is WechatLoginViewModel.LoginState.Loading -> {
                    showLoading(state.message)
                }
                is WechatLoginViewModel.LoginState.Success -> {
                    hideLoading()
                    handleLoginSuccess(state.message)
                }
                is WechatLoginViewModel.LoginState.Error -> {
                    hideLoading()
                    handleLoginError(state.message)
                }
                is WechatLoginViewModel.LoginState.Idle -> {
                    hideLoading()
                }
            }
        }
    }

    private fun performWechatLogin() {
        // 检查微信可用性
        if (!wechatAuthManager.isWechatInstalled()) {
            toastOnUi("请先安装微信")
            return
        }
        
        if (!wechatAuthManager.isWechatSupportApi()) {
            toastOnUi("微信版本过低，请升级微信")
            return
        }

        lifecycleScope.launch {
            try {
                viewModel.setLoginState(WechatLoginViewModel.LoginState.Loading("正在启动微信授权..."))
                
                // 使用AuthIntegrationManager进行微信登录
                val result = authIntegrationManager.loginWithWechat()
                
                if (result.isSuccess) {
                    viewModel.setLoginState(WechatLoginViewModel.LoginState.Success("登录成功"))
                } else {
                    val error = result.exceptionOrNull()
                    val errorMessage = error?.message ?: "登录失败"
                    viewModel.setLoginState(WechatLoginViewModel.LoginState.Error(errorMessage))
                }
            } catch (e: Exception) {
                LogUtils.e("WechatLoginActivity", "微信登录异常: ${e.message}")
                viewModel.setLoginState(WechatLoginViewModel.LoginState.Error("登录异常: ${e.message}"))
            }
        }
    }

    private fun performQQLogin() {
        if (!qqAuthManager.isQQInstalled()) {
            toastOnUi("请先安装QQ")
            return
        }

        lifecycleScope.launch {
            try {
                viewModel.setLoginState(WechatLoginViewModel.LoginState.Loading("正在启动QQ授权..."))

                val result = authIntegrationManager.loginWithQQ(this@WechatLoginActivity)

                if (result.isSuccess) {
                    viewModel.setLoginState(WechatLoginViewModel.LoginState.Success("登录成功"))
                } else {
                    val error = result.exceptionOrNull()
                    val errorMessage = error?.message ?: "登录失败"
                    viewModel.setLoginState(WechatLoginViewModel.LoginState.Error(errorMessage))
                }
            } catch (e: Exception) {
                LogUtils.e("WechatLoginActivity", "QQ登录异常: ${e.message}")
                viewModel.setLoginState(WechatLoginViewModel.LoginState.Error("登录异常: ${e.message}"))
            }
        }
    }

    private fun enterGuestMode() {
        lifecycleScope.launch {
            val success = viewModel.enterGuestMode()
            if (success) {
                toastOnUi("已进入游客模式")
                MainActivity.start(this@WechatLoginActivity)
                finish()
            } else {
                toastOnUi("进入游客模式失败")
            }
        }
    }

    private fun handleLoginSuccess(message: String) {
        toastOnUi(message)
        
        // 跳转到主界面
        MainActivity.start(this)
        
        // 登录/游客模式成功后关闭当前页面，避免用户返回到登录页
        finish()
    }

    private fun handleLoginError(message: String) {
        toastOnUi(message)
    }

    private fun showUserAgreement() {
        // 跳转到用户协议页面
        io.legado.app.ui.auth.UserAgreementActivity.start(this, io.legado.app.ui.auth.UserAgreementActivity.TYPE_USER_AGREEMENT)
    }

    private fun showPrivacyPolicy() {
        // 跳转到隐私政策页面
        io.legado.app.ui.auth.UserAgreementActivity.start(this, io.legado.app.ui.auth.UserAgreementActivity.TYPE_PRIVACY_POLICY)
    }

    private fun showOpensource() {
        // 跳转到开源协议页面（与登录欢迎页一致）
        io.legado.app.ui.auth.UserAgreementActivity.start(this, io.legado.app.ui.auth.UserAgreementActivity.TYPE_OPENSOURCE)
    }

    private fun showLoading(message: String) {
        binding.apply {
            progressBar.visibility = android.view.View.VISIBLE
            tvLoadingMessage.visibility = android.view.View.VISIBLE
            tvLoadingMessage.text = message
            btnWechatLogin.isEnabled = false
            btnQqLogin.isEnabled = false
            btnGuestMode.isEnabled = false
        }
    }

    private fun hideLoading() {
        binding.apply {
            progressBar.visibility = android.view.View.GONE
            tvLoadingMessage.visibility = android.view.View.GONE
            btnWechatLogin.isEnabled = true
            btnQqLogin.isEnabled = true
            // 只有在需要显示游客模式时才启用按钮
            val showGuestMode = intent.getBooleanExtra(EXTRA_SHOW_GUEST_MODE, true)
            if (showGuestMode) {
                btnGuestMode.isEnabled = true
            }
        }
    }
}
