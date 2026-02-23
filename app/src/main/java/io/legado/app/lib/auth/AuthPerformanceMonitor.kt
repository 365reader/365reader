package io.legado.app.lib.auth

import io.legado.app.utils.LogUtils
import kotlin.system.measureTimeMillis

/**
 * 认证性能监控
 * 监控认证相关操作的性能，帮助优化用户体验
 */
object AuthPerformanceMonitor {

    private val performanceData = mutableMapOf<String, MutableList<Long>>()

    /**
     * 记录操作耗时
     */
    fun recordOperation(operation: String, duration: Long) {
        if (!performanceData.containsKey(operation)) {
            performanceData[operation] = mutableListOf()
        }
        performanceData[operation]?.add(duration)
        
        // 如果操作耗时超过阈值，记录警告
        when (operation) {
            "wechat_login" -> if (duration > 5000) {
                LogUtils.e("AuthPerformanceMonitor", "微信登录耗时过长: ${duration}ms")
            }
            "token_refresh" -> if (duration > 2000) {
                LogUtils.e("AuthPerformanceMonitor", "Token刷新耗时过长: ${duration}ms")
            }
            "user_state_init" -> if (duration > 1000) {
                LogUtils.e("AuthPerformanceMonitor", "用户状态初始化耗时过长: ${duration}ms")
            }
        }
    }

    /**
     * 测量操作耗时
     */
    suspend fun <T> measureOperation(operation: String, block: suspend () -> T): T {
        var result: T
        val duration = measureTimeMillis {
            result = block()
        }
        recordOperation(operation, duration)
        LogUtils.d("AuthPerformanceMonitor", "$operation 耗时: ${duration}ms")
        return result
    }

    /**
     * 获取操作的平均耗时
     */
    fun getAverageDuration(operation: String): Long {
        val durations = performanceData[operation] ?: return 0
        return if (durations.isEmpty()) 0 else durations.average().toLong()
    }

    /**
     * 获取操作的最大耗时
     */
    fun getMaxDuration(operation: String): Long {
        val durations = performanceData[operation] ?: return 0
        return durations.maxOrNull() ?: 0
    }

    /**
     * 获取操作的最小耗时
     */
    fun getMinDuration(operation: String): Long {
        val durations = performanceData[operation] ?: return 0
        return durations.minOrNull() ?: 0
    }

    /**
     * 获取性能报告
     */
    fun getPerformanceReport(): String {
        val report = StringBuilder()
        report.appendLine("=== 认证性能报告 ===")
        
        performanceData.forEach { (operation, durations) ->
            if (durations.isNotEmpty()) {
                report.appendLine("操作: $operation")
                report.appendLine("  次数: ${durations.size}")
                report.appendLine("  平均: ${durations.average().toLong()}ms")
                report.appendLine("  最小: ${durations.minOrNull()}ms")
                report.appendLine("  最大: ${durations.maxOrNull()}ms")
            }
        }
        
        return report.toString()
    }

    /**
     * 清除性能数据
     */
    fun clear() {
        performanceData.clear()
    }

    /**
     * 打印性能报告
     */
    fun printReport() {
        LogUtils.d("AuthPerformanceMonitor", getPerformanceReport())
    }
}
