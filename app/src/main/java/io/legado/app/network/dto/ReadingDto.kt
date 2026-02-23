package io.legado.app.network.dto

import com.google.gson.annotations.SerializedName

/**
 * 上报阅读时长请求
 */
data class ReportReadingRequest(
    @SerializedName("readingDuration")
    val readingDuration: Long
)
