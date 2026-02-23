package io.legado.app.network.api

import io.legado.app.network.dto.AdConfigResponse
import io.legado.app.network.dto.ApiResponse
import retrofit2.Call
import retrofit2.Response
import retrofit2.http.*

/**
 * 广告相关API接口
 * 对接sz-boot-parent后端服务的广告功能
 * 
 * 注意：BASE_URL已经包含了/api/admin/，所以这里的路径不需要再加admin/前缀
 * 例如：BASE_URL = "http://172.20.10.2:9991/api/admin/"
 *      @GET("ad/config/app") -> http://172.20.10.2:9991/api/admin/ad/config/app
 */
interface AdApi {
    
    /**
     * 获取App端广告配置（协程版本）
     * GET /api/admin/ad/config/app
     */
    @GET("ad/config/app")
    suspend fun getAppConfig(): Response<ApiResponse<AdConfigResponse>>
    
    /**
     * 获取App端广告配置（同步版本）
     * 用于在SDK初始化前同步获取配置
     * GET /api/admin/ad/config/app
     */
    @GET("ad/config/app")
    fun getAppConfigSync(): Call<ApiResponse<AdConfigResponse>>
}
