package io.legado.app.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.cardview.widget.CardView
import io.legado.app.R
import io.legado.app.network.dto.VipMemberInfo
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 会员状态组件
 * 用于展示用户的会员信息，包括会员图标、过期时间、剩余天数等
 */
class VipMemberStatusView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : CardView(context, attrs, defStyleAttr) {

    private val ivVipIcon: ImageView
    private val tvVipStatus: TextView
    private val tvVipLevel: TextView
    private val tvVipExpireTime: TextView
    private val tvVipRemainingDays: TextView
    private val tvNonVipTip: TextView
    private val btnVipAction: Button

    private var onActionButtonClickListener: (() -> Unit)? = null

    init {
        // 加载布局
        LayoutInflater.from(context).inflate(R.layout.view_vip_member_info, this, true)

        // 初始化视图组件
        ivVipIcon = findViewById(R.id.iv_vip_icon)
        tvVipStatus = findViewById(R.id.tv_vip_status)
        tvVipLevel = findViewById(R.id.tv_vip_level)
        tvVipExpireTime = findViewById(R.id.tv_vip_expire_time)
        tvVipRemainingDays = findViewById(R.id.tv_vip_remaining_days)
        tvNonVipTip = findViewById(R.id.tv_non_vip_tip)
        btnVipAction = findViewById(R.id.btn_vip_action)

        // 设置按钮点击事件
        btnVipAction.setOnClickListener {
            onActionButtonClickListener?.invoke()
        }

        // 设置默认状态
        showNonMemberStatus()
    }

    /**
     * 设置会员信息
     */
    fun setMemberInfo(memberInfo: VipMemberInfo) {
        if (memberInfo.isVip && memberInfo.isValid()) {
            showMemberStatus(memberInfo)
        } else {
            showNonMemberStatus()
        }
    }

    /**
     * 显示会员状态
     */
    private fun showMemberStatus(memberInfo: VipMemberInfo) {
        // 显示会员图标和状态
        ivVipIcon.visibility = View.VISIBLE
        tvVipStatus.text = context.getString(R.string.vip_member)

        // 显示会员等级
        tvVipLevel.visibility = View.VISIBLE
        tvVipLevel.text = memberInfo.memberLevel ?: context.getString(R.string.vip_level_premium)

        // 显示过期时间
        if (memberInfo.expireTime != null) {
            tvVipExpireTime.visibility = View.VISIBLE
            tvVipExpireTime.text = context.getString(
                R.string.vip_expire_time_placeholder,
                formatExpireTime(memberInfo.expireTime)
            )
        } else {
            tvVipExpireTime.visibility = View.GONE
        }

        // 显示剩余天数
        if (memberInfo.remainingDays != null && memberInfo.remainingDays > 0) {
            tvVipRemainingDays.visibility = View.VISIBLE
            tvVipRemainingDays.text = context.getString(
                R.string.vip_remaining_days_placeholder,
                memberInfo.remainingDays
            )

            // 如果即将过期，显示警告颜色
            if (memberInfo.isExpiringSoon()) {
                tvVipRemainingDays.setTextColor(
                    context.resources.getColor(android.R.color.holo_orange_dark, null)
                )
            } else {
                tvVipRemainingDays.setTextColor(
                    context.resources.getColor(android.R.attr.textColorSecondary, null)
                )
            }
        } else {
            tvVipRemainingDays.visibility = View.GONE
        }

        // 隐藏非会员提示
        tvNonVipTip.visibility = View.GONE

        // 设置按钮为续费
        btnVipAction.text = context.getString(R.string.renew_vip_membership)
    }

    /**
     * 显示非会员状态
     */
    private fun showNonMemberStatus() {
        // 显示非会员图标和状态
        ivVipIcon.visibility = View.VISIBLE
        tvVipStatus.text = context.getString(R.string.non_member)

        // 隐藏会员等级
        tvVipLevel.visibility = View.GONE

        // 隐藏过期时间和剩余天数
        tvVipExpireTime.visibility = View.GONE
        tvVipRemainingDays.visibility = View.GONE

        // 显示非会员提示
        tvNonVipTip.visibility = View.VISIBLE
        tvNonVipTip.text = context.getString(R.string.non_vip_tip)

        // 设置按钮为开通会员
        btnVipAction.text = context.getString(R.string.open_vip_membership)
    }

    /**
     * 显示加载状态
     */
    fun showLoadingStatus() {
        tvVipStatus.text = context.getString(R.string.loading_vip_status)
        tvVipLevel.visibility = View.GONE
        tvVipExpireTime.visibility = View.GONE
        tvVipRemainingDays.visibility = View.GONE
        tvNonVipTip.visibility = View.GONE
        btnVipAction.isEnabled = false
    }

    /**
     * 显示错误状态
     */
    fun showErrorStatus(errorMessage: String) {
        tvVipStatus.text = context.getString(R.string.non_member)
        tvVipLevel.visibility = View.GONE
        tvVipExpireTime.visibility = View.GONE
        tvVipRemainingDays.visibility = View.GONE
        tvNonVipTip.visibility = View.VISIBLE
        tvNonVipTip.text = errorMessage
        btnVipAction.text = context.getString(R.string.open_vip_membership)
        btnVipAction.isEnabled = true
    }

    /**
     * 格式化过期时间
     */
    private fun formatExpireTime(expireTime: String): String {
        return try {
            val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
            val outputFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val date = inputFormat.parse(expireTime)
            date?.let { outputFormat.format(it) } ?: expireTime
        } catch (e: Exception) {
            expireTime
        }
    }

    /**
     * 设置操作按钮点击监听器
     */
    fun setOnActionButtonClickListener(listener: () -> Unit) {
        onActionButtonClickListener = listener
    }

    /**
     * 获取会员图标视图（用于自定义）
     */
    fun getVipIconView(): ImageView = ivVipIcon

    /**
     * 获取会员状态文本视图（用于自定义）
     */
    fun getVipStatusTextView(): TextView = tvVipStatus

    /**
     * 获取操作按钮（用于自定义）
     */
    fun getActionButton(): Button = btnVipAction
}
