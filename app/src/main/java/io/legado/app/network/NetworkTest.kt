package io.legado.app.network

import android.content.Context
import io.legado.app.constant.AppLog
import io.legado.app.network.dto.*
import io.legado.app.network.repository.UserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 网络层测试类
 * 用于验证网络配置是否正确
 */
class NetworkTest {
    
    companion object {
        /**
         * 测试网络连接
         */
        fun testNetworkConnection(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    // 初始化网络层
                    NetworkInitializer.initialize(context)
                    
                    // 创建用户仓库
                    val userRepository = UserRepository()
                    
                    // 测试发送验证码接口（不需要认证）
                    val result = userRepository.sendVerificationCode("13800138000", "register")
                    
                    when (result) {
                        is NetworkResult.Success -> {
                            AppLog.put("网络连接测试成功")
                        }
                        is NetworkResult.Error -> {
                            AppLog.put("网络连接测试失败: ${result.code} - ${result.message}")
                        }
                        is NetworkResult.NetworkError -> {
                            AppLog.put("网络连接错误: ${result.exception.message}")
                        }
                        is NetworkResult.Loading -> {
                            AppLog.put("网络请求正在处理中...")
                        }
                    }
                } catch (e: Exception) {
                    AppLog.put("网络连接测试异常: ${e.message}", e)
                }
            }
        }
        
        /**
         * 测试API接口定义
         */
        fun testApiDefinition() {
            try {
                val networkClient = NetworkClient.getInstance()
                val userApi = networkClient.getUserApi()
                AppLog.put("API接口定义测试成功，UserApi实例创建正常")
            } catch (e: Exception) {
                AppLog.put("API接口定义测试失败: ${e.message}", e)
            }
        }
    }
}