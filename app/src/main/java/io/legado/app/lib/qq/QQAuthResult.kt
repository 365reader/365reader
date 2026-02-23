package io.legado.app.lib.qq

/**
 * QQ授权结果
 */
sealed class QQAuthResult {
    data class Success(
        val openId: String,
        val accessToken: String,
        val expiresIn: Long
    ) : QQAuthResult()

    data class Error(
        val errorCode: Int,
        val errorMsg: String
    ) : QQAuthResult()
}

/**
 * QQ用户信息结果
 */
sealed class QQUserInfoResult {
    data class Success(
        val nickname: String,
        val avatar: String,
        val gender: String
    ) : QQUserInfoResult()

    data class Error(val errorMsg: String) : QQUserInfoResult()
}
