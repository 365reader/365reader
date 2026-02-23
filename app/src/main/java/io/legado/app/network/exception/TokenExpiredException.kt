package io.legado.app.network.exception

/**
 * Token过期异常
 * 当后端返回token过期错误码时抛出此异常
 */
class TokenExpiredException(
    message: String = "登录信息已过期，请重新登录"
) : Exception(message)
