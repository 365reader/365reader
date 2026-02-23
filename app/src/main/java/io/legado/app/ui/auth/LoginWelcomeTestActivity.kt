package io.legado.app.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityLoginWelcomeTestBinding
import io.legado.app.utils.startActivity
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 登录欢迎界面测试Activity
 * 用于测试和演示登录欢迎界面的功能
 */
class LoginWelcomeTestActivity : BaseActivity<ActivityLoginWelcomeTestBinding>() {

    override val binding by viewBinding(ActivityLoginWelcomeTestBinding::inflate)

    companion object {
        fun start(context: Context) {
            context.startActivity<LoginWelcomeTestActivity>()
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        setupClickListeners()
    }

    private fun setupClickListeners() {
        binding.apply {
            btnTestLoginWelcome.setOnClickListener {
                LoginWelcomeActivity.start(this@LoginWelcomeTestActivity)
            }

            btnTestUserAgreement.setOnClickListener {
                UserAgreementActivity.start(this@LoginWelcomeTestActivity, UserAgreementActivity.TYPE_USER_AGREEMENT)
            }

            btnTestPrivacyPolicy.setOnClickListener {
                UserAgreementActivity.start(this@LoginWelcomeTestActivity, UserAgreementActivity.TYPE_PRIVACY_POLICY)
            }
        }
    }
}