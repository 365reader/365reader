package io.legado.app.ui.login

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.legado.app.lib.wechat.WechatAvailability
import io.legado.app.lib.wechat.WechatLoginHelper
import io.legado.app.lib.wechat.WechatLoginResult
import io.legado.app.utils.LogUtils
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.launch

/**
 * 微信登录使用示例
 * 这是一个示例类，展示如何使用微信登录功能
 */
class WechatLoginExample : AppCompatActivity() {

    private lateinit var wechatLoginHelper: WechatLoginHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 初始化微信登录助手
        // 注意：appSecret应该从服务器获取，不应该硬编码在客户端
        val appSecret = "your_app_secret_here" // 实际使用时应该从安全的地方获取
        wechatLoginHelper = WechatLoginHelper.create(this, appSecret)
        
        // 示例：点击按钮触发微信登录
        performWechatLogin()
    }

    private fun performWechatLogin() {
        // 检查微信可用性
        val availability = wechatLoginHelper.isWechatAvailable()
        if (availability != WechatAvailability.AVAILABLE) {
            toastOnUi("微信不可用: ${availability.message}")
            return
        }

        // 在协程中执行登录
        lifecycleScope.launch {
            try {
                toastOnUi("正在启动微信授权...")
                
                val result = wechatLoginHelper.login(this@WechatLoginExample)
                
                when (result) {
                    is WechatLoginResult.Success -> {
                        // 登录成功，处理用户信息
                        handleLoginSuccess(result)
                    }
                    is WechatLoginResult.Error -> {
                        // 登录失败，显示错误信息
                        handleLoginError(result.errorCode, result.errorMsg)
                    }
                }
            } catch (e: Exception) {
                LogUtils.e("WechatLoginExample", "微信登录异常: ${e.message}")
                toastOnUi("登录异常: ${e.message}")
            }
        }
    }

    private fun handleLoginSuccess(result: WechatLoginResult.Success) {
        val userInfo = result.userInfo
        
        LogUtils.d("WechatLoginExample", "微信登录成功:")
        LogUtils.d("WechatLoginExample", "OpenID: ${userInfo.openId}")
        LogUtils.d("WechatLoginExample", "昵称: ${userInfo.nickname}")
        LogUtils.d("WechatLoginExample", "头像: ${userInfo.headImgUrl}")
        LogUtils.d("WechatLoginExample", "UnionID: ${userInfo.unionId}")
        
        toastOnUi("登录成功，欢迎 ${userInfo.nickname}")
        
        // 这里可以将用户信息发送到后端服务器进行登录处理
        // 例如：调用后端API，传递userInfo和accessToken
        sendUserInfoToServer(result)
    }

    private fun handleLoginError(errorCode: Int, errorMsg: String) {
        LogUtils.e("WechatLoginExample", "微信登录失败: $errorCode $errorMsg")
        
        val message = when (errorCode) {
            -2 -> "用户取消了授权"
            -3 -> "用户拒绝了授权"
            -100 -> "微信未安装"
            -101 -> "微信版本过低"
            -102 -> "发起授权请求失败"
            -103 -> "获取访问令牌失败"
            -104 -> "获取用户信息失败"
            else -> "登录失败: $errorMsg"
        }
        
        toastOnUi(message)
    }

    private fun sendUserInfoToServer(result: WechatLoginResult.Success) {
        // 这里应该调用后端API，将微信用户信息发送到服务器
        // 服务器会根据微信用户信息创建或关联用户账号，并返回JWT令牌
        
        lifecycleScope.launch {
            try {
                // 示例代码：
                // val loginRequest = WechatLoginRequest(
                //     openId = result.userInfo.openId,
                //     unionId = result.userInfo.unionId,
                //     nickname = result.userInfo.nickname,
                //     headImgUrl = result.userInfo.headImgUrl,
                //     accessToken = result.accessToken
                // )
                // 
                // val response = apiService.wechatLogin(loginRequest)
                // if (response.isSuccessful) {
                //     val loginResponse = response.body()
                //     // 保存JWT令牌和用户信息
                //     saveUserSession(loginResponse)
                //     // 跳转到主界面
                //     startMainActivity()
                // } else {
                //     toastOnUi("服务器登录失败")
                // }
                
                LogUtils.d("WechatLoginExample", "TODO: 发送用户信息到服务器")
                toastOnUi("TODO: 集成后端登录接口")
                
            } catch (e: Exception) {
                LogUtils.e("WechatLoginExample", "发送用户信息到服务器失败: ${e.message}")
                toastOnUi("服务器通信失败: ${e.message}")
            }
        }
    }
}