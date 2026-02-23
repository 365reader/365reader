package io.legado.app.model.auth

import io.legado.app.data.entities.UserInfo

/**
 * 用户状态枚举
 */
enum class UserStateType {
    GUEST,      // 游客模式
    LOGGED_IN,  // 已登录
    LOGGED_OUT  // 已登出
}

/**
 * 用户状态数据类
 */
data class UserState(
    val type: UserStateType,
    val user: UserInfo? = null,
    val hasValidToken: Boolean = false
) {
    val isGuest: Boolean get() = type == UserStateType.GUEST
    val isLoggedIn: Boolean get() = type == UserStateType.LOGGED_IN && user != null
    val isLoggedOut: Boolean get() = type == UserStateType.LOGGED_OUT
}

/**
 * 登录响应数据类
 */
data class LoginResponse(
    val user: UserInfo,
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long // 过期时间（秒）
)

/**
 * 注册响应数据类
 */
data class RegisterResponse(
    val user: UserInfo,
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long
)

/**
 * 微信登录响应数据类
 */
data class WechatLoginResponse(
    val user: UserInfo,
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val isNewUser: Boolean = false
)

/**
 * 令牌刷新响应数据类
 */
data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long
)

/**
 * 网络请求结果封装
 */
sealed class NetworkResult<T> {
    data class Success<T>(val data: T) : NetworkResult<T>()
    data class Error<T>(val code: Int, val message: String, val exception: Throwable? = null) : NetworkResult<T>()
    data class NetworkError<T>(val exception: Throwable) : NetworkResult<T>()
}