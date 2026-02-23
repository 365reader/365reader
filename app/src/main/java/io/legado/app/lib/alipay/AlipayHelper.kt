package io.legado.app.lib.alipay

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import com.alipay.sdk.app.PayTask
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 支付宝支付工具类
 * 封装支付宝SDK的调用逻辑
 */
class AlipayHelper(private val activity: Activity) {
    
    companion object {
        private const val TAG = "AlipayHelper"
        
        // 支付结果码
        const val RESULT_CODE_SUCCESS = "9000"  // 支付成功
        const val RESULT_CODE_PROCESSING = "8000"  // 正在处理中
        const val RESULT_CODE_FAILED = "4000"  // 支付失败
        const val RESULT_CODE_REPEAT = "5000"  // 重复请求
        const val RESULT_CODE_CANCEL = "6001"  // 用户取消
        const val RESULT_CODE_NETWORK_ERROR = "6002"  // 网络连接出错
        const val RESULT_CODE_UNKNOWN = "6004"  // 支付结果未知
    }
    
    /**
     * 发起支付宝支付
     * @param orderInfo 支付宝订单信息字符串（从服务器获取）
     * @return AlipayResult 支付结果
     */
    suspend fun pay(orderInfo: String): AlipayResult = withContext(Dispatchers.IO) {
        try {
            LogUtils.d(TAG, "开始支付宝支付")
            
            // 调用支付宝SDK
            val payTask = PayTask(activity)
            val result = payTask.payV2(orderInfo, true)
            
            LogUtils.d(TAG, "支付宝返回结果: $result")
            
            // 解析支付结果
            parsePayResult(result)
        } catch (e: Exception) {
            LogUtils.e(TAG, "支付宝支付异常: ${e.message}")
            AlipayResult.Error("支付异常: ${e.message}")
        }
    }
    
    /**
     * 解析支付结果
     */
    private fun parsePayResult(result: Map<String, String>): AlipayResult {
        val resultStatus = result["resultStatus"] ?: ""
        val memo = result["memo"] ?: ""
        val resultInfo = result["result"] ?: ""
        
        LogUtils.d(TAG, "resultStatus: $resultStatus, memo: $memo")
        
        return when (resultStatus) {
            RESULT_CODE_SUCCESS -> {
                // 支付成功
                AlipayResult.Success(resultInfo)
            }
            RESULT_CODE_PROCESSING -> {
                // 正在处理中，需要查询订单状态
                AlipayResult.Processing(memo)
            }
            RESULT_CODE_CANCEL -> {
                // 用户取消
                AlipayResult.Cancel
            }
            RESULT_CODE_FAILED -> {
                // 支付失败
                AlipayResult.Error(memo.ifEmpty { "支付失败" })
            }
            RESULT_CODE_NETWORK_ERROR -> {
                // 网络错误
                AlipayResult.Error("网络连接出错，请检查网络设置")
            }
            else -> {
                // 其他错误
                AlipayResult.Error(memo.ifEmpty { "支付失败，错误码: $resultStatus" })
            }
        }
    }
}

/**
 * 支付宝支付结果
 */
sealed class AlipayResult {
    /**
     * 支付成功
     * @param resultInfo 支付结果详情
     */
    data class Success(val resultInfo: String) : AlipayResult()
    
    /**
     * 支付处理中
     * @param message 提示信息
     */
    data class Processing(val message: String) : AlipayResult()
    
    /**
     * 用户取消支付
     */
    object Cancel : AlipayResult()
    
    /**
     * 支付失败
     * @param errorMsg 错误信息
     */
    data class Error(val errorMsg: String) : AlipayResult()
}
