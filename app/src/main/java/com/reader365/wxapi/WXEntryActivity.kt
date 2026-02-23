package com.reader365.wxapi

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.tencent.mm.opensdk.constants.ConstantsAPI
import com.tencent.mm.opensdk.modelbase.BaseReq
import com.tencent.mm.opensdk.modelbase.BaseResp
import com.tencent.mm.opensdk.modelmsg.SendAuth
import com.tencent.mm.opensdk.openapi.IWXAPI
import com.tencent.mm.opensdk.openapi.IWXAPIEventHandler
import com.tencent.mm.opensdk.openapi.WXAPIFactory
import io.legado.app.BuildConfig
import io.legado.app.lib.wechat.WechatAuthManager
import io.legado.app.utils.LogUtils

/**
 * 微信回调Activity（授权 + 分享）
 * 必须放在包名.wxapi包下，且类名必须为WXEntryActivity
 */
class WXEntryActivity : Activity(), IWXAPIEventHandler {

    private var api: IWXAPI? = null

    companion object {
        const val ACTION_WECHAT_AUTH_RESULT = "io.legado.app.WECHAT_AUTH_RESULT"
        const val EXTRA_AUTH_CODE = "auth_code"
        const val EXTRA_ERROR_CODE = "error_code"
        const val EXTRA_ERROR_MSG = "error_msg"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            api = WXAPIFactory.createWXAPI(this, BuildConfig.WECHAT_APPID, false)
            api?.handleIntent(intent, this)
        } catch (e: Exception) {
            LogUtils.e("WXEntryActivity", "onCreate error: ${e.message}")
            finish()
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        api?.handleIntent(intent, this)
    }

    override fun onReq(req: BaseReq?) {
        LogUtils.d("WXEntryActivity", "onReq: ${req?.type}")
    }

    override fun onResp(resp: BaseResp?) {
        LogUtils.d("WXEntryActivity", "onResp: ${resp?.type}, errCode: ${resp?.errCode}")
        
        when (resp?.type) {
            ConstantsAPI.COMMAND_SENDAUTH -> {
                handleAuthResp(resp as? SendAuth.Resp)
            }
            ConstantsAPI.COMMAND_SENDMESSAGE_TO_WX -> {
                // 分享回调
                LogUtils.d("WXEntryActivity", "分享回调: errCode=${resp.errCode}")
            }
        }
        
        finish()
    }

    private fun handleAuthResp(resp: SendAuth.Resp?) {
        if (resp == null) {
            sendAuthResult(-1, "响应为空", null)
            return
        }

        when (resp.errCode) {
            BaseResp.ErrCode.ERR_OK -> {
                LogUtils.d("WXEntryActivity", "微信授权成功，code: ${resp.code}")
                sendAuthResult(0, "授权成功", resp.code)
            }
            BaseResp.ErrCode.ERR_USER_CANCEL -> {
                LogUtils.d("WXEntryActivity", "用户取消微信授权")
                sendAuthResult(-2, "用户取消授权", null)
            }
            BaseResp.ErrCode.ERR_AUTH_DENIED -> {
                LogUtils.d("WXEntryActivity", "用户拒绝微信授权")
                sendAuthResult(-3, "用户拒绝授权", null)
            }
            else -> {
                LogUtils.e("WXEntryActivity", "微信授权失败: ${resp.errCode}, ${resp.errStr}")
                sendAuthResult(resp.errCode, resp.errStr ?: "授权失败", null)
            }
        }
    }

    private fun sendAuthResult(errorCode: Int, errorMsg: String, authCode: String?) {
        // 优先使用静态回调（兼容荣耀等手机应用分身场景）
        WechatAuthManager.notifyAuthResult(errorCode, errorMsg, authCode)
        
        // 同时发送广播作为兜底
        try {
            val intent = Intent(ACTION_WECHAT_AUTH_RESULT).apply {
                setPackage(packageName)
                putExtra(EXTRA_ERROR_CODE, errorCode)
                putExtra(EXTRA_ERROR_MSG, errorMsg)
                authCode?.let { putExtra(EXTRA_AUTH_CODE, it) }
            }
            sendBroadcast(intent)
        } catch (e: Exception) {
            LogUtils.e("WXEntryActivity", "发送广播失败: ${e.message}")
        }
    }
}
