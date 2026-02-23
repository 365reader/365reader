package io.legado.app.network

/**
 * 网络请求结果封装
 */
sealed class NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>()
    data class Error(val code: Int, val message: String, val exception: Throwable? = null) : NetworkResult<Nothing>()
    data class NetworkError(val exception: Throwable) : NetworkResult<Nothing>()
    data class Loading(val message: String = "加载中...") : NetworkResult<Nothing>()
}

/**
 * 网络错误码常量
 */
object NetworkErrorCode {
    const val SUCCESS = 200
    const val BAD_REQUEST = 400
    const val UNAUTHORIZED = 401
    const val FORBIDDEN = 403
    const val NOT_FOUND = 404
    const val CONFLICT = 409
    const val TOO_MANY_REQUESTS = 429
    const val INTERNAL_SERVER_ERROR = 500
    const val BAD_GATEWAY = 502
    const val SERVICE_UNAVAILABLE = 503
    
    // 自定义错误码
    const val NETWORK_ERROR = -1
    const val TIMEOUT_ERROR = -2
    const val PARSE_ERROR = -3
    const val UNKNOWN_ERROR = -4
}

/**
 * 扩展函数：判断是否成功
 */
fun <T> NetworkResult<T>.isSuccess(): Boolean = this is NetworkResult.Success

/**
 * 扩展函数：判断是否错误
 */
fun <T> NetworkResult<T>.isError(): Boolean = this is NetworkResult.Error

/**
 * 扩展函数：判断是否网络错误
 */
fun <T> NetworkResult<T>.isNetworkError(): Boolean = this is NetworkResult.NetworkError

/**
 * 扩展函数：获取数据
 */
fun <T> NetworkResult<T>.getDataOrNull(): T? = when (this) {
    is NetworkResult.Success -> data
    else -> null
}

/**
 * 扩展函数：获取错误信息
 */
fun <T> NetworkResult<T>.getErrorMessage(): String = when (this) {
    is NetworkResult.Error -> message
    is NetworkResult.NetworkError -> exception.message ?: "网络连接失败"
    else -> "未知错误"
}