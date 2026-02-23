package io.legado.app.ad

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import androidx.core.content.edit
import io.legado.app.constant.AppLog
import io.legado.app.network.NetworkClient
import io.legado.app.network.dto.ReportReadingRequest
import io.legado.app.utils.printOnDebug
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 阅读计时器
 * 追踪用户阅读时长，触发阅读提醒
 * 
 * 功能：
 * 1. 计时启动/暂停/恢复 - 管理计时器状态
 * 2. 累计时间计算 - 准确追踪阅读时长
 * 3. 提醒阈值检查 - 判断是否应该显示提醒
 * 4. 延长时间处理 - 观看广告后延长提醒时间
 * 5. 持久化存储 - 跨会话保存和恢复计时数据
 */
@Keep
object ReadingTimer {
    
    private const val TAG = "ReadingTimer"
    
    // SharedPreferences 配置
    private const val PREFS_NAME = "reading_timer"
    private const val KEY_ACCUMULATED_TIME = "accumulated_time"
    private const val KEY_LAST_REMINDER_TIME = "last_reminder_time"
    private const val KEY_EXTENSION_COUNT = "extension_count"
    
    // 计时器状态
    @Volatile
    private var accumulatedTime: Long = 0L  // 累计阅读时间（毫秒）
    
    @Volatile
    private var startTime: Long = 0L        // 本次开始时间（毫秒）
    
    @Volatile
    private var isRunning = false           // 是否正在运行
    
    @Volatile
    private var lastReminderTime: Long = 0L // 上次提醒时间（毫秒）
    
    @Volatile
    private var extensionCount: Int = 0     // 延长次数
    
    // 配置参数（从 AdConfig 获取）
    @Volatile
    private var reminderThreshold: Long = 2 * 60 * 60 * 1000L  // 提醒阈值（默认2小时）
    
    @Volatile
    private var extensionTime: Long = 60 * 60 * 1000L          // 延长时间（默认1小时）
    
    // SharedPreferences
    private var prefs: SharedPreferences? = null
    
    // 协程作用域
    private val scope = CoroutineScope(Dispatchers.Default)
    
    // 自动保存任务
    private var autoSaveJob: Job? = null
    
