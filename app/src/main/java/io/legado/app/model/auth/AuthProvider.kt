package io.legado.app.model.auth

import android.content.Context
import io.legado.app.model.auth.api.AuthApiService
import io.legado.app.model.auth.api.AuthApiServiceImpl

/**
 * 认证服务提供者
 * 提供认证相关服务的单例实例
 */
class AuthProvider private constructor(private val context: Context) {
    
    companion object {
        @Volatile
        private var INSTANCE: AuthProvider? = null
        
        fun getInstance(context: Context): AuthProvider {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AuthProvider(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
    
    private val userStateManager: UserStateManager by lazy {
        UserStateManager(context)
    }
    
    private val apiService: AuthApiService by lazy {
        AuthApiServiceImpl(context)
    }
    
    private val authManager: AuthManager by lazy {
        AuthManagerImpl(apiService, userStateManager, context)
    }
    
    /**
     * 获取用户状态管理器实例
     */
    fun provideUserStateManager(): UserStateManager = userStateManager
    
    /**
     * 获取认证管理器实例
     */
    fun provideAuthManager(): AuthManager = authManager
    
    /**
     * 获取API服务实例
     */
    fun provideApiService(): AuthApiService = apiService
}