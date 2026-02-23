package io.legado.app.auth

import io.legado.app.network.NetworkResult
import io.legado.app.network.dto.*

/**
 * 认证管理器接口
 * 负责用户身份认证、令牌管理和用户状态管理
 */
interface AuthManager {
    
    /**
     * 手机号密码登录
     */
    suspend fun login(phone: String, password: String): NetworkResult<LoginResponse>
    
    /**
     * 手机号验证码注册
     */
    suspend fun register(phone: String, code: String, password: String): NetworkResult<RegisterResponse>
    
    /**
     * 微信授权登录
     */
    suspend fun loginWithWechat(): NetworkResult<WechatLoginResponse>
    
    /**
     * 刷新JWT令牌
     */
    suspend fun refreshToken(): NetworkResult<TokenResponse>
    
    /**
     * 登出
     */
    suspend fun logout()
    
    /**
     * 检查是否已登录
     */
    suspend fun isLoggedIn(): Boolean
    
    /**
     * 获取当前用户信息
     */
    suspend fun getCurrentUser(): UserInfo?
    
    /**
     * 获取访问令牌
     */
    suspend fun getAccessToken(): String?
    
    /**
     * 获取刷新令牌
     */
    suspend fun getRefreshToken(): String?
    
    /**
     * 清除认证信息
     */
    suspend fun clearAuth()
    
    /**
     * 保存认证信息
     */
    suspend fun saveAuthInfo(accessToken: String, refreshToken: String, expiresIn: Long, user: UserInfo)
    
    /**
     * 检查令牌是否过期
     */
    suspend fun isTokenExpired(): Boolean
}