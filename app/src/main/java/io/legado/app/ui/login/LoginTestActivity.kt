package io.legado.app.ui.login

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import io.legado.app.R
import io.legado.app.utils.startActivity

/**
 * 登录测试Activity
 * 用于测试微信登录功能
 */
class LoginTestActivity : AppCompatActivity() {

    companion object {
        fun start(context: Context) {
            context.startActivity<LoginTestActivity>()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login_test)
        
        // 直接启动微信登录界面
        WechatLoginActivity.start(this, showGuestMode = true, fromWelcome = false)
        
        // 关闭测试Activity
        finish()
    }
}