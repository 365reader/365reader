package io.legado.app.ad.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.FragmentManager
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.databinding.DialogReadingReminderBinding
import io.legado.app.utils.setLayout
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 阅读提醒对话框
 * 
 * 当用户累计阅读时间达到设定阈值时显示此对话框，
 * 提醒用户休息并提供观看广告延长阅读时间的选项。
 * 
 * 功能：
 * 1. 显示阅读提醒消息
 * 2. 显示当前累计阅读时间
 * 3. 提供"观看广告"按钮 - 观看激励视频延长提醒时间
 * 4. 提供"关闭"按钮 - 关闭对话框并重置计时器
 */
class ReadingReminderDialog : BaseDialogFragment(R.layout.dialog_reading_reminder) {

    companion object {
        const val TAG = "ReadingReminderDialog"
        
        private const val KEY_READING_TIME = "reading_time"

        /**
         * 显示阅读提醒对话框
         * 
         * @param fragmentManager Fragment管理器
         * @param readingTimeMillis 累计阅读时间（毫秒）
         * @param callback 回调接口
         */
        fun show(
            fragmentManager: FragmentManager,
            readingTimeMillis: Long,
            callback: Callback
        ) {
            ReadingReminderDialog().apply {
                arguments = Bundle().apply {
                    putLong(KEY_READING_TIME, readingTimeMillis)
                }
                this.callback = callback
            }.show(fragmentManager, TAG)
        }
    }

    private var callback: Callback? = null
    private val binding by viewBinding(DialogReadingReminderBinding::bind)
    
    private var readingTimeMillis: Long = 0L

    override fun onStart() {
        super.onStart()
        // 设置对话框宽度为屏幕宽度的85%
        val width = (resources.displayMetrics.widthPixels * 0.85).toInt()
        setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        // 设置透明背景，让CardView的圆角显示出来
        dialog?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        // 允许点击外部关闭对话框
        dialog?.setCanceledOnTouchOutside(true)
        dialog?.setCancelable(true)
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        // 获取传入的阅读时间
        readingTimeMillis = arguments?.getLong(KEY_READING_TIME, 0L) ?: 0L
        
        // 设置关闭按钮点击事件
        binding.ivClose.setOnClickListener {
            callback?.onClose()
            dismissAllowingStateLoss()
        }
        
        // 显示阅读时间
        updateReadingTimeDisplay()
        
        // 设置"休息一下"按钮点击事件（观看广告）
        binding.tvWatchAd.setOnClickListener {
            callback?.onWatchAd()
            // 不立即关闭对话框，等待广告加载和播放
        }
    }
    
    /**
     * 更新阅读时间显示
     */
    private fun updateReadingTimeDisplay() {
        val timeText = formatReadingTime(readingTimeMillis)
        binding.tvReadingTime.text = getString(R.string.reading_time_format, timeText)
    }
    
    /**
     * 格式化阅读时间
     * 将毫秒转换为可读的时间格式
     * 
     * @param timeMillis 时间（毫秒）
     * @return 格式化后的时间字符串
     */
    private fun formatReadingTime(timeMillis: Long): String {
        val seconds = timeMillis / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        
        return when {
            hours > 0 -> {
                val remainingMinutes = minutes % 60
                if (remainingMinutes > 0) {
                    getString(R.string.time_format_hours_minutes, hours, remainingMinutes)
                } else {
                    getString(R.string.time_format_hours, hours)
                }
            }
            minutes > 0 -> {
                val remainingSeconds = seconds % 60
                if (remainingSeconds > 0) {
                    getString(R.string.time_format_minutes_seconds, minutes, remainingSeconds)
                } else {
                    getString(R.string.time_format_minutes, minutes)
                }
            }
            else -> getString(R.string.time_format_seconds, seconds)
        }
    }
    
    /**
     * 广告加载失败时调用
     * 显示错误提示并允许用户重试或关闭
     */
    fun onAdLoadFailed(errorMsg: String) {
        // 可以在这里显示错误提示
        // 暂时简单处理，保持对话框打开
    }
    
    /**
     * 广告播放完成时调用
     * 关闭对话框
     */
    fun onAdCompleted() {
        dismissAllowingStateLoss()
    }

    override fun onDestroy() {
        super.onDestroy()
        callback = null
    }

    /**
     * 回调接口
     */
    interface Callback {
        /**
         * 用户点击"关闭"按钮
         */
        fun onClose()
        
        /**
         * 用户点击"观看广告"按钮
         */
        fun onWatchAd()
    }
}
