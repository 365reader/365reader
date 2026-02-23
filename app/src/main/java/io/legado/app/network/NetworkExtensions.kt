package io.legado.app.network

import io.legado.app.constant.AppLog
import io.legado.app.network.dto.ApiResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * 安全执行网络请求的扩展函数
 */
suspend fun <T> safeApiCall(
    apiCall: suspend () -> Response<ApiResponse<T>>
): NetworkResult<T> = withContext(Dispatchers.IO) {
    try {
        val response = apiCall()
        handleApiResponse(response)
    } catch (e: Exception) {
        AppLog.put("网络请求异常: ${e.message}", e)
        handleNetworkException(e)
    }
}

/**
 * 处理API响应
 */
private fun <T> handleApiResponse(response: Response<ApiResponse<T>>): NetworkResult<T> {
    return try {
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) {
                if (body.isSuccess()) {
                    if (body.data != null) {
                        NetworkResult.Success(body.data)
                    } else {
                        // 将字符串code转换为Int，如果转换失败使用默认值
                        val errorCode = body.code.toIntOrNull() ?: NetworkErrorCode.UNKNOWN_ERROR
                        NetworkResult.Error(errorCode, body.message ?: "数据为空")
                    }
                } else {
                    // 将字符串code转换为Int，如果转换失败使用默认值
                    val errorCode = body.code.toIntOrNull() ?: NetworkErrorCode.UNKNOWN_ERROR
                    NetworkResult.Error(errorCode, body.message ?: "请求失败")
                }
            } else {
                NetworkResult.Error(NetworkErrorCode.PARSE_ERROR, "响应数据为空")
            }
        } else {
            val errorMessage = try {
                response.errorBody()?.string() ?: "未知错误"
            } catch (e: Exception) {
                "解析错误信息失败"
            }
            NetworkResult.Error(response.code(), errorMessage)
        }
    } catch (e: Exception) {
        AppLog.put("处理API响应异常: ${e.message}", e)
        NetworkResult.Error(NetworkErrorCode.PARSE_ERROR, "解析响应数据失败: ${e.message}")
    }
}

/**
 * 处理网络异常
 */
private fun <T> handleNetworkException(exception: Exception): NetworkResult<T> {
    return when (exception) {
        is UnknownHostException -> {
            NetworkResult.NetworkError(IOException("网络连接失败，请检查网络设置"))
        }
        is SocketTimeoutException -> {
            NetworkResult.NetworkError(IOException("网络请求超时，请稍后重试"))
        }
        is IOException -> {
            NetworkResult.NetworkError(exception)
        }
        else -> {
            NetworkResult.Error(NetworkErrorCode.UNKNOWN_ERROR, exception.message ?: "未知错误")
        }
    }
}

/**
 * 扩展函数：将NetworkResult转换为Result
 */
fun <T> NetworkResult<T>.toResult(): Result<T> {
    return when (this) {
        is NetworkResult.Success -> Result.success(data)
        is NetworkResult.Error -> Result.failure(Exception("$code: $message"))
        is NetworkResult.NetworkError -> Result.failure(exception)
        is NetworkResult.Loading -> Result.failure(Exception("请求正在处理中"))
    }
}

/**
 * 扩展函数：从Result创建NetworkResult
 */
fun <T> Result<T>.toNetworkResult(): NetworkResult<T> {
    return if (isSuccess) {
        NetworkResult.Success(getOrThrow())
    } else {
        val exception = exceptionOrNull()
        if (exception is IOException) {
            NetworkResult.NetworkError(exception)
        } else {
            NetworkResult.Error(NetworkErrorCode.UNKNOWN_ERROR, exception?.message ?: "未知错误")
        }
    }
}