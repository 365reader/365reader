package io.legado.app.ui.vip

import com.google.gson.JsonSyntaxException
import io.legado.app.lib.network.ApiClient
import io.legado.app.lib.wechat.WechatPayParams
import io.legado.app.network.dto.VipOrder
import io.legado.app.network.exception.TokenExpiredException

/**
 * 订单列表ViewModel
 */
class VipOrdersViewModel {

    private val apiClient = ApiClient.getInstance()

    /**
     * 加载用户订单列表
     */
    suspend fun loadOrders(): List<VipOrder> {
        try {
            val response = apiClient.getVipOrders()

            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse?.isSuccess() == true) {
                    return apiResponse.data ?: emptyList()
                }
                // 检查是否token过期
                if (apiResponse?.isTokenExpired() == true) {
                    throw TokenExpiredException(apiResponse.message ?: "登录信息已过期，请重新登录")
                }
                throw Exception(apiResponse?.message ?: "加载订单失败")
            } else {
                throw Exception("网络请求失败: ${response.code()}")
            }
        } catch (e: JsonSyntaxException) {
            // 后端返回空字符串""而不是空数组[]时会抛出此异常
            // 这种情况视为没有订单数据
            return emptyList()
        }
    }

    /**
     * 获取微信支付参数
     */
    suspend fun getWechatPayParams(orderNo: String): WechatPayParams {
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
            throw Exception(apiResponse?.message ?: "获取支付参数失败")
        } else {
            throw Exception("网络请求失败: ${response.code()}")
        }
    }

    /**
     * 获取支付宝支付参数
     */
    suspend fun getAlipayParams(orderNo: String): String {
        val response = apiClient.getAlipayParams(orderNo)

        if (response.isSuccessful) {
            val apiResponse = response.body()
            if (apiResponse?.isSuccess() == true) {
                val data = apiResponse.data
                if (data != null && data.containsKey("orderString")) {
                    return data["orderString"] as? String ?: throw Exception("支付宝订单信息为空")
                }
            }
            throw Exception(apiResponse?.message ?: "获取支付宝支付参数失败")
        } else {
            throw Exception("网络请求失败: ${response.code()}")
        }
    }
}
