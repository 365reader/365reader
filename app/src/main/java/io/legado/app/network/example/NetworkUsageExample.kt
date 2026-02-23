package io.legado.app.network.example

import android.content.Context
import io.legado.app.network.NetworkInitializer
import io.legado.app.network.NetworkResult
import io.legado.app.network.repository.UserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 网络层使用示例
 * 展示如何在实际项目中使用网络请求层
 */
class NetworkUsageExample {
    
    private lateinit var userRepository: UserRepository
    
    /**
     * 初始化网络层示例
     */
    fun initializeNetwork(context: Context) {
        // 1. 初始化网络层
        NetworkInitializer.initialize(context)
        
        // 2. 创建仓库实例
        userRepository = UserRepository()
    }
    
    /**
     * 用户登录示例
     */
    fun loginExample(phone: String, password: String) {
        CoroutineScope(Dispatchers.Main).launch {
            when (val result = userRepository.login(phone, password)) {
                is NetworkResult.Success -> {
                    val loginResponse = result.data
                    // 处理登录成功
                    println("登录成功: ${loginResponse.user.nickname}")
                    println("访问令牌: ${loginResponse.accessToken}")
                    println("会员天数: ${loginResponse.user}")
                }
                is NetworkResult.Error -> {
                    // 处理业务错误
                    println("登录失败: ${result.code} - ${result.message}")
                    when (result.code) {
                        400 -> println("请求参数错误")
                        401 -> println("用户名或密码错误")
                        429 -> println("请求过于频繁，请稍后重试")
                        else -> println("登录失败，请稍后重试")
                    }
                }
                is NetworkResult.NetworkError -> {
                    // 处理网络错误
                    println("网络连接失败: ${result.exception.message}")
                }
                is NetworkResult.Loading -> {
                    // 显示加载状态
                    println("正在登录...")
                }
            }
        }
    }
    
    /**
     * 用户注册示例
     */
    fun registerExample(phone: String, code: String, password: String) {
        CoroutineScope(Dispatchers.Main).launch {
            val result = userRepository.register(
                phone = phone,
                verificationCode = code,
                password = password,
                nickname = "新用户",
                agreementVersion = "1.0"
            )
            
            when (result) {
                is NetworkResult.Success -> {
                    val registerResponse = result.data
                    println("注册成功: ${registerResponse.user.nickname}")
                    println("获得免费会员天数: ${registerResponse.freeMembershipDays}")
                }
                is NetworkResult.Error -> {
                    when (result.code) {
                        409 -> println("手机号已注册")
                        400 -> println("验证码错误或已过期")
                        else -> println("注册失败: ${result.message}")
                    }
                }
                is NetworkResult.NetworkError -> {
                    println("网络连接失败，请检查网络设置")
                }
                else -> {}
            }
        }
    }
    
    /**
     * 微信登录示例
     */
    fun wechatLoginExample(wechatCode: String) {
        CoroutineScope(Dispatchers.Main).launch {
            val result = userRepository.wechatLogin(wechatCode)
            
            when (result) {
                is NetworkResult.Success -> {
                    val wechatResponse = result.data
                    if (wechatResponse.isNewUser) {
                        println("微信登录成功，新用户注册")
                        println("获得免费会员天数: ${wechatResponse.freeMembershipDays}")
                    } else {
                        println("微信登录成功，欢迎回来: ${wechatResponse.user.nickname}")
                    }
                }
                is NetworkResult.Error -> {
                    when (result.code) {
                        400 -> println("微信授权码无效")
                        401 -> println("微信授权失败")
                        else -> println("微信登录失败: ${result.message}")
                    }
                }
                is NetworkResult.NetworkError -> {
                    println("网络连接失败")
                }
                else -> {}
            }
        }
    }
    
    /**
     * 获取用户信息示例
     */
    fun getUserInfoExample() {
        CoroutineScope(Dispatchers.Main).launch {
            val result = userRepository.getUserInfo()
            
            when (result) {
                is NetworkResult.Success -> {
                    val userInfo = result.data
                    println("用户信息:")
                    println("昵称: ${userInfo.nickname}")
                    println("手机号: ${userInfo.phone}")
                    println("注册时间: ${userInfo.registerTime}")
                }
                is NetworkResult.Error -> {
                    if (result.code == 401) {
                        println("登录已过期，请重新登录")
                    } else {
                        println("获取用户信息失败: ${result.message}")
                    }
                }
                is NetworkResult.NetworkError -> {
                    println("网络连接失败")
                }
                else -> {}
            }
        }
    }
    
    /**
     * 发送验证码示例
     */
    fun sendVerificationCodeExample(phone: String) {
        CoroutineScope(Dispatchers.Main).launch {
            val result = userRepository.sendVerificationCode(phone, "register")
            
            when (result) {
                is NetworkResult.Success -> {
                    println("验证码发送成功")
                }
                is NetworkResult.Error -> {
                    when (result.code) {
                        400 -> println("手机号格式错误")
                        429 -> println("发送过于频繁，请稍后重试")
                        else -> println("发送验证码失败: ${result.message}")
                    }
                }
                is NetworkResult.NetworkError -> {
                    println("网络连接失败")
                }
                else -> {}
            }
        }
    }
    
    /**
     * 获取会员信息示例
     */
    fun getMembershipInfoExample() {
        CoroutineScope(Dispatchers.Main).launch {
            val result = userRepository.getMembershipInfo()
            
            when (result) {
                is NetworkResult.Success -> {
                    val membershipInfo = result.data
                    println("会员信息:")
                    println("会员类型: ${if (membershipInfo.membershipType == 1) "VIP" else "普通"}")
                    println("到期时间: ${membershipInfo.expireTime}")
                    println("是否过期: ${membershipInfo.isExpired}")
                }
                is NetworkResult.Error -> {
                    println("获取会员信息失败: ${result.message}")
                }
                is NetworkResult.NetworkError -> {
                    println("网络连接失败")
                }
                else -> {}
            }
        }
    }
}