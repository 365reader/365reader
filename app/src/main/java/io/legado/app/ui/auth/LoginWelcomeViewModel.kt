package io.legado.app.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import io.legado.app.integration.AuthIntegrationManager
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.launch

/**
 * 登录欢迎界面的ViewModel
 */
class LoginWelcomeViewModel(application: Application) : AndroidViewModel(application) {

    private val _loginState = MutableLiveData<LoginState>()
    val loginState = _loginState
    
    private val authManager = AuthIntegrationManager.getInstance(application)

    sealed class LoginState {
        object Idle : LoginState()
        data class Loading(val message: String) : LoginState()
        data class Success(val message: String) : LoginState()
        data class Error(val message: String) : LoginState()
    }

    fun setLoginState(state: LoginState) {
        _loginState.value = state
    }
    
    /**
     * 微信登录
     */
    fun loginWithWechat() {
        viewModelScope.launch {
            try {
                _loginState.value = LoginState.Loading("正在启动微信登录...")
                
                val result = authManager.loginWithWechat()
                
                if (result.isSuccess) {
                    LogUtils.d("LoginWelcomeViewModel", "微信登录成功")
                    _loginState.value = LoginState.Success("登录成功")
                } else {
                    val error = result.exceptionOrNull()?.message ?: "登录失败"
                    LogUtils.e("LoginWelcomeViewModel", "微信登录失败: $error")
                    _loginState.value = LoginState.Error(error)
                }
            } catch (e: Exception) {
                LogUtils.e("LoginWelcomeViewModel", "微信登录异常: ${e.message}")
                _loginState.value = LoginState.Error(e.message ?: "登录异常")
            }
        }
    }
}