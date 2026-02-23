package io.legado.app.ui.auth

import android.os.Bundle
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import io.legado.app.base.VMBaseActivity
import io.legado.app.databinding.ActivitySourceLoginBinding
import io.legado.app.model.auth.AuthProvider
import io.legado.app.model.auth.UserStateType
import io.legado.app.utils.LogUtils
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.launch

/**
 * 认证示例Activity
 * 展示如何使用认证管理器的基本功能
 * 注意：这是一个示例类，实际的登录界面会在后续任务中实现
 */
class AuthExampleActivity : VMBaseActivity<ActivitySourceLoginBinding, AuthExampleViewModel>() {

    override val binding by viewBinding(ActivitySourceLoginBinding::inflate)
    override val viewModel: AuthExampleViewModel by viewModels()

    private val authProvider by lazy { AuthProvider.getInstance(this) }
    private val authManager by lazy { authProvider.provideAuthManager() }
    private val userStateManager by lazy { authProvider.provideUserStateManager() }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initObservers()
        initViews()
    }

    private fun initObservers() {
        // 观察用户状态变化
        lifecycleScope.launch {
            userStateManager.userState.collect { userState ->
                LogUtils.d("AuthExample", "User state changed: ${userState.type}")
                when (userState.type) {
                    UserStateType.GUEST -> {
                        LogUtils.d("AuthExample", "User is in guest mode")
                        // 更新UI显示游客模式
                    }
                    UserStateType.LOGGED_IN -> {
                        LogUtils.d("AuthExample", "User is logged in: ${userState.user?.nickname}")
                        // 更新UI显示已登录状态
                    }
                    UserStateType.LOGGED_OUT -> {
                        LogUtils.d("AuthExample", "User is logged out")
                        // 更新UI显示未登录状态
                    }
                }
            }
        }
    }

    private fun initViews() {
        // 示例：检查功能访问权限
        val canAccessCloudSync = authManager.canAccessFeature("cloud_sync")
        val canAccessBookReading = authManager.canAccessFeature("book_reading")
        
        LogUtils.d("AuthExample", "Can access cloud sync: $canAccessCloudSync")
        LogUtils.d("AuthExample", "Can access book reading: $canAccessBookReading")
    }

    /**
     * 示例：切换到游客模式
     */
    private fun switchToGuestMode() {
        lifecycleScope.launch {
            try {
                authManager.switchToGuestMode()
                LogUtils.d("AuthExample", "Switched to guest mode successfully")
            } catch (e: Exception) {
                LogUtils.e("AuthExample", "Failed to switch to guest mode: ${e.message}")
            }
        }
    }

    /**
     * 示例：登出用户
     */
    private fun logout() {
        authManager.logout()
        LogUtils.d("AuthExample", "User logged out")
    }
}