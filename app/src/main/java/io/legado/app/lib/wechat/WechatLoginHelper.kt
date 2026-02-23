package io.legado.app.lib.wechat

import android.content.Context
import androidx.lifecycle.LifecycleOwner
import io.legado.app.utils.LogUtils

/**
 * 微信登录助手类
 * 整合微信授权和用户信息获取功能
 */
class WechatLoginHelper private constructor(
    private val context: Context,
    private val appSecret: String
) {

    private val authManager = WechatAuthManager.getInstance(context)
    private val apiClient = WechatApiClient.getInstance()

    companion object {
        fun create(context: Context, appSecret: String): WechatLoginHelper {
            return WechatLoginHelper(context, appSecret)
        }
    }

    /**
     * 检查微信是否可用
     */
    fun isWechatAvailable(): WechatAvailability {
        return when {
            !authManager.isWechatInstalled() -> WechatAvailability.NOT_INSTALLED
            !authManager.isWechatSupportApi() -> WechatAvailability.VERSION_TOO_LOW
            else -> WechatAvailability.AVAILABLE
        }
    }

    /**
     * 执行完整的微信登录流程
     * @param lifecycleOwner 生命周期所有者，用于自动管理资源
     * @return 微信登录结果
     */
    suspend fun login(lifecycleOwner: LifecycleOwner? = null): WechatLoginResult {
        // 添加生命周期观察者
        lifecycleOwner?.lifecycle?.addObserver(authManager)

        try {
            // 1. 检查微信可用性
            val availability = isWechatAvailable()
            if (availability != WechatAvailability.AVAILABLE) {
                return WechatLoginResult.Error(-100, availability.message)
            }

            // 2. 发起微信授权
            LogUtils.d("WechatLoginHelper", "开始微信授权...")
            val authResult = authManager.requestAuth()
            
            when (authResult) {
                is WechatAuthResult.Success -> {
                    LogUtils.d("WechatLoginHelper", "微信授权成功，开始获取用户信息...")
                    
                    // 3. 通过授权码获取访问令牌
                    val tokenResult = apiClient.getAccessToken(authResult.code, appSecret)
                    
                    return tokenResult.fold(
                        onSuccess = { tokenResponse ->
                            // 4. 通过访问令牌获取用户信息
                            val userInfoResult = apiClient.getUserInfo(
                                tokenResponse.accessToken,
                                tokenResponse.openId
                            )
                            
                            userInfoResult.fold(
                                onSuccess = { userInfo ->
                                    LogUtils.d("WechatLoginHelper", "获取用户信息成功: ${userInfo.nickname}")
                                    WechatLoginResult.Success(
                                        userInfo = userInfo,
                                        accessToken = tokenResponse.accessToken,
                                        refreshToken = tokenResponse.refreshToken,
                                        expiresIn = tokenResponse.expiresIn
                                    )
                                },
                                onFailure = { error ->
                                    LogUtils.e("WechatLoginHelper", "获取用户信息失败: ${error.message}")
                                    WechatLoginResult.Error(-104, "获取用户信息失败: ${error.message}")
                                }
                            )
                        },
                        onFailure = { error ->
                            LogUtils.e("WechatLoginHelper", "获取访问令牌失败: ${error.message}")
                            WechatLoginResult.Error(-103, "获取访问令牌失败: ${error.message}")
                        }
                    )
                }
                is WechatAuthResult.Error -> {
                    LogUtils.e("WechatLoginHelper", "微信授权失败: ${authResult.errorCode} ${authResult.errorMsg}")
                    return WechatLoginResult.Error(authResult.errorCode, authResult.errorMsg)
                }
            }
        } catch (e: Exception) {
            LogUtils.e("WechatLoginHelper", "微信登录异常: ${e.message}")
            return WechatLoginResult.Error(-999, "登录异常: ${e.message}")
        }
    }

    /**
     * 刷新访问令牌
     */
    suspend fun refreshAccessToken(refreshToken: String): Result<WechatAccessTokenResponse> {
        return apiClient.refreshAccessToken(refreshToken)
    }

    /**
     * 检验访问令牌是否有效
     */
    suspend fun checkAccessToken(accessToken: String, openId: String): Result<Boolean> {
        return apiClient.checkAccessToken(accessToken, openId)
    }
}

/**
 * 微信可用性状态
 */
enum class WechatAvailability(val message: String) {
    AVAILABLE("微信可用"),
    NOT_INSTALLED("未安装微信"),
    VERSION_TOO_LOW("微信版本过低")
}

/**
 * 微信登录结果
 */
sealed class WechatLoginResult {
    data class Success(
        val userInfo: WechatUserInfo,
        val accessToken: String,
        val refreshToken: String,
        val expiresIn: Int
    ) : WechatLoginResult()
    
    data class Error(
        val errorCode: Int,
        val errorMsg: String
    ) : WechatLoginResult()
}