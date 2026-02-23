package io.legado.app.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.legado.app.model.auth.AuthProvider
import io.legado.app.model.auth.UserState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 认证示例ViewModel
 */
class AuthExampleViewModel(application: Application) : AndroidViewModel(application) {
    
    private val authProvider = AuthProvider.getInstance(application)
    private val authManager = authProvider.provideAuthManager()
    private val userStateManager = authProvider.provideUserStateManager()
    
    val userState: StateFlow<UserState> = userStateManager.userState
    val isLoggedIn: StateFlow<Boolean> = userStateManager.isLoggedIn
    val isGuest: StateFlow<Boolean> = userStateManager.isGuest
    
    /**
     * 切换到游客模式
     */
    fun switchToGuestMode() {
        viewModelScope.launch {
            try {
                authManager.switchToGuestMode()
            } catch (e: Exception) {
                // 处理错误
            }
        }
    }
    
    /**
     * 登出
     */
    fun logout() {
        authManager.logout()
    }
    
    /**
     * 检查功能访问权限
     */
    fun canAccessFeature(feature: String): Boolean {
        return authManager.canAccessFeature(feature)
    }
}