package io.legado.app.network.api

import io.legado.app.network.dto.ApiResponse
import io.legado.app.network.dto.AppVersionInfo
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * APP版本检查API
 * 公开接口，不需要鉴权
 */
interface AppVersionApi {

    /**
     * 检查更新
     * GET /api/admin/app/version/check?versionCode=xxx
     */
    @GET("app/version/check")
    suspend fun checkUpdate(
        @Query("versionCode") versionCode: Int
    ): Response<ApiResponse<AppVersionInfo>>
}
