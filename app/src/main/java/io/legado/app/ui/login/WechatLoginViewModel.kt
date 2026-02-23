package io.legado.app.ui.login

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import io.legado.app.data.appDb
import io.legado.app.data.entities.UserInfo
import io.legado.app.lib.auth.AuthManager
import io.legado.app.lib.auth.UserStateManager
import io.legado.app.lib.wechat.WechatApiClient
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.launch

/**
 * 微信登录ViewModel
 * 处理微信登录、手机号授权和游客模式的业务逻辑
 */
class WechatLoginViewModel(application: Application) : AndroidViewModel(application) {

    private val authManager = AuthManager.getInstance(application)
    private val userStateManager = UserStateManager.getInstance(application)
    private val wechatApiClient = WechatApiClient.getInstance()

    // 登录状态
    private val _loginState = MutableLiveData<LoginState>(LoginState.Idle)
    val loginState: LiveData<LoginState> = _loginState

    // 手机号授权状态
    private val _phoneAuthState = MutableLiveData<PhoneAuthState>(PhoneAuthState.Idle)
    val phoneAuthState: LiveData<PhoneAuthState> = _phoneAuthState

    /**
     * 登录状态
     */
    sealed class LoginState {
        object Idle : LoginState()
        data class Loading(val message: String) : LoginState()
        data class Success(val message: String) : LoginState()
        data class Error(val message: String) : LoginState()
    }

    /**
     * 手机号授权状态
     */
    sealed class PhoneAuthState {
        object Idle : PhoneAuthState()
        object Loading : PhoneAuthState()
        object Success : PhoneAuthState()
        object Skipped : PhoneAuthState()
        data class Error(val message: String) : PhoneAuthState()
    }

    /**
     * 获取微信AppSecret
     * 实际应用中应该从服务器获取，这里先使用配置
     */
    fun getWechatAppSecret(): String {
        // TODO: 从服务器获取AppSecret，不要硬编码在客户端
        return "your_app_secret_from_server"
    }

    /**
     * 设置登录状态
     */
    fun setLoginState(state: LoginState) {
        _loginState.value = state
    }

    /**
     * 设置手机号授权状态
     */
    fun setPhoneAuthState(state: PhoneAuthState) {
        _phoneAuthState.value = state
    }

    /**
     * 进入游客模式
     */
    suspend fun enterGuestMode(): Boolean {
        return try {
            LogUtils.d("WechatLoginViewModel", "进入游客模式")
            
            // 创建游客用户信息
            val guestUser = UserInfo(
                id = 0L,
                phone = null,
                nickname = "游客用户",
                avatar = null,
                membershipType = 0,
                membershipExpire = null,
                isGuest = true
            )
            
            // 切换到游客模式
            userStateManager.switchToGuest()
            
            // 保存游客状态到本地
            saveGuestSession(guestUser)
            
            LogUtils.d("WechatLoginViewModel", "游客模式设置成功")
            true
        } catch (e: Exception) {
            LogUtils.e("WechatLoginViewModel", "进入游客模式异常: ${e.message}")
            false
        }
    }

    /**
     * 保存游客会话信息
     */
    private suspend fun saveGuestSession(guestUser: UserInfo) {
        viewModelScope.launch {
            try {
                // 清除之前的认证令牌
                authManager.clearAuthToken()
                
                // 保存游客用户信息到本地数据库
                appDb.userInfoDao.insert(guestUser)
                
                LogUtils.d("WechatLoginViewModel", "游客会话保存成功")
            } catch (e: Exception) {
                LogUtils.e("WechatLoginViewModel", "保存游客会话失败: ${e.message}")
            }
        }
    }
}