    /**
     * 初始化计时器
     * 
     * @param context 应用上下文
     */
    @Synchronized
    fun init(context: Context) {
        try {
            if (prefs == null) {
                prefs = context.applicationContext.getSharedPreferences(
                    PREFS_NAME,
                    Context.MODE_PRIVATE
                )
                restore()
                AppLog.put("$TAG: 计时器初始化成功")
            }
        } catch (e: Exception) {
            AppLog.put("$TAG: 计时器初始化失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 开始计时
     * 如果计时器已经在运行，则不做任何操作
     */
    @Synchronized
    fun start() {
        try {
            if (isRunning) {
                AppLog.put("$TAG: 计时器已在运行，跳过启动")
                return
            }
            
            startTime = System.currentTimeMillis()
            isRunning = true
            
            // 启动自动保存任务（每分钟保存一次）
            startAutoSave()
            
            AppLog.put("$TAG: 计时器已启动 - 累计时间: ${formatTime(accumulatedTime)}")
        } catch (e: Exception) {
            AppLog.put("$TAG: 启动计时器失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 暂停计时
     * 保存当前累计时间，停止计时
     */
    @Synchronized
    fun pause() {
        try {
            if (!isRunning) {
                AppLog.put("$TAG: 计时器未运行，跳过暂停")
                return
            }
            
            // 计算本次阅读时长并累加
            val currentTime = System.currentTimeMillis()
            val sessionTime = currentTime - startTime
            accumulatedTime += sessionTime
            
            isRunning = false
            startTime = 0L
            
            // 停止自动保存任务
            stopAutoSave()
            
            // 立即保存
            save()
            
            // 上报阅读时长到服务器
            reportToServer(sessionTime / 1000)
            
            AppLog.put("$TAG: 计时器已暂停 - 本次时长: ${formatTime(sessionTime)}, 累计时间: ${formatTime(accumulatedTime)}")
        } catch (e: Exception) {
            AppLog.put("$TAG: 暂停计时器失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 恢复计时
     * 从暂停状态恢复计时
     */
    @Synchronized
    fun resume() {
        try {
            if (isRunning) {
                AppLog.put("$TAG: 计时器已在运行，跳过恢复")
                return
            }
            
            start()
            AppLog.put("$TAG: 计时器已恢复")
        } catch (e: Exception) {
            AppLog.put("$TAG: 恢复计时器失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 检查是否应该显示提醒
     * 
     * @return true 表示应该显示提醒，false 表示不应该显示
     */
    @Synchronized
    fun shouldShowReminder(): Boolean {
        try {
            // 计算当前总阅读时间
            val currentTotalTime = getCurrentTotalTime()
            
            // 直接使用基础阈值，每隔阈值时间就弹出一次提醒
            val shouldShow = currentTotalTime >= reminderThreshold
            
            if (shouldShow) {
                AppLog.put("$TAG: 达到提醒阈值 - 总时长: ${formatTime(currentTotalTime)}, 阈值: ${formatTime(reminderThreshold)}")
            }
            
            return shouldShow
        } catch (e: Exception) {
            AppLog.put("$TAG: 检查提醒失败: ${e.message}", e)
            e.printOnDebug()
            return false
        }
    }
    
    /**
     * 延长提醒时间
     * 用户观看广告后调用，重置累计时间，开始新的计时周期
     */
    @Synchronized
    fun extendReminderTime() {
        try {
            extensionCount++
            lastReminderTime = System.currentTimeMillis()
            
            // 重置累计时间，开始新的计时周期
            accumulatedTime = 0L
            if (isRunning) {
                startTime = System.currentTimeMillis()
            }
            
            // 保存状态
            save()
            
            AppLog.put("$TAG: 用户观看广告，累计时间已重置 - 延长次数: $extensionCount, 下次提醒阈值: ${formatTime(reminderThreshold)}")
        } catch (e: Exception) {
            AppLog.put("$TAG: 延长提醒时间失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 重置累计时间
     * 只重置累计阅读时间，保留延长次数等统计数据
     * 用于用户关闭提醒弹框或观看广告后开始新的计时周期
     */
    @Synchronized
    fun resetAccumulatedTime() {
        try {
            accumulatedTime = 0L
            if (isRunning) {
                startTime = System.currentTimeMillis()
            }
            
            // 保存状态
            save()
            
            AppLog.put("$TAG: 累计时间已重置，开始新的计时周期")
        } catch (e: Exception) {
            AppLog.put("$TAG: 重置累计时间失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 重置计时器
     * 清除所有计时数据，重新开始
     */
    @Synchronized
    fun reset() {
        try {
            accumulatedTime = 0L
            startTime = 0L
            isRunning = false
            lastReminderTime = 0L
            extensionCount = 0
            
            // 停止自动保存
            stopAutoSave()
            
            // 清除持久化数据
            prefs?.edit {
                clear()
            }
            
            AppLog.put("$TAG: 计时器已重置")
        } catch (e: Exception) {
            AppLog.put("$TAG: 重置计时器失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 设置提醒阈值
     * 
     * @param thresholdMinutes 提醒阈值（分钟）
     */
    @Synchronized
    fun setReminderThreshold(thresholdMinutes: Int) {
        try {
            if (thresholdMinutes <= 0) {
                AppLog.put("$TAG: 无效的提醒阈值: $thresholdMinutes")
                return
            }
            
            reminderThreshold = thresholdMinutes * 60 * 1000L
            AppLog.put("$TAG: 提醒阈值已设置为: ${thresholdMinutes}分钟")
        } catch (e: Exception) {
            AppLog.put("$TAG: 设置提醒阈值失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 设置延长时间
     * 
     * @param extensionMinutes 延长时间（分钟）
     */
    @Synchronized
    fun setExtensionTime(extensionMinutes: Int) {
        try {
            if (extensionMinutes <= 0) {
                AppLog.put("$TAG: 无效的延长时间: $extensionMinutes")
                return
            }
            
            extensionTime = extensionMinutes * 60 * 1000L
            AppLog.put("$TAG: 延长时间已设置为: ${extensionMinutes}分钟")
        } catch (e: Exception) {
            AppLog.put("$TAG: 设置延长时间失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 获取累计阅读时间
     * 
     * @return 累计阅读时间（毫秒）
     */
    @Synchronized
    fun getAccumulatedTime(): Long {
        return accumulatedTime
    }
    
    /**
     * 获取当前总阅读时间（包括本次会话）
     * 
     * @return 当前总阅读时间（毫秒）
     */
    @Synchronized
    fun getCurrentTotalTime(): Long {
        return if (isRunning) {
            val currentTime = System.currentTimeMillis()
            val sessionTime = currentTime - startTime
            accumulatedTime + sessionTime
        } else {
            accumulatedTime
        }
    }
    
    /**
     * 获取提醒阈值
     * 
     * @return 提醒阈值（毫秒）
     */
    fun getReminderThreshold(): Long {
        return reminderThreshold
    }
    
    /**
     * 获取延长时间
     * 
     * @return 延长时间（毫秒）
     */
    fun getExtensionTime(): Long {
        return extensionTime
    }
    
    /**
     * 获取延长次数
     * 
     * @return 延长次数
     */
    fun getExtensionCount(): Int {
        return extensionCount
    }
    
    /**
     * 检查计时器是否正在运行
     * 
     * @return true 表示正在运行，false 表示未运行
     */
    fun isRunning(): Boolean {
        return isRunning
    }
    
    /**
     * 持久化计时数据
     * 保存到 SharedPreferences
     */
    @Synchronized
    fun save() {
        try {
            prefs?.edit {
                putLong(KEY_ACCUMULATED_TIME, accumulatedTime)
                putLong(KEY_LAST_REMINDER_TIME, lastReminderTime)
                putInt(KEY_EXTENSION_COUNT, extensionCount)
            }
            
            AppLog.put("$TAG: 计时数据已保存 - 累计时间: ${formatTime(accumulatedTime)}")
        } catch (e: Exception) {
            AppLog.put("$TAG: 保存计时数据失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 恢复计时数据
     * 从 SharedPreferences 恢复
     */
    @Synchronized
    fun restore() {
        try {
            val p = prefs ?: return
            
            accumulatedTime = p.getLong(KEY_ACCUMULATED_TIME, 0L)
            lastReminderTime = p.getLong(KEY_LAST_REMINDER_TIME, 0L)
            extensionCount = p.getInt(KEY_EXTENSION_COUNT, 0)
            
            AppLog.put("$TAG: 计时数据已恢复 - 累计时间: ${formatTime(accumulatedTime)}, 延长次数: $extensionCount")
        } catch (e: Exception) {
            AppLog.put("$TAG: 恢复计时数据失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
    
    /**
     * 启动自动保存任务
     * 每分钟自动保存一次
     */
    private fun startAutoSave() {
        stopAutoSave()
        
        autoSaveJob = scope.launch {
            while (isActive && isRunning) {
                delay(60 * 1000L) // 每分钟保存一次
                if (isRunning) {
                    save()
                }
            }
        }
    }
    
    /**
     * 停止自动保存任务
     */
    private fun stopAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = null
    }

    /**
     * 上报阅读时长到服务器
     * @param durationSeconds 本次阅读时长（秒）
     */
    private fun reportToServer(durationSeconds: Long) {
        if (durationSeconds <= 0) return
        scope.launch {
            try {
                val client = NetworkClient.getInstance()
                if (!client.isInitialized()) return@launch
                val response = client.getUserApi().reportReading(ReportReadingRequest(durationSeconds))
                if (response.isSuccessful) {
                    AppLog.put("$TAG: 阅读时长上报成功 - ${durationSeconds}秒")
                } else {
                    AppLog.put("$TAG: 阅读时长上报失败 - ${response.code()}")
                }
            } catch (e: Exception) {
                AppLog.put("$TAG: 阅读时长上报异常: ${e.message}")
            }
        }
    }
    
    /**
     * 格式化时间
     * 将毫秒转换为可读的时间格式
     * 
     * @param timeMillis 时间（毫秒）
     * @return 格式化后的时间字符串
     */
    private fun formatTime(timeMillis: Long): String {
        val seconds = timeMillis / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        
        return when {
            hours > 0 -> "${hours}小时${minutes % 60}分钟"
            minutes > 0 -> "${minutes}分钟${seconds % 60}秒"
            else -> "${seconds}秒"
        }
    }
    
    /**
     * 销毁计时器
     * 释放所有资源
     */
    @Synchronized
    fun destroy() {
        try {
            if (isRunning) {
                pause()
            }
            
            stopAutoSave()
            prefs = null
            
            AppLog.put("$TAG: 计时器已销毁")
        } catch (e: Exception) {
            AppLog.put("$TAG: 销毁计时器失败: ${e.message}", e)
            e.printOnDebug()
        }
    }
}
