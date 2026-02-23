package io.legado.app.ui.auth

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import io.legado.app.R
import io.legado.app.model.auth.GuestUsageStats
import io.legado.app.model.auth.LoginPromptReason
import io.legado.app.utils.LogUtils

/**
 * 登录引导对话框
 * 在游客模式下适时提示用户登录
 */
class LoginPromptDialog : DialogFragment() {
    
    companion object {
        private const val ARG_REASON = "reason"
        private const val ARG_USAGE_STATS = "usage_stats"
        
        fun newInstance(reason: LoginPromptReason, usageStats: GuestUsageStats): LoginPromptDialog {
            return LoginPromptDialog().apply {
                arguments = Bundle().apply {
                    putSerializable(ARG_REASON, reason)
                    putSerializable(ARG_USAGE_STATS, usageStats)
                }
            }
        }
    }
    
    private var onLoginClickListener: (() -> Unit)? = null
    private var onDismissListener: (() -> Unit)? = null
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // TODO: 实际使用时需要创建对应的布局文件 dialog_login_prompt.xml
        // return inflater.inflate(R.layout.dialog_login_prompt, container, false)
        return null
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        val reason = arguments?.getSerializable(ARG_REASON) as? LoginPromptReason ?: LoginPromptReason.NONE
        val usageStats = arguments?.getSerializable(ARG_USAGE_STATS) as? GuestUsageStats ?: GuestUsageStats()
        
        setupViews(view, reason, usageStats)
    }
    
    private fun setupViews(view: View, reason: LoginPromptReason, usageStats: GuestUsageStats) {
        // TODO: 实际使用时需要创建对应的布局文件和资源
        /*
        val iconView = view.findViewById<ImageView>(R.id.iv_prompt_icon)
        val titleView = view.findViewById<TextView>(R.id.tv_prompt_title)
        val messageView = view.findViewById<TextView>(R.id.tv_prompt_message)
        val statsView = view.findViewById<TextView>(R.id.tv_usage_stats)
        val loginButton = view.findViewById<Button>(R.id.btn_login)
        val laterButton = view.findViewById<Button>(R.id.btn_later)
        
        // 根据触发原因设置不同的提示内容
        when (reason) {
            LoginPromptReason.MAX_SESSIONS_REACHED -> {
                iconView.setImageResource(R.drawable.ic_user_circle)
                titleView.text = "体验次数已满"
                messageView.text = "您已经体验了${usageStats.sessionCount}次，登录后可享受完整功能和云端同步"
            }
            LoginPromptReason.READING_TIME_THRESHOLD -> {
                iconView.setImageResource(R.drawable.ic_time)
                titleView.text = "阅读时间充足"
                val minutes = usageStats.totalReadingTime / (60 * 1000)
                messageView.text = "您已经阅读了${minutes}分钟，登录后可保存阅读进度和书签"
            }
            LoginPromptReason.BOOKS_READ_THRESHOLD -> {
                iconView.setImageResource(R.drawable.ic_book)
                titleView.text = "阅读量不错"
                messageView.text = "您已经阅读了${usageStats.booksRead}本书，登录后可获得个性化推荐"
            }
            else -> {
                iconView.setImageResource(R.drawable.ic_user_plus)
                titleView.text = "登录享受更多功能"
                messageView.text = "登录后可享受云端同步、个性化推荐等完整功能"
            }
        }
        
        // 显示使用统计
        val readingMinutes = usageStats.totalReadingTime / (60 * 1000)
        statsView.text = "已体验 ${usageStats.sessionCount} 次 · 阅读 ${readingMinutes} 分钟 · ${usageStats.booksRead} 本书"
        
        // 设置按钮点击事件
        loginButton.setOnClickListener {
            LogUtils.d("LoginPromptDialog", "User clicked login button")
            onLoginClickListener?.invoke()
            dismiss()
        }
        
        laterButton.setOnClickListener {
            LogUtils.d("LoginPromptDialog", "User clicked later button")
            dismiss()
        }
        */
    }
    
    override fun onDismiss(dialog: android.content.DialogInterface) {
        super.onDismiss(dialog)
        onDismissListener?.invoke()
    }
    
    /**
     * 设置登录按钮点击监听器
     */
    fun setOnLoginClickListener(listener: () -> Unit) {
        onLoginClickListener = listener
    }
    
    /**
     * 设置对话框关闭监听器
     */
    fun setOnDismissListener(listener: () -> Unit) {
        onDismissListener = listener
    }
}

