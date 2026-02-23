package io.legado.app.network.repository

import io.legado.app.network.NetworkClient
import io.legado.app.network.NetworkResult
import io.legado.app.network.dto.*
import io.legado.app.network.safeApiCall

/**
 * 用户相关网络请求仓库
 */
class UserRepository {
    
    private val userApi = NetworkClient.getInstance().getUserApi()
    
    /**
     * 手机号密码登录
     */
    suspend fun login(phone: String, password: String, deviceInfo: String? = null): NetworkResult<LoginResponse> {
        val request = LoginRequest(phone, password, deviceInfo)
        return safeApiCall { userApi.login(request) }
    }
    
    /**
     * 手机号验证码注册
     */
    suspend fun register(
        phone: String,
        verificationCode: String,
        password: String,
        nickname: String? = null,
        agreementVersion: String,
        deviceInfo: String? = null
    ): NetworkResult<RegisterResponse> {
        val request = RegisterRequest(phone, verificationCode, password, nickname, agreementVersion, deviceInfo)
        return safeApiCall { userApi.register(request) }
    }
    
    /**
     * 微信授权登录（App端）
     */
    suspend fun wechatLogin(
        code: String,
        clientId: String = "150aaaefe13d4ea0972a3706a889889e",
        phoneCode: String? = null
    ): NetworkResult<WechatLoginResponse> {
        val request = WechatLoginRequest(
            code = code,
            clientId = clientId,
            loginType = "app",
            phoneCode = phoneCode
        )
        return safeApiCall { userApi.wechatLogin(request) }
    }
    
    /**
     * 刷新JWT令牌
     */
    suspend fun refreshToken(refreshToken: String): NetworkResult<TokenResponse> {
        val request = RefreshTokenRequest(refreshToken)
        return safeApiCall { userApi.refreshToken(request) }
    }
    
    /**
     * 获取用户信息
     */
    suspend fun getUserInfo(): NetworkResult<UserInfo> {
        return safeApiCall { userApi.getUserInfo() }
    }
    
    /**
     * 更新用户信息
     */
    suspend fun updateUserInfo(nickname: String?, avatar: String?): NetworkResult<Void> {
        val request = UpdateUserRequest(nickname, avatar)
        return safeApiCall { userApi.updateUserInfo(request) }
    }
    
    /**
     * 绑定微信
     */
    suspend fun bindWechat(code: String, phoneCode: String? = null): NetworkResult<Void> {
        val request = BindWechatRequest(code, phoneCode)
        return safeApiCall { userApi.bindWechat(request) }
    }
    
    /**
     * 登出
     */
    suspend fun logout(): NetworkResult<Void> {
        return safeApiCall { userApi.logout() }
    }
    
    /**
     * 发送验证码
     */
    suspend fun sendVerificationCode(phone: String, type: String): NetworkResult<Void> {
        val request = SendCodeRequest(phone, type)
        return safeApiCall { userApi.sendVerificationCode(request) }
    }
    
    /**
     * 获取会员信息
     */
    suspend fun getMembershipInfo(): NetworkResult<MembershipInfo> {
        return safeApiCall { userApi.getMembershipInfo() }
    }
}