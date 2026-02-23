package io.legado.app.ui.vip

import com.google.gson.JsonSyntaxException
import io.legado.app.lib.network.ApiClient
import io.legado.app.lib.wechat.WechatPayParams
import io.legado.app.network.dto.CreateVipOrderRequest
import io.legado.app.network.dto.VipConfig
import io.legado.app.network.dto.VipOrder
import io.legado.app.network.exception.TokenExpiredException

/**
 * 会员购买ViewModel
 * 处理会员套餐加载和订单创建的业务逻辑
 */
class VipPurchaseViewModel {
    
    private val apiClient = ApiClient.getInstance()
    
    /**
     * 加载所有可用的会员套餐
     */
    suspend fun loadVipConfigs(): List<VipConfig> {
        try {
            val response = apiClient.getVipConfigs()
            
            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse?.isSuccess() == true) {
                    val data = apiResponse.data
                    if (data != null) {
                        // 只返回启用的配置，并按排序字段排序
                        return data
                            .filter { it.isEnabled() }
                            .sortedBy { it.sortOrder ?: Int.MAX_VALUE }
                    }
                }
                // 检查是否token过期
                if (apiResponse?.isTokenExpired() == true) {
                    throw TokenExpiredException(apiResponse.message ?: "登录信息已过期，请重新登录")
                }
                throw Exception(apiResponse?.message ?: "加载会员套餐失败")
            } else {
                throw Exception("网络请求失败: ${response.code()}")
            }
        } catch (e: JsonSyntaxException) {
            // 后端返回空字符串时会抛出此异常
            return emptyList()
        }
    }
    
    /**
     * 创建会员订单
     * @param configId 会员配置ID
     * @param payType 支付方式：wechat/alipay
     */
    suspend fun createOrder(configId: Int, payType: String): VipOrder {
        try {
            val request = CreateVipOrderRequest(configId, payType)
            val response = apiClient.createVipOrder(request)
            
            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse?.isSuccess() == true) {
                    val data = apiResponse.data
                    if (data != null) {
                        return data
                    }
                }
                // 检查是否token过期
                if (apiResponse?.isTokenExpired() == true) {
                    throw TokenExpiredException(apiResponse.message ?: "登录信息已过期，请重新登录")
                }
                throw Exception(apiResponse?.message ?: "创建订单失败")
            } else {
                throw Exception("网络请求失败: ${response.code()}")
            }
        } catch (e: JsonSyntaxException) {
            // 后端返回空字符串而不是对象时会抛出此异常
            throw Exception("创建订单失败：服务器返回数据格式错误")
        }
    }
    
    /**
     * 获取支付参数
     * 调用后端接口获取微信支付所需的参数
     */
    suspend fun getPayParams(orderNo: String): WechatPayParams {
        try {
            val response = apiClient.getWechatPayParams(orderNo)
            
            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse?.isSuccess() == true) {
                    val data = apiResponse.data
                    if (data != null) {
                        return WechatPayParams(
                            appId = data["appId"] as? String ?: "",
                            partnerId = data["partnerId"] as? String ?: "",
                            prepayId = data["prepayId"] as? String ?: "",
                            packageValue = data["packageValue"] as? String ?: "Sign=WXPay",
                            nonceStr = data["nonceStr"] as? String ?: "",
                            timeStamp = data["timeStamp"] as? String ?: "",
                            sign = data["sign"] as? String ?: ""
                        )
                    }
                }
                // 检查是否token过期
                if (apiResponse?.isTokenExpired() == true) {
                    throw TokenExpiredException(apiResponse.message ?: "登录信息已过期，请重新登录")
                }
                throw Exception(apiResponse?.message ?: "获取支付参数失败")
            } else {
                throw Exception("网络请求失败: ${response.code()}")
            }
        } catch (e: JsonSyntaxException) {
            throw Exception("获取支付参数失败：服务器返回数据格式错误")
        }
    }
    
    /**
     * 获取支付宝支付参数
     * 调用后端接口获取支付宝支付所需的订单信息字符串
     */
    suspend fun getAlipayParams(orderNo: String): String {
        try {
            val response = apiClient.getAlipayParams(orderNo)
            
            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse?.isSuccess() == true) {
                    val data = apiResponse.data
                    if (data != null && data.containsKey("orderString")) {
                        return data["orderString"] as? String ?: throw Exception("支付宝订单信息为空")
                    }
                }
                // 检查是否token过期
                if (apiResponse?.isTokenExpired() == true) {
                    throw TokenExpiredException(apiResponse.message ?: "登录信息已过期，请重新登录")
                }
                throw Exception(apiResponse?.message ?: "获取支付宝支付参数失败")
            } else {
                throw Exception("网络请求失败: ${response.code()}")
            }
        } catch (e: JsonSyntaxException) {
            throw Exception("获取支付宝参数失败：服务器返回数据格式错误")
        }
    }
    
    /**
     * 查询订单详情
     */
    suspend fun getOrder(orderNo: String): VipOrder {
        try {
            val response = apiClient.getVipOrder(orderNo)
            
            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse?.isSuccess() == true) {
                    val data = apiResponse.data
                    if (data != null) {
                        return data
                    }
                }
                // 检查是否token过期
                if (apiResponse?.isTokenExpired() == true) {
                    throw TokenExpiredException(apiResponse.message ?: "登录信息已过期，请重新登录")
                }
                throw Exception(apiResponse?.message ?: "查询订单失败")
            } else {
                throw Exception("网络请求失败: ${response.code()}")
            }
        } catch (e: JsonSyntaxException) {
            throw Exception("查询订单失败：服务器返回数据格式错误")
        }
    }
}
