package io.legado.app.lib.qq

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.tencent.connect.UserInfo
import com.tencent.connect.common.Constants
import com.tencent.tauth.IUiListener
import com.tencent.tauth.Tencent
import com.tencent.tauth.UiError
import io.legado.app.BuildConfig
import io.legado.app.utils.LogUtils
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import kotlin.coroutines.resume

/**
 * QQ授权管理器
 * 使用静态回调方式，与WechatAuthManager保持一致
 */
class QQAuthManager private constructor(private val context: Context) {

    private var tencent: Tencent? = null

    companion object {
        @Volatile
        private var INSTANCE: QQAuthManager? = null

        fun getInstance(context: Context): QQAuthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: QQAuthManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    init {
        initQQSDK()
    }

    private fun initQQSDK() {
        try {
            // QQ SDK 3.5.x 需要传入Authorities参数
            val authorities = "${context.packageName}.fileprovider"
            tencent = Tencent.createInstance(BuildConfig.QQ_APP_ID, context, authorities)
            // 设置权限已授权（解决-6 permission not granted问题）
            Tencent.setIsPermissionGranted(true)
            LogUtils.d("QQAuthManager", "QQ SDK初始化成功, appId=${BuildConfig.QQ_APP_ID}")
        } catch (e: Exception) {
            LogUtils.e("QQAuthManager", "QQ SDK初始化失败: ${e.message}")
        }
    }

    /**
     * 检查QQ是否安装
     */
    fun isQQInstalled(): Boolean {
        return tencent?.isQQInstalled(context) == true
    }

    /**
     * 发起QQ授权登录
     */
    suspend fun requestAuth(activity: Activity): QQAuthResult {
        return suspendCancellableCoroutine { continuation ->
            try {
                val listener = object : IUiListener {
                    override fun onComplete(response: Any?) {
                        try {
                            val json = response as? JSONObject
                            if (json != null) {
                                val openId = json.optString("openid")
                                val accessToken = json.optString("access_token")
                                val expiresIn = json.optLong("expires_in")
                                LogUtils.d("QQAuthManager", "QQ授权成功, openId=$openId")
                                
                                tencent?.setAccessToken(accessToken, expiresIn.toString())
                                tencent?.openId = openId
                                
                                if (continuation.isActive) {
                                    continuation.resume(
                                        QQAuthResult.Success(
                                            openId = openId,
                                            accessToken = accessToken,
                                            expiresIn = expiresIn
                                        )
                                    )
                                }
                            } else {
                                if (continuation.isActive) {
                                    continuation.resume(QQAuthResult.Error(-1, "QQ授权返回数据为空"))
                                }
                            }
                        } catch (e: Exception) {
                            if (continuation.isActive) {
                                continuation.resume(QQAuthResult.Error(-1, "解析QQ授权数据失败: ${e.message}"))
                            }
                        }
                    }

                    override fun onError(error: UiError?) {
                        LogUtils.e("QQAuthManager", "QQ授权失败: ${error?.errorCode} ${error?.errorMessage}")
                        if (continuation.isActive) {
                            continuation.resume(
                                QQAuthResult.Error(
                                    error?.errorCode ?: -1,
                                    error?.errorMessage ?: "QQ授权失败"
                                )
                            )
                        }
                    }

                    override fun onCancel() {
                        LogUtils.d("QQAuthManager", "用户取消QQ授权")
                        if (continuation.isActive) {
                            continuation.resume(QQAuthResult.Error(-2, "用户取消授权"))
                        }
                    }

                    override fun onWarning(code: Int) {
                        LogUtils.d("QQAuthManager", "QQ授权警告: $code")
                    }
                }

                tencent?.login(activity, "get_user_info", listener)
            } catch (e: Exception) {
                LogUtils.e("QQAuthManager", "发起QQ授权异常: ${e.message}")
                if (continuation.isActive) {
                    continuation.resume(QQAuthResult.Error(-1, "发起QQ授权异常: ${e.message}"))
                }
            }
        }
    }

    /**
     * 获取QQ用户信息
     */
    suspend fun getUserInfo(activity: Activity): QQUserInfoResult {
        return suspendCancellableCoroutine { continuation ->
            try {
                val userInfo = UserInfo(context, tencent?.qqToken)
                userInfo.getUserInfo(object : IUiListener {
                    override fun onComplete(response: Any?) {
                        try {
                            val json = response as? JSONObject
                            if (json != null && json.optInt("ret") == 0) {
                                val nickname = json.optString("nickname")
                                val avatar = json.optString("figureurl_qq_2")
                                    .ifEmpty { json.optString("figureurl_qq_1") }
                                val gender = json.optString("gender")
                                LogUtils.d("QQAuthManager", "获取QQ用户信息成功: $nickname")
                                if (continuation.isActive) {
                                    continuation.resume(
                                        QQUserInfoResult.Success(
                                            nickname = nickname,
                                            avatar = avatar,
                                            gender = gender
                                        )
                                    )
                                }
                            } else {
                                if (continuation.isActive) {
                                    continuation.resume(
                                        QQUserInfoResult.Error("获取用户信息失败: ${json?.optString("msg")}")
                                    )
                                }
                            }
                        } catch (e: Exception) {
                            if (continuation.isActive) {
                                continuation.resume(QQUserInfoResult.Error("解析用户信息失败: ${e.message}"))
                            }
                        }
                    }

                    override fun onError(error: UiError?) {
                        if (continuation.isActive) {
                            continuation.resume(QQUserInfoResult.Error(error?.errorMessage ?: "获取用户信息失败"))
                        }
                    }

                    override fun onCancel() {
                        if (continuation.isActive) {
                            continuation.resume(QQUserInfoResult.Error("用户取消"))
                        }
                    }

                    override fun onWarning(code: Int) {}
                })
            } catch (e: Exception) {
                if (continuation.isActive) {
                    continuation.resume(QQUserInfoResult.Error("获取用户信息异常: ${e.message}"))
                }
            }
        }
    }

    /**
     * 处理QQ授权回调（在Activity的onActivityResult中调用）
     */
    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        Tencent.onActivityResultData(requestCode, resultCode, data, null)
    }

    /**
     * 登出QQ
     */
    fun logout() {
        tencent?.logout(context)
    }
}
