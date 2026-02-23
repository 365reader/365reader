package io.legado.app.utils

import android.content.Context
import io.legado.app.model.auth.*

/**
 * 认证相关的扩展函数
 */

/**
 * 获取认证管理器实例
 */
fun Context.getAuthManager(): AuthManager = AuthProvider.getInstance(this).provideAuthManager()

/**
 * 获取用户状态管理器实例
 */
fun Context.getUserStateManager(): UserStateManager = AuthProvider.getInstance(this).provideUserStateManager()

/**
 * 获取游客模式管理器实例
 */
fun Context.getGuestModeManager(): GuestModeManager = GuestModeManager.getInstance(this)

/**
 * 获取权限管理器实例
 */
fun Context.getPermissionManager(): PermissionManager = PermissionManager.getInstance(this)

/**
 * 获取游客模式集成管理器实例
 */
fun Context.getGuestModeIntegration(): GuestModeIntegration = GuestModeIntegration.getInstance(this)

/**
 * 检查是否已登录
 */
fun Context.isUserLoggedIn(): Boolean = getAuthManager().isLoggedIn()

/**
 * 检查是否为游客模式
 */
fun Context.isGuestMode(): Boolean = getUserStateManager().userState.value.isGuest

/**
 * 检查功能访问权限
 */
fun Context.canAccessFeature(feature: String): Boolean = getAuthManager().canAccessFeature(feature)

/**
 * 获取功能访问结果详情
 */
fun Context.getFeatureAccessResult(feature: String): FeatureAccessResult {
    val userState = getUserStateManager().userState.value
    return getPermissionManager().canAccessFeature(feature, userState)
}

/**
 * 检查是否应该显示登录引导
 */
fun Context.shouldShowLoginPrompt(): Boolean = getUserStateManager().shouldShowLoginPrompt()

/**
 * 获取当前用户状态
 */
fun Context.getCurrentUserState(): UserState = getUserStateManager().userState.value

/**
 * 获取功能访问摘要
 */
fun Context.getFeatureAccessSummary(): FeatureAccessSummary = getGuestModeIntegration().getFeatureAccessSummary()

/**
 * 初始化游客模式
 */
fun Context.initializeGuestMode() {
    GuestModeInitializer.getInstance(this).initialize()
}

/**
 * 检查游客模式初始化状态
 */
fun Context.checkGuestModeInitialization(): InitializationStatus {
    return GuestModeInitializer.getInstance(this).checkInitializationStatus()
}