/**
 * 登录引导管理器
 * 负责管理登录引导的显示逻辑
 */
class LoginPromptManager(private val context: Context) {
    
    /**
     * 显示登录引导对话框
     */
    fun showLoginPrompt(
        reason: LoginPromptReason,
        usageStats: GuestUsageStats,
        onLoginClick: () -> Unit,
        onDismiss: () -> Unit = {}
    ) {
        try {
            if (context is androidx.fragment.app.FragmentActivity) {
                val dialog = LoginPromptDialog.newInstance(reason, usageStats)
                dialog.setOnLoginClickListener(onLoginClick)
                dialog.setOnDismissListener(onDismiss)
                dialog.show(context.supportFragmentManager, "LoginPromptDialog")
                
                LogUtils.d("LoginPromptManager", "Showing login prompt dialog for reason: $reason")
            } else {
                // 如果不是FragmentActivity，使用Intent启动登录页面
                showLoginActivity(onLoginClick)
            }
        } catch (e: Exception) {
            LogUtils.e("LoginPromptManager", "Failed to show login prompt: ${e.message}")
            // 回退到直接调用登录
            onLoginClick()
        }
    }
    
    /**
     * 显示功能限制提示
     */
    fun showFeatureRestrictionPrompt(
        featureName: String,
        message: String,
        onLoginClick: () -> Unit
    ) {
        try {
            if (context is androidx.fragment.app.FragmentActivity) {
                val dialog = FeatureRestrictionDialog.newInstance(featureName, message)
                dialog.setOnLoginClickListener(onLoginClick)
                dialog.show(context.supportFragmentManager, "FeatureRestrictionDialog")
                
                LogUtils.d("LoginPromptManager", "Showing feature restriction dialog for: $featureName")
            } else {
                showLoginActivity(onLoginClick)
            }
        } catch (e: Exception) {
            LogUtils.e("LoginPromptManager", "Failed to show feature restriction prompt: ${e.message}")
            onLoginClick()
        }
    }
    
    /**
     * 启动登录Activity
     */
    private fun showLoginActivity(onLoginClick: () -> Unit) {
        try {
            // 这里应该启动实际的登录Activity
            // val intent = Intent(context, LoginActivity::class.java)
            // context.startActivity(intent)
            
            // 暂时直接调用回调
            onLoginClick()
        } catch (e: Exception) {
            LogUtils.e("LoginPromptManager", "Failed to start login activity: ${e.message}")
            onLoginClick()
        }
    }
}

/**
 * 功能限制对话框
 */
class FeatureRestrictionDialog : DialogFragment() {
    
    companion object {
        private const val ARG_FEATURE_NAME = "feature_name"
        private const val ARG_MESSAGE = "message"
        
        fun newInstance(featureName: String, message: String): FeatureRestrictionDialog {
            return FeatureRestrictionDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_FEATURE_NAME, featureName)
                    putString(ARG_MESSAGE, message)
                }
            }
        }
    }
    
    private var onLoginClickListener: (() -> Unit)? = null
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // TODO: 实际使用时需要创建对应的布局文件 dialog_feature_restriction.xml
        // return inflater.inflate(R.layout.dialog_feature_restriction, container, false)
        return null
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // TODO: 实际使用时需要创建对应的布局文件和资源
        /* val featureName = arguments?.getString(ARG_FEATURE_NAME) ?: ""
        val message = arguments?.getString(ARG_MESSAGE) ?: ""
        
        val titleView = view.findViewById<TextView>(R.id.tv_restriction_title)
        val messageView = view.findViewById<TextView>(R.id.tv_restriction_message)
        val loginButton = view.findViewById<Button>(R.id.btn_login_now)
        val cancelButton = view.findViewById<Button>(R.id.btn_cancel)
        
        titleView.text = "需要登录"
        messageView.text = message
        
        loginButton.setOnClickListener {
            onLoginClickListener?.invoke()
            dismiss()
        }
        
        cancelButton.setOnClickListener {
            dismiss()
        } */
    }
    
    fun setOnLoginClickListener(listener: () -> Unit) {
        onLoginClickListener = listener
    }
}