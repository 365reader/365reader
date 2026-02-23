package io.legado.app.model.auth

import android.content.Context
import io.legado.app.data.appDb
import io.legado.app.data.entities.UserInfo
import io.legado.app.lib.wechat.WechatLoginHelper
import io.legado.app.lib.wechat.WechatLoginResult
import io.legado.app.lib.wechat.WechatUserInfo
import io.legado.app.network.NetworkResult
import io.legado.app.network.repository.UserRepository
import io.legado.app.utils.LogUtils

/**
 * 微信登录数据处理器
 * 专门处理微信登录的复杂业务逻辑
 */
class WechatLoginDataProcessor(private val context: Context) {
    
    private val userRepository = UserRepository()
    private val wechatLoginHelper = WechatLoginHelper.create(context, getWechatAppSecret())
    
    /**
     * 处理完整的微信登录流程
     * @param requestPhoneAuth 是否请求手机号授权
     * @return 微信登录响应结果
     */
    suspend fun processWechatLogin(requestPhoneAuth: Boolean = false): Result<WechatLoginResponse> {
        return try {
            LogUtils.d("WechatLoginDataProcessor", "开始处理微信登录流程")
            
            // 1. 执行微信授权和获取用户信息
            val wechatResult = wechatLoginHelper.login()
            
            when (wechatResult) {
                is WechatLoginResult.Success -> {
                    LogUtils.d("WechatLoginDataProcessor", "微信授权成功: ${wechatResult.userInfo.nickname}")
                    
                    // 2. 检查是否需要手机号授权
                    val phoneCode = if (requestPhoneAuth) {
                        requestWechatPhoneAuth(wechatResult.accessToken, wechatResult.userInfo.openId)
                    } else {
                        null
                    }
                    
                    // 3. 调用后端微信登录接口
                    processBackendLogin(wechatResult.userInfo, phoneCode)
                }
                is WechatLoginResult.Error -> {
                    LogUtils.e("WechatLoginDataProcessor", "微信授权失败: ${wechatResult.errorCode} ${wechatResult.errorMsg}")
                    Result.failure(Exception("微信授权失败: ${wechatResult.errorMsg}"))
                }
            }
        } catch (e: Exception) {
            LogUtils.e("WechatLoginDataProcessor", "微信登录处理异常: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * 处理后端登录逻辑
     */
    private suspend fun processBackendLogin(
        wechatUserInfo: io.legado.app.lib.wechat.WechatUserInfo,
        phoneCode: String?
    ): Result<WechatLoginResponse> {
        return try {
            LogUtils.d("WechatLoginDataProcessor", "调用后端微信登录接口")
            
            val networkResult = userRepository.wechatLogin(
                code = wechatUserInfo.openId, // 使用openId作为授权码
                clientId = "150aaaefe13d4ea0972a3706a889889e",
                phoneCode = phoneCode
            )
            
            when (networkResult) {
                is NetworkResult.Success -> {
                    val response = networkResult.data
                    LogUtils.d("WechatLoginDataProcessor", "后端登录成功，处理用户数据")
                    
                    // 处理用户数据
                    val processedResponse = processUserData(response, wechatUserInfo)
                    
                    // 处理首次登录和老用户登录逻辑
                    handleUserLoginType(processedResponse)
                    
                    // 处理手机号绑定和冲突
                    if (phoneCode != null) {
                        handlePhoneBinding(processedResponse, phoneCode)
                    }
                    
                    Result.success(processedResponse)
                }
                is NetworkResult.Error -> {
                    LogUtils.e("WechatLoginDataProcessor", "后端登录失败: ${networkResult.message}")
                    handleBackendLoginError(networkResult)
                }
                is NetworkResult.NetworkError -> {
                    LogUtils.e("WechatLoginDataProcessor", "网络错误: ${networkResult.exception.message}")
                    Result.failure(networkResult.exception)
                }
                is NetworkResult.Loading -> {
                    LogUtils.d("WechatLoginDataProcessor", "请求处理中...")
                    Result.failure(Exception("请求处理中，请稍候"))
                }
            }
        } catch (e: Exception) {
            LogUtils.e("WechatLoginDataProcessor", "后端登录处理异常: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * 请求微信手机号授权
     */
    private suspend fun requestWechatPhoneAuth(accessToken: String, openId: String): String? {
        return try {
            LogUtils.d("WechatLoginDataProcessor", "请求微信手机号授权")
            
            // TODO: 实现微信手机号授权逻辑
            // 注意：微信手机号授权需要特殊的小程序或App配置
            // 这里先返回null，表示暂不支持手机号授权
            LogUtils.d("WechatLoginDataProcessor", "微信手机号授权功能暂未实现")
            null
        } catch (e: Exception) {
            LogUtils.e("WechatLoginDataProcessor", "微信手机号授权异常: ${e.message}")
            null
        }
    }
    
    /**
     * 处理用户数据
     */
    private fun processUserData(
        response: io.legado.app.network.dto.WechatLoginResponse,
        wechatUserInfo: io.legado.app.lib.wechat.WechatUserInfo
    ): WechatLoginResponse {
        // 转换用户信息
        val userInfo = UserInfo(
            id = response.user.id,
            phone = response.user.phone,
            nickname = response.user.nickname ?: wechatUserInfo.nickname,
            avatar = response.user.avatar ?: wechatUserInfo.headImgUrl,
            membershipType = 0, // 默认为普通用户
            membershipExpire = null, // 后端暂不返回会员信息
            isGuest = false
        )
        
        return WechatLoginResponse(
            user = userInfo,
            accessToken = response.accessToken,
            refreshToken = "", // 后端暂不返回refreshToken，使用空字符串
            expiresIn = response.expiresIn,
            isNewUser = response.isNewUser
        )
    }
    
    /**
     * 处理首次登录和老用户登录逻辑
     */
    private suspend fun handleUserLoginType(response: WechatLoginResponse) {
        try {
            if (response.isNewUser) {
                LogUtils.d("WechatLoginDataProcessor", "首次微信登录，处理新用户逻辑")
                
                // 新用户逻辑
                handleNewUserLogin(response)
            } else {
                LogUtils.d("WechatLoginDataProcessor", "老用户微信登录，更新登录时间")
                
                // 老用户逻辑
                handleExistingUserLogin(response)
            }
        } catch (e: Exception) {
            LogUtils.e("WechatLoginDataProcessor", "处理用户登录类型异常: ${e.message}")
            // 不抛出异常，避免影响主登录流程
        }
    }
    
    /**
     * 处理新用户登录
     */
    private suspend fun handleNewUserLogin(response: WechatLoginResponse) {
        try {
            // 保存新用户信息到本地数据库
            appDb.userInfoDao.insert(response.user)
            
            // 记录首次登录日志
            LogUtils.d("WechatLoginDataProcessor", "新用户注册成功: ${response.user.nickname}")
            
            // TODO: 可以在这里添加新用户引导逻辑
        } catch (e: Exception) {
            LogUtils.e("WechatLoginDataProcessor", "处理新用户登录异常: ${e.message}")
        }
    }
    
    /**
     * 处理老用户登录
     */
    private suspend fun handleExistingUserLogin(response: WechatLoginResponse) {
        try {
            // 更新用户信息到本地数据库
            appDb.userInfoDao.update(response.user)
            
            // 记录登录日志
            LogUtils.d("WechatLoginDataProcessor", "老用户登录成功: ${response.user.nickname}")
        } catch (e: Exception) {
            LogUtils.e("WechatLoginDataProcessor", "处理老用户登录异常: ${e.message}")
        }
    }
    
    /**
     * 处理手机号绑定和冲突
     */
    private suspend fun handlePhoneBinding(response: WechatLoginResponse, phoneCode: String) {
        try {
            LogUtils.d("WechatLoginDataProcessor", "处理手机号绑定")
            
            if (response.user.phone.isNullOrEmpty()) {
                // 用户还没有绑定手机号，尝试绑定
                val bindResult = userRepository.bindWechat(phoneCode, null)
                
                when (bindResult) {
                    is NetworkResult.Success<*> -> {
                        LogUtils.d("WechatLoginDataProcessor", "手机号绑定成功")
                    }
                    is NetworkResult.Error -> {
                        when (bindResult.code) {
                            409 -> {
                                LogUtils.d("WechatLoginDataProcessor", "手机号已被其他账号使用")
                                // TODO: 可以在这里处理账号合并逻辑
                            }
                            else -> {
                                LogUtils.d("WechatLoginDataProcessor", "手机号绑定失败: ${bindResult.message}")
                            }
                        }
                    }
                    is NetworkResult.NetworkError -> {
                        LogUtils.d("WechatLoginDataProcessor", "手机号绑定网络错误: ${bindResult.exception.message}")
                    }
                    is NetworkResult.Loading -> {
                        LogUtils.d("WechatLoginDataProcessor", "手机号绑定处理中...")
                    }
                }
            } else {
                LogUtils.d("WechatLoginDataProcessor", "用户已绑定手机号: ${response.user.phone}")
            }
        } catch (e: Exception) {
            LogUtils.e("WechatLoginDataProcessor", "处理手机号绑定异常: ${e.message}")
            // 不抛出异常，避免影响主登录流程
        }
    }
    
    /**
     * 处理后端登录错误
     */
    private fun handleBackendLoginError(error: NetworkResult.Error): Result<WechatLoginResponse> {
        return when (error.code) {
            400 -> Result.failure(Exception("微信授权信息无效，请重试"))
            401 -> Result.failure(Exception("微信授权已过期，请重新授权"))
            409 -> Result.failure(Exception("手机号已被其他账号使用，请选择账号合并或使用其他手机号"))
            429 -> Result.failure(Exception("请求过于频繁，请稍后重试"))
            500 -> Result.failure(Exception("服务器内部错误，请稍后重试"))
            else -> Result.failure(Exception("微信登录失败: ${error.message}"))
        }
    }
    
    /**
     * 获取微信AppSecret
     */
    private fun getWechatAppSecret(): String {
        // TODO: 从服务器获取AppSecret，不要硬编码在客户端
        return "your_app_secret_from_server"
    }
    
    /**
     * 获取设备信息
     */
    private fun getDeviceInfo(): String {
        return try {
            val deviceInfo = StringBuilder()
            deviceInfo.append("Android ")
            deviceInfo.append(android.os.Build.VERSION.RELEASE)
            deviceInfo.append(" ")
            deviceInfo.append(android.os.Build.MODEL)
            deviceInfo.toString()
        } catch (e: Exception) {
            "Unknown Device"
        }
    }
}