package io.legado.app.help.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.tencent.mm.opensdk.modelmsg.SendMessageToWX
import com.tencent.mm.opensdk.modelmsg.WXMediaMessage
import com.tencent.mm.opensdk.modelmsg.WXWebpageObject
import com.tencent.mm.opensdk.openapi.IWXAPI
import com.tencent.mm.opensdk.openapi.WXAPIFactory
import io.legado.app.BuildConfig
import io.legado.app.utils.LogUtils
import java.io.ByteArrayOutputStream

/**
 * 微信分享帮助类
 * 使用微信SDK实现富链接卡片分享（带标题、描述、缩略图）
 */
object WechatShareHelper {

    private const val TAG = "WechatShareHelper"
    private const val THUMB_SIZE = 150

    private var api: IWXAPI? = null

    private fun getApi(context: Context): IWXAPI {
        if (api == null) {
            api = WXAPIFactory.createWXAPI(context.applicationContext, BuildConfig.WECHAT_APPID, true)
            api!!.registerApp(BuildConfig.WECHAT_APPID)
        }
        return api!!
    }

    /**
     * 分享网页链接到微信好友（富链接卡片）
     */
    fun shareToFriend(
        context: Context,
        title: String,
        description: String,
        webpageUrl: String,
        thumbBitmap: Bitmap?
    ) {
        shareWebpage(context, title, description, webpageUrl, thumbBitmap, SendMessageToWX.Req.WXSceneSession)
    }

    /**
     * 分享网页链接到微信朋友圈（富链接卡片）
     */
    fun shareToTimeline(
        context: Context,
        title: String,
        description: String,
        webpageUrl: String,
        thumbBitmap: Bitmap?
    ) {
        shareWebpage(context, title, description, webpageUrl, thumbBitmap, SendMessageToWX.Req.WXSceneTimeline)
    }

    private fun shareWebpage(
        context: Context,
        title: String,
        description: String,
        webpageUrl: String,
        thumbBitmap: Bitmap?,
        scene: Int
    ) {
        val wxApi = getApi(context)

        if (!wxApi.isWXAppInstalled) {
            LogUtils.e(TAG, "微信未安装")
            return
        }

        val webpage = WXWebpageObject()
        webpage.webpageUrl = webpageUrl

        val msg = WXMediaMessage(webpage)
        msg.title = title
        msg.description = description

        // 设置缩略图（微信要求不超过32KB）
        if (thumbBitmap != null) {
            msg.thumbData = bitmapToByteArray(thumbBitmap, THUMB_SIZE)
        }

        val req = SendMessageToWX.Req()
        req.transaction = "webpage_${System.currentTimeMillis()}"
        req.message = msg
        req.scene = scene

        val result = wxApi.sendReq(req)
        LogUtils.d(TAG, "微信分享请求发送结果: $result, scene=$scene")
    }

    /**
     * 将Bitmap压缩为字节数组，确保不超过32KB
     */
    private fun bitmapToByteArray(bitmap: Bitmap, size: Int): ByteArray {
        val scaled = Bitmap.createScaledBitmap(bitmap, size, size, true)
        val output = ByteArrayOutputStream()
        var quality = 85
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
        // 确保不超过32KB
        while (output.toByteArray().size > 32 * 1024 && quality > 10) {
            output.reset()
            quality -= 10
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
        }
        if (scaled != bitmap) {
            scaled.recycle()
        }
        return output.toByteArray()
    }

    /**
     * 检查微信是否已安装
     */
    fun isWechatInstalled(context: Context): Boolean {
        return getApi(context).isWXAppInstalled
    }
}
