package io.legado.app.help.share

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.tencent.connect.common.Constants
import com.tencent.connect.share.QQShare
import com.tencent.tauth.DefaultUiListener
import com.tencent.tauth.Tencent
import com.tencent.tauth.UiError
import io.legado.app.BuildConfig

/**
 * QQ分享帮助类
 * 使用QQ互联SDK实现结构化（富链接卡片）分享
 */
object QQShareHelper {

    private var tencent: Tencent? = null

    /**
     * 获取Tencent实例（懒加载单例）
     */
    private fun getTencentInstance(activity: Activity): Tencent {
        if (tencent == null) {
            // QQ SDK 3.5.x 隐私合规要求：必须在createInstance之前声明用户已授权
            Tencent.setIsPermissionGranted(true)
            tencent = Tencent.createInstance(
                BuildConfig.QQ_APP_ID,
                activity.applicationContext,
                "${activity.packageName}.fileProvider"
            )
        }
        return tencent!!
    }

    /**
     * 分享图文消息到QQ好友（富链接卡片）
     * 
     * @param activity 当前Activity
     * @param title 分享标题
     * @param summary 分享摘要/描述
     * @param targetUrl 点击卡片后跳转的URL
     * @param imageUrl 分享卡片的缩略图（网络URL或本地文件路径）
     * @param appName 来源应用名称（显示在卡片底部）
     * @param listener 分享回调
     */
    fun shareToQQ(
        activity: Activity,
        title: String,
        summary: String,
        targetUrl: String,
        imageUrl: String,
        appName: String,
        listener: ShareListener? = null
    ) {
        val tencent = getTencentInstance(activity)

        val params = Bundle().apply {
            putInt(QQShare.SHARE_TO_QQ_KEY_TYPE, QQShare.SHARE_TO_QQ_TYPE_DEFAULT)
            putString(QQShare.SHARE_TO_QQ_TITLE, title)
            putString(QQShare.SHARE_TO_QQ_SUMMARY, summary)
            putString(QQShare.SHARE_TO_QQ_TARGET_URL, targetUrl)
            // 判断是本地路径还是网络URL
            if (imageUrl.startsWith("http://") || imageUrl.startsWith("https://")) {
                putString(QQShare.SHARE_TO_QQ_IMAGE_URL, imageUrl)
            } else if (imageUrl.isNotEmpty()) {
                putString(QQShare.SHARE_TO_QQ_IMAGE_LOCAL_URL, imageUrl)
            }
            putString(QQShare.SHARE_TO_QQ_APP_NAME, appName)
        }

        tencent.shareToQQ(activity, params, object : DefaultUiListener() {
            override fun onComplete(response: Any?) {
                listener?.onSuccess()
            }

            override fun onError(e: UiError?) {
                listener?.onError(e?.errorMessage ?: "分享失败")
            }

            override fun onCancel() {
                listener?.onCancel()
            }

            override fun onWarning(code: Int) {
                if (code == Constants.ERROR_NO_AUTHORITY) {
                    listener?.onError("请授权QQ访问分享的文件的读取权限")
                }
            }
        })
    }

    /**
     * 处理Activity onActivityResult回调
     * 在分享的Activity的onActivityResult中调用此方法
     */
    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == Constants.REQUEST_QQ_SHARE) {
            Tencent.onActivityResultData(requestCode, resultCode, data, null)
        }
    }

    /**
     * 分享回调接口
     */
    interface ShareListener {
        fun onSuccess()
        fun onError(errorMsg: String)
        fun onCancel()
    }
}
