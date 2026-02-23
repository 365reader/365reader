package io.legado.app.model.auth.api

import io.legado.app.model.auth.LoginResponse
import io.legado.app.model.auth.RegisterResponse
import io.legado.app.model.auth.TokenResponse
import io.legado.app.model.auth.WechatLoginResponse

/**
 * 认证API服务接口
 * 定义与sz-boot-parent后端服务的认证相关接口
 */
interface AuthApiService {
    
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
    suspend fun refreshToken(refreshToken: String): Result<TokenResponse>
    
    /**
     * 获取用户信息
     */
    suspend fun getUserInfo(userId: Long): Result<io.legado.app.data.entities.UserInfo>
    
    /**
     * 发送验证码
     */
    suspend fun sendVerificationCode(phone: String): Result<Unit>
}