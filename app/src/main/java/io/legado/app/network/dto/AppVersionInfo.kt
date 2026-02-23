package io.legado.app.network.dto

import com.google.gson.annotations.SerializedName

/**
 * APP版本信息（服务端返回）
 */
data class AppVersionInfo(
    @SerializedName("id")
    val id: Long = 0,

    @SerializedName("versionName")
    val versionName: String = "",

    @SerializedName("versionCode")
    val versionCode: Int = 0,

    @SerializedName("downloadUrl")
    val downloadUrl: String = "",

    @SerializedName("enableBrowserDownload")
    val enableBrowserDownload: Int = 1,

    @SerializedName("enableMarketDownload")
    val enableMarketDownload: Int = 0,

    @SerializedName("updateLog")
    val updateLog: String? = null,

    @SerializedName("forceUpdate")
    val forceUpdate: Int = 0,

    @SerializedName("status")
    val status: Int = 1
)
