package io.legado.app.lib.wechat

import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.tencent.mm.opensdk.modelmsg.SendAuth
import com.tencent.mm.opensdk.openapi.IWXAPI
import com.tencent.mm.opensdk.openapi.WXAPIFactory
import io.legado.app.BuildConfig
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 微信授权管理器
 * 使用静态回调替代广播，避免荣耀等手机应用分身场景下广播收不到的问题
 */
class WechatAuthManager private constructor(private val context: Context) : DefaultLifecycleObserver {

    private var api: IWXAPI? = null

    companion object {
        @Volatile
        private var INSTANCE: WechatAuthManager? = null

        /**
         * 静态回调，WXEntryActivity 直接调用，不依赖广播
         */
        @Volatile
        var authCallback: ((errorCode: Int, errorMsg: String, authCode: String?) -> Unit)? = null

        fun getInstance(context: Context): WechatAuthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: WechatAuthManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        /**
         * 供 WXEntryActivity 调用，通知授权结果
         */
        fun notifyAuthResult(errorCode: Int, errorMsg: String, authCode: String?) {
            LogUtils.d("WechatAuthManager", "notifyAuthResult: errorCode=$errorCode, hasCode=${authCode != null}")
            authCallback?.invoke(errorCode, errorMsg, authCode)
            authCallback = null
        }
    }

    init {
        initWechatAPI()
    }

    private fun initWechatAPI() {
        try {
            api = WXAPIFactory.createWXAPI(context, BuildConfig.WECHAT_APPID, true)
            val isRegistered = api?.registerApp(BuildConfig.WECHAT_APPID) ?: false
            LogUtils.d("WechatAuthManager", "微信API注册结果: $isRegistered")
        } catch (e: Exception) {
            LogUtils.e("WechatAuthManager", "初始化微信API失败: ${e.message}")
        }
    }

    /**
     * 检查微信是否已安装
     */
    fun isWechatInstalled(): Boolean {
        return api?.isWXAppInstalled == true
    }

    /**
     * 检查微信版本是否支持
     */
    fun isWechatSupportApi(): Boolean {
        return try {
            val supportApi = api?.wxAppSupportAPI
            supportApi != null && supportApi != 0
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 发起微信授权登录
     */
    suspend fun requestAuth(scope: String = "snsapi_userinfo", state: String = "wechat_login"): WechatAuthResult {
        if (!isWechatInstalled()) {
            return WechatAuthResult.Error(-100, "未安装微信")
        }

        if (!isWechatSupportApi()) {
            return WechatAuthResult.Error(-101, "微信版本过低，不支持授权")
        }

        return suspendCancellableCoroutine { continuation ->
            // 设置静态回调
            authCallback = { errorCode, errorMsg, authCode ->
                val result = if (errorCode == 0 && authCode != null) {
                    WechatAuthResult.Success(authCode)
                } else {
                    WechatAuthResult.Error(errorCode, errorMsg)
                }
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }

            // 取消时清除回调
            continuation.invokeOnCancellation {
                authCallback = null
            }

            // 发起授权请求
            val req = SendAuth.Req().apply {
                this.scope = scope
                this.state = state
            }

            val success = api?.sendReq(req) ?: false
            if (!success) {
                authCallback = null
                if (continuation.isActive) {
                    continuation.resume(WechatAuthResult.Error(-102, "发起授权请求失败"))
                }
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        super.onDestroy(owner)
        authCallback = null
        api?.detach()
    }
}

/**
 * 微信授权结果
 */
sealed class WechatAuthResult {
    data class Success(val code: String) : WechatAuthResult()
    data class Error(val errorCode: Int, val errorMsg: String) : WechatAuthResult()
}
