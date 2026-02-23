package io.legado.app.lib.wechat

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.tencent.mm.opensdk.modelpay.PayReq
import com.tencent.mm.opensdk.openapi.IWXAPI
import com.tencent.mm.opensdk.openapi.WXAPIFactory
import io.legado.app.BuildConfig
import io.legado.app.utils.LogUtils
import io.legado.app.wxapi.WXPayEntryActivity
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 微信支付管理器
 * 处理微信支付流程
 */
class WechatPayManager private constructor(private val context: Context) : DefaultLifecycleObserver {

    private var api: IWXAPI? = null
    private var payReceiver: BroadcastReceiver? = null
    
    companion object {
        private var instance: WechatPayManager? = null
        
        fun getInstance(context: Context): WechatPayManager {
            return instance ?: synchronized(this) {
                instance ?: WechatPayManager(context.applicationContext).also { instance = it }
            }
        }
        
        // 支付结果错误码
        const val ERR_OK = 0           // 支付成功
        const val ERR_CANCEL = -2      // 用户取消
        const val ERR_FAIL = -1        // 支付失败
    }
    
    init {
        initWechatAPI()
    }
    
    private fun initWechatAPI() {
        try {
            api = WXAPIFactory.createWXAPI(context, BuildConfig.WECHAT_APPID, true)
            val isRegistered = api?.registerApp(BuildConfig.WECHAT_APPID) ?: false
            LogUtils.d("WechatPayManager", "微信支付API注册结果: $isRegistered")
        } catch (e: Exception) {
            LogUtils.e("WechatPayManager", "初始化微信支付API失败: ${e.message}")
        }
    }
    
    /**
     * 检查微信是否可用
     */
    fun isWechatAvailable(): WechatAvailability {
        val api = this.api ?: return WechatAvailability.NOT_INSTALLED
        
        return when {
            api.isWXAppInstalled == false -> WechatAvailability.NOT_INSTALLED
            (api.wxAppSupportAPI ?: 0) == 0 -> WechatAvailability.VERSION_TOO_LOW
            else -> WechatAvailability.AVAILABLE
        }
    }
    
    /**
     * 发起微信支付
     * @param payParams 支付参数（从后端获取）
     * @return 支付结果
     */
    suspend fun pay(payParams: WechatPayParams): WechatPayResult {
        val availability = isWechatAvailable()
        if (availability != WechatAvailability.AVAILABLE) {
            return WechatPayResult.Error(
                errorCode = -100,
                errorMsg = when (availability) {
                    WechatAvailability.NOT_INSTALLED -> "未安装微信"
                    WechatAvailability.VERSION_TOO_LOW -> "微信版本过低"
                    else -> "微信不可用"
                }
            )
        }
        
        return suspendCancellableCoroutine { continuation ->
            // 注册支付结果接收器
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    val errorCode = intent?.getIntExtra(WXPayEntryActivity.EXTRA_ERROR_CODE, -1) ?: -1
                    val errorMsg = intent?.getStringExtra(WXPayEntryActivity.EXTRA_ERROR_MSG) ?: ""
                    
                    LogUtils.d("WechatPayManager", "收到支付结果: errorCode=$errorCode, errorMsg=$errorMsg")
                    
                    // 取消注册接收器
                    try {
                        context?.unregisterReceiver(this)
                    } catch (e: Exception) {
                        LogUtils.e("WechatPayManager", "取消注册接收器失败: ${e.message}")
                    }
                    payReceiver = null
                    
                    // 返回结果
                    val result = when (errorCode) {
                        ERR_OK -> WechatPayResult.Success
                        ERR_CANCEL -> WechatPayResult.Cancel
                        else -> WechatPayResult.Error(errorCode, errorMsg)
                    }
                    
                    if (continuation.isActive) {
                        continuation.resume(result)
                    }
                }
            }
            
            payReceiver = receiver
            
            // 注册广播接收器
            val filter = IntentFilter(WXPayEntryActivity.ACTION_PAY_RESULT)
            context.registerReceiver(receiver, filter)
            
            // 发起支付请求
            val req = PayReq()
            req.appId = payParams.appId
            req.partnerId = payParams.partnerId
            req.prepayId = payParams.prepayId
            req.packageValue = payParams.packageValue
            req.nonceStr = payParams.nonceStr
            req.timeStamp = payParams.timeStamp
            req.sign = payParams.sign
            
            val success = api?.sendReq(req) ?: false
            
            if (!success) {
                // 发起支付失败
                try {
                    context.unregisterReceiver(receiver)
                } catch (e: Exception) {
                    LogUtils.e("WechatPayManager", "取消注册接收器失败: ${e.message}")
                }
                payReceiver = null
                
                if (continuation.isActive) {
                    continuation.resume(
                        WechatPayResult.Error(
                            errorCode = -102,
                            errorMsg = "发起支付请求失败"
                        )
                    )
                }
            }
            
            // 设置取消回调
            continuation.invokeOnCancellation {
                try {
                    payReceiver?.let { context.unregisterReceiver(it) }
                } catch (e: Exception) {
                    LogUtils.e("WechatPayManager", "取消注册接收器失败: ${e.message}")
                }
                payReceiver = null
            }
        }
    }
    
    override fun onDestroy(owner: LifecycleOwner) {
        try {
            payReceiver?.let { context.unregisterReceiver(it) }
        } catch (e: Exception) {
            LogUtils.e("WechatPayManager", "清理接收器失败: ${e.message}")
        }
        payReceiver = null
    }
}

/**
 * 微信支付参数
 * 这些参数应该从后端获取
 */
data class WechatPayParams(
    val appId: String,
    val partnerId: String,
    val prepayId: String,
    val packageValue: String,
    val nonceStr: String,
    val timeStamp: String,
    val sign: String
)

/**
 * 微信支付结果
 */
sealed class WechatPayResult {
    object Success : WechatPayResult()
    object Cancel : WechatPayResult()
    data class Error(val errorCode: Int, val errorMsg: String) : WechatPayResult()
}
