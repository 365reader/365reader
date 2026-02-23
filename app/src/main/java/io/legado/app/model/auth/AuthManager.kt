package io.legado.app.model.auth

import io.legado.app.data.entities.UserInfo

/**
 * 认证管理器接口
 * 定义用户认证相关的核心功能
 */
interface AuthManager {
    
    /**
     * 手机号密码登录
     */
    suspend fun login(phone: String, password: String): Result<LoginResponse>
    
    /**
     * 手机号验证码注册
     */
    suspend fun register(phone: String, code: String, password: String): Result<RegisterResponse>
    
    /**
     * 微信登录
     */
    suspend fun loginWithWechat(): Result<WechatLoginResponse>
    
    /**
     * 刷新令牌
     */
    suspend fun refreshToken(): Result<TokenResponse>
    
    /**
     * 登出
     */
    fun logout()
    
    /**
     * 检查是否已登录
     */
    fun isLoggedIn(): Boolean
    
    /**
     * 获取当前用户
     */
    fun getCurrentUser(): UserInfo?
    
    /**
     * 获取当前有效的访问令牌
     */
    suspend fun getValidAccessToken(): String?
    
    /**
     * 检查令牌是否有效
     */
    suspend fun isTokenValid(): Boolean
    
    /**
     * 切换到游客模式
     */
    suspend fun switchToGuestMode()
    
    /**
     * 检查功能访问权限
     */
    fun canAccessFeature(feature: String): Boolean
}