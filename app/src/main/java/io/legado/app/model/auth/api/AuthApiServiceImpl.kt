package io.legado.app.model.auth.api

import android.content.Context
import io.legado.app.data.entities.UserInfo
import io.legado.app.model.auth.LoginResponse
import io.legado.app.model.auth.RegisterResponse
import io.legado.app.model.auth.TokenResponse
import io.legado.app.model.auth.WechatLoginResponse
import io.legado.app.model.auth.WechatLoginDataProcessor
import io.legado.app.network.NetworkResult
import io.legado.app.network.repository.UserRepository
import io.legado.app.utils.LogUtils

/**
 * 认证API服务实现类
 * 实现与sz-boot-parent后端服务的认证相关接口
 */
class AuthApiServiceImpl(private val context: Context) : AuthApiService {
    
    private val userRepository = UserRepository()
    private val wechatLoginDataProcessor = WechatLoginDataProcessor(context)
    
    override suspend fun login(phone: String, password: String): Result<LoginResponse> {
        // TODO: 实现实际的网络请求逻辑
        LogUtils.d("AuthApiService", "Login request: phone=$phone")
        return Result.failure(Exception("Not implemented yet"))
    }
    
    override suspend fun register(phone: String, code: String, password: String): Result<RegisterResponse> {
        // TODO: 实现实际的网络请求逻辑
        LogUtils.d("AuthApiService", "Register request: phone=$phone")
        return Result.failure(Exception("Not implemented yet"))
    }
    
    override suspend fun loginWithWechat(): Result<WechatLoginResponse> {
        return try {
            LogUtils.d("AuthApiService", "开始微信登录流程")
            
            // 使用微信登录数据处理器处理完整流程
            wechatLoginDataProcessor.processWechatLogin(requestPhoneAuth = false)
        } catch (e: Exception) {
            LogUtils.e("AuthApiService", "微信登录异常: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * 微信登录（带手机号授权）
     */
    suspend fun loginWithWechatAndPhone(phoneCode: String? = null): Result<WechatLoginResponse> {
        return try {
            LogUtils.d("AuthApiService", "开始微信登录流程（含手机号授权）")
            
            // 使用微信登录数据处理器处理完整流程，包含手机号授权
            wechatLoginDataProcessor.processWechatLogin(requestPhoneAuth = phoneCode != null)
        } catch (e: Exception) {
            LogUtils.e("AuthApiService", "微信登录异常: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun refreshToken(refreshToken: String): Result<TokenResponse> {
        return try {
            LogUtils.d("AuthApiService", "刷新令牌")
            
            val networkResult = userRepository.refreshToken(refreshToken)
            
            when (networkResult) {
                is NetworkResult.Success -> {
                    val response = networkResult.data
                    val tokenResponse = TokenResponse(
                        accessToken = response.accessToken,
                        refreshToken = response.refreshToken,
                        expiresIn = response.expiresIn
                    )
                    Result.success(tokenResponse)
                }
                is NetworkResult.Error -> {
                    LogUtils.e("AuthApiService", "刷新令牌失败: ${networkResult.message}")
                    Result.failure(Exception("刷新令牌失败: ${networkResult.message}"))
                }
                is NetworkResult.NetworkError -> {
                    LogUtils.e("AuthApiService", "网络错误: ${networkResult.exception.message}")
                    Result.failure(networkResult.exception)
                }
                is NetworkResult.Loading -> {
                    LogUtils.d("AuthApiService", "刷新令牌处理中...")
                    Result.failure(Exception("请求处理中，请稍候"))
                }
            }
        } catch (e: Exception) {
            LogUtils.e("AuthApiService", "刷新令牌异常: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun getUserInfo(userId: Long): Result<UserInfo> {
        return try {
            LogUtils.d("AuthApiService", "获取用户信息: userId=$userId")
            
            val networkResult = userRepository.getUserInfo()
            
            when (networkResult) {
                is NetworkResult.Success -> {
                    val userInfo = convertNetworkUserInfoToLocal(networkResult.data)
                    Result.success(userInfo)
                }
                is NetworkResult.Error -> {
                    LogUtils.e("AuthApiService", "获取用户信息失败: ${networkResult.message}")
                    Result.failure(Exception("获取用户信息失败: ${networkResult.message}"))
                }
                is NetworkResult.NetworkError -> {
                    LogUtils.e("AuthApiService", "网络错误: ${networkResult.exception.message}")
                    Result.failure(networkResult.exception)
                }
                is NetworkResult.Loading -> {
                    LogUtils.d("AuthApiService", "获取用户信息处理中...")
                    Result.failure(Exception("请求处理中，请稍候"))
                }
            }
        } catch (e: Exception) {
            LogUtils.e("AuthApiService", "获取用户信息异常: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun sendVerificationCode(phone: String): Result<Unit> {
        return try {
            LogUtils.d("AuthApiService", "发送验证码: phone=$phone")
            
            val networkResult = userRepository.sendVerificationCode(phone, "login")
            
            when (networkResult) {
                is NetworkResult.Success -> {
                    Result.success(Unit)
                }
                is NetworkResult.Error -> {
                    LogUtils.e("AuthApiService", "发送验证码失败: ${networkResult.message}")
                    Result.failure(Exception("发送验证码失败: ${networkResult.message}"))
                }
                is NetworkResult.NetworkError -> {
                    LogUtils.e("AuthApiService", "网络错误: ${networkResult.exception.message}")
                    Result.failure(networkResult.exception)
                }
                is NetworkResult.Loading -> {
                    LogUtils.d("AuthApiService", "发送验证码处理中...")
                    Result.failure(Exception("请求处理中，请稍候"))
                }
            }
        } catch (e: Exception) {
            LogUtils.e("AuthApiService", "发送验证码异常: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * 转换网络用户信息到本地用户信息
     */
    private fun convertNetworkUserInfoToLocal(networkUser: io.legado.app.network.dto.UserInfo): UserInfo {
        return UserInfo(
            id = networkUser.id,
            phone = networkUser.phone,
            nickname = networkUser.nickname ?: "用户",
            avatar = networkUser.avatar,
            membershipType = networkUser.membershipType ?: 0,
            membershipExpire = networkUser.membershipExpire,
            isGuest = false
        )
    }
}