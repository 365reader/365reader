package io.legado.app.help.update

import com.google.gson.Gson
import com.google.gson.JsonParser
import io.legado.app.constant.AppConst
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.network.NetworkConfig
import io.legado.app.network.dto.AppVersionInfo
import kotlinx.coroutines.CoroutineScope
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * 从自有服务器检查更新
 */
object AppUpdateServer : AppUpdate.AppUpdateInterface {

    private const val TAG = "AppUpdateServer"

    override fun check(scope: CoroutineScope): Coroutine<AppUpdate.UpdateInfo> {
        return Coroutine.async(scope) {
            val baseUrl = NetworkConfig.getBaseUrl()
            val versionCode = AppConst.appInfo.versionCode.toInt()
            val versionName = AppConst.appInfo.versionName
            val url = "${baseUrl}app/version/check?versionCode=$versionCode"

            android.util.Log.d(TAG, "===== 检查更新开始 =====")
            android.util.Log.d(TAG, "当前版本名: $versionName")
            android.util.Log.d(TAG, "当前版本码: $versionCode")
            android.util.Log.d(TAG, "baseUrl: $baseUrl")
            android.util.Log.d(TAG, "请求URL: $url")

            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
            val request = Request.Builder().url(url).get().build()
            val response = client.newCall(request).execute()

            android.util.Log.d(TAG, "HTTP状态码: ${response.code}")

            if (!response.isSuccessful) {
                android.util.Log.e(TAG, "HTTP请求失败: ${response.code}")
                throw NoStackTraceException("检查更新失败(${response.code})")
            }
            val json = response.body?.string()
                ?: throw NoStackTraceException("已是最新版本")

            android.util.Log.d(TAG, "响应JSON: $json")

            val jsonObject = JsonParser.parseString(json).asJsonObject
            val code = jsonObject.get("code")?.asString
            if (code != "0000") {
                android.util.Log.e(TAG, "服务端返回错误, code=$code, message=${jsonObject.get("message")?.asString}")
                throw NoStackTraceException("检查更新失败")
            }

            // data可能是空字符串""、null或对象，需要容错处理
            val dataElement = jsonObject.get("data")
            android.util.Log.d(TAG, "data类型: ${dataElement?.javaClass?.simpleName}, isNull=${dataElement?.isJsonNull}, isPrimitive=${dataElement?.isJsonPrimitive}")

            if (dataElement == null || dataElement.isJsonNull
                || dataElement.isJsonPrimitive
            ) {
                android.util.Log.d(TAG, "无新版本（data为空）")
                throw NoStackTraceException("已是最新版本")
            }

            val data = Gson().fromJson(dataElement, AppVersionInfo::class.java)
            android.util.Log.d(TAG, "服务端版本名: ${data.versionName}, 版本码: ${data.versionCode}, 下载地址: ${data.downloadUrl}")
            android.util.Log.d(TAG, "强制更新: ${data.forceUpdate}, 浏览器下载: ${data.enableBrowserDownload}, 应用市场: ${data.enableMarketDownload}")
            android.util.Log.d(TAG, "===== 检查更新完成 =====")

            return@async AppUpdate.UpdateInfo(
                tagName = data.versionName,
                updateLog = data.updateLog ?: "暂无更新日志",
                downloadUrl = data.downloadUrl,
                fileName = "reader365_${data.versionName}.apk",
                forceUpdate = data.forceUpdate == 1,
                enableBrowserDownload = data.enableBrowserDownload == 1,
                enableMarketDownload = data.enableMarketDownload == 1
            )
        }.timeout(15000)
    }
}
