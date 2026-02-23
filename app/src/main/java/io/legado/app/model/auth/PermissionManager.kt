package io.legado.app.model.auth

import android.content.Context
import io.legado.app.data.entities.UserInfo
import io.legado.app.utils.LogUtils

/**
 * 权限管理器
 * 负责统一管理功能访问权限，区分Legado内置功能和需要token的新功能
 */
class PermissionManager private constructor(private val context: Context) {
    
    companion object {
        @Volatile
        private var INSTANCE: PermissionManager? = null
        
        fun getInstance(context: Context): PermissionManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PermissionManager(context.applicationContext).also { INSTANCE = it }
            }
        }
        
        // 功能分类常量
        private val LEGADO_CORE_FEATURES = setOf(
            "book_reading",      // 图书阅读
            "book_search",       // 图书搜索
            "book_source",       // 书源管理
            "rss_reading",       // RSS阅读
            "local_book",        // 本地图书
            "book_cache",        // 图书缓存
            "reading_record",    // 阅读记录
            "bookmark",          // 书签管理
            "replace_rule",      // 替换规则
            "txt_toc_rule",      // TXT目录规则
            "theme_config",      // 主题配置
            "backup_restore"     // 备份恢复
        )
        
        private val TOKEN_REQUIRED_FEATURES = setOf(
            "cloud_sync",        // 云端同步
            "membership_info",   // 会员信息
            "user_profile",      // 用户资料
            "premium_content",   // 精品内容
            "social_features",   // 社交功能
            "recommendation",    // 个性化推荐
            "statistics",        // 阅读统计
            "payment",           // 支付功能
            "vip_content",       // VIP内容
            "advanced_search",   // 高级搜索
            "custom_themes",     // 自定义主题
            "data_analysis"      // 数据分析
        )
        
        private val MEMBER_ONLY_FEATURES = setOf(
            "premium_content",   // 精品内容
            "vip_content",       // VIP内容
            "advanced_search",   // 高级搜索
            "custom_themes",     // 自定义主题
            "data_analysis"      // 数据分析
        )
    }
    
    private val guestModeManager = GuestModeManager.getInstance(context)
    
    /**
     * 检查功能是否需要token认证
     */
    fun requiresAuthentication(feature: String): Boolean {
        return TOKEN_REQUIRED_FEATURES.contains(feature)
    }
    
    /**
     * 检查功能是否需要会员权限
     */
    fun requiresMembership(feature: String): Boolean {
        return MEMBER_ONLY_FEATURES.contains(feature)
    }
    
    /**
     * 检查功能是否为Legado核心功能
     */
    fun isLegadoCoreFeature(feature: String): Boolean {
        return LEGADO_CORE_FEATURES.contains(feature)
    }
    
    /**
     * 检查用户是否可以访问指定功能
     */
    fun canAccessFeature(feature: String, userState: UserState): FeatureAccessResult {
        return when {
            // 未知功能，默认拒绝访问
            !isKnownFeature(feature) -> {
                FeatureAccessResult.Denied(
                    reason = AccessDeniedReason.UNKNOWN_FEATURE,
                    message = "未知功能: $feature"
                )
            }
            
            // Legado核心功能，所有用户都可以访问
            isLegadoCoreFeature(feature) -> {
                FeatureAccessResult.Allowed
            }
            
            // 需要认证的功能
            requiresAuthentication(feature) -> {
                checkAuthenticatedFeatureAccess(feature, userState)
            }
            
            // 其他功能默认允许
            else -> FeatureAccessResult.Allowed
        }
    }
    
    /**
     * 检查需要认证的功能访问权限
     */
    private fun checkAuthenticatedFeatureAccess(feature: String, userState: UserState): FeatureAccessResult {
        return when {
            // 游客模式不能访问需要认证的功能
            userState.isGuest -> {
                FeatureAccessResult.Denied(
                    reason = AccessDeniedReason.GUEST_MODE_RESTRICTION,
                    message = guestModeManager.getFeatureRestrictionMessage(feature),
                    suggestedAction = "请登录后使用此功能"
                )
            }
            
            // 未登录用户不能访问需要认证的功能
            !userState.isLoggedIn -> {
                FeatureAccessResult.Denied(
                    reason = AccessDeniedReason.NOT_LOGGED_IN,
                    message = "此功能需要登录后使用",
                    suggestedAction = "请先登录"
                )
            }
            
            // 需要会员权限的功能
            requiresMembership(feature) -> {
                checkMembershipFeatureAccess(feature, userState)
            }
            
            // 已登录用户可以访问其他需要认证的功能
            else -> FeatureAccessResult.Allowed
        }
    }
    
    /**
     * 检查需要会员权限的功能访问权限
     */
    private fun checkMembershipFeatureAccess(feature: String, userState: UserState): FeatureAccessResult {
        val user = userState.user ?: return FeatureAccessResult.Denied(
            reason = AccessDeniedReason.USER_INFO_MISSING,
            message = "用户信息缺失"
        )
        
        return when {
            // 检查会员状态
            !isValidMember(user) -> {
                FeatureAccessResult.Denied(
                    reason = AccessDeniedReason.MEMBERSHIP_REQUIRED,
                    message = getMembershipRequiredMessage(feature),
                    suggestedAction = "开通会员后使用此功能"
                )
            }
            
            // 有效会员可以访问
            else -> FeatureAccessResult.Allowed
        }
    }
    
    /**
     * 检查是否为有效会员
     */
    private fun isValidMember(user: UserInfo): Boolean {
        return when {
            user.membershipType <= 0 -> false // 非会员
            user.membershipExpire == null -> true // 永久会员
            user.membershipExpire!! > System.currentTimeMillis() -> true // 未过期会员
            else -> false // 过期会员
        }
    }
    
    /**
     * 检查是否为已知功能
     */
    private fun isKnownFeature(feature: String): Boolean {
        return LEGADO_CORE_FEATURES.contains(feature) || TOKEN_REQUIRED_FEATURES.contains(feature)
    }
    
    /**
     * 获取会员功能限制提示信息
     */
    private fun getMembershipRequiredMessage(feature: String): String {
        return when (feature) {
            "premium_content" -> "精品内容需要会员权限，开通会员享受更多优质资源"
            "vip_content" -> "VIP内容专为会员用户提供，开通会员解锁全部内容"
            "advanced_search" -> "高级搜索功能需要会员权限，更精准的搜索体验"
            "custom_themes" -> "自定义主题需要会员权限，个性化你的阅读界面"
            "data_analysis" -> "数据分析功能需要会员权限，深度了解你的阅读习惯"
            else -> "此功能需要会员权限，开通会员享受完整功能"
        }
    }
    
    /**
     * 获取所有Legado核心功能列表
     */
    fun getLegadoCoreFeatures(): Set<String> = LEGADO_CORE_FEATURES.toSet()
    
    /**
     * 获取所有需要token认证的功能列表
     */
    fun getTokenRequiredFeatures(): Set<String> = TOKEN_REQUIRED_FEATURES.toSet()
    
    /**
     * 获取所有需要会员权限的功能列表
     */
    fun getMemberOnlyFeatures(): Set<String> = MEMBER_ONLY_FEATURES.toSet()
    
    /**
     * 记录功能访问日志
     */
    fun logFeatureAccess(feature: String, result: FeatureAccessResult, userState: UserState) {
        val userType = when {
            userState.isGuest -> "游客"
            userState.isLoggedIn -> "用户(${userState.user?.nickname})"
            else -> "未登录"
        }
        
        when (result) {
            is FeatureAccessResult.Allowed -> {
                LogUtils.d("PermissionManager", "$userType 访问功能 '$feature' - 允许")
            }
            is FeatureAccessResult.Denied -> {
                LogUtils.d("PermissionManager", "$userType 访问功能 '$feature' - 拒绝: ${result.reason}")
            }
        }
    }
}

/**
 * 功能访问结果
 */
sealed class FeatureAccessResult {
    object Allowed : FeatureAccessResult()
    
    data class Denied(
        val reason: AccessDeniedReason,
        val message: String,
        val suggestedAction: String? = null
    ) : FeatureAccessResult()
}

/**
 * 访问被拒绝的原因
 */
enum class AccessDeniedReason {
    UNKNOWN_FEATURE,           // 未知功能
    GUEST_MODE_RESTRICTION,    // 游客模式限制
    NOT_LOGGED_IN,            // 未登录
    MEMBERSHIP_REQUIRED,       // 需要会员权限
    USER_INFO_MISSING,        // 用户信息缺失
    TOKEN_EXPIRED,            // 令牌过期
    INSUFFICIENT_PERMISSIONS   // 权限不足
}