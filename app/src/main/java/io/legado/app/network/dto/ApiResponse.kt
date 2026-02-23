package io.legado.app.network.dto

import com.google.gson.annotations.SerializedName

/**
 * API统一响应格式
 */
data class ApiResponse<T>(
    @SerializedName("code")
    val code: String,  // 后端返回的是字符串类型的code，如 "0000"
    
    @SerializedName("message")
    val message: String? = null,
    
    @SerializedName("data")
    val data: T? = null,  // data可能为null
    
    @SerializedName("param")
    val param: Map<String, Any>? = null,  // 后端额外的参数
    
    @SerializedName("timestamp")
    val timestamp: Long = System.currentTimeMillis()
) {
    /**
     * 判断请求是否成功
     * 后端成功的code是 "0000"
     */
    fun isSuccess(): Boolean = code == "0000"
    
    /**
     * 判断是否token过期
     * 根据实际后端的错误码调整
     */
    fun isTokenExpired(): Boolean = code == "401" || code == "C401" || code == "C105"
    
    /**
     * 判断是否服务器错误
     */
    fun isServerError(): Boolean = code.startsWith("5")
}