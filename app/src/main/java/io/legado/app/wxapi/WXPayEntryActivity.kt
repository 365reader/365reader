package io.legado.app.wxapi

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.tencent.mm.opensdk.constants.ConstantsAPI
import com.tencent.mm.opensdk.modelbase.BaseReq
import com.tencent.mm.opensdk.modelbase.BaseResp
import com.tencent.mm.opensdk.openapi.IWXAPI
import com.tencent.mm.opensdk.openapi.IWXAPIEventHandler
import com.tencent.mm.opensdk.openapi.WXAPIFactory
import io.legado.app.BuildConfig
import io.legado.app.utils.LogUtils

/**
 * 微信支付回调Activity
 * 必须放在包名.wxapi包下，且类名必须为WXPayEntryActivity
 */
class WXPayEntryActivity : Activity(), IWXAPIEventHandler {

    private var api: IWXAPI? = null

    companion object {
        const val ACTION_PAY_RESULT = "io.legado.app.WECHAT_PAY_RESULT"
        const val EXTRA_ERROR_CODE = "error_code"
        const val EXTRA_ERROR_MSG = "error_msg"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            api = WXAPIFactory.createWXAPI(this, BuildConfig.WECHAT_APPID, false)
            api?.handleIntent(intent, this)
        } catch (e: Exception) {
            LogUtils.e("WXPayEntryActivity", "初始化失败: ${e.message}")
            finish()
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        api?.handleIntent(intent, this)
    }

    override fun onReq(req: BaseReq?) {
        // 微信发起的请求，暂不处理
    }

    override fun onResp(resp: BaseResp?) {
        LogUtils.d("WXPayEntryActivity", "支付回调: errCode=${resp?.errCode}, errStr=${resp?.errStr}")
        
        if (resp?.type == ConstantsAPI.COMMAND_PAY_BY_WX) {
            // 发送广播通知支付结果
            val intent = Intent(ACTION_PAY_RESULT)
            intent.putExtra(EXTRA_ERROR_CODE, resp.errCode)
            intent.putExtra(EXTRA_ERROR_MSG, resp.errStr)
            sendBroadcast(intent)
            
            finish()
        }
    }
}
