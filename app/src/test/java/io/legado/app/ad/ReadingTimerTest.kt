package io.legado.app.ad

import android.content.Context
import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.*

/**
 * ReadingTimer 基础功能测试
 * 测试阅读计时器的核心功能
 */
class ReadingTimerTest {

    private lateinit var mockContext: Context
    private lateinit var mockPrefs: SharedPreferences
    private lateinit var mockEditor: SharedPreferences.Editor

    @Before
    fun setup() {
        mockContext = mock(Context::class.java)
        mockPrefs = mock(SharedPreferences::class.java)
        mockEditor = mock(SharedPreferences.Editor::class.java)

        // 模拟 SharedPreferences
        `when`(mockContext.applicationContext).thenReturn(mockContext)
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs)
        `when`(mockPrefs.edit()).thenReturn(mockEditor)
        `when`(mockEditor.putLong(anyString(), anyLong())).thenReturn(mockEditor)
        `when`(mockEditor.putInt(anyString(), anyInt())).thenReturn(mockEditor)
        `when`(mockEditor.remove(anyString())).thenReturn(mockEditor)
        `when`(mockEditor.clear()).thenReturn(mockEditor)

        // 重置 ReadingTimer 状态
        ReadingTimer.destroy()
        ReadingTimer.init(mockContext)
    }

    @After
    fun tearDown() {
        ReadingTimer.destroy()
    }

    /**
     * 测试：初始化后计时器未运行
     */
    @Test
    fun testInitialState() {
        assertFalse("初始状态计时器不应该运行", ReadingTimer.isRunning())
        assertEquals("初始累计时间应该为 0", 0L, ReadingTimer.getAccumulatedTime())
    }

    /**
     * 测试：启动计时器
     */
    @Test
    fun testStart() {
        ReadingTimer.start()

        assertTrue("启动后计时器应该运行", ReadingTimer.isRunning())
    }

    /**
     * 测试：重复启动应该被跳过
     */
    @Test
    fun testDuplicateStart() {
        ReadingTimer.start()
        val firstStartTime = System.currentTimeMillis()
        
        Thread.sleep(100)
        
        ReadingTimer.start()  // 重复启动

        assertTrue("计时器应该仍在运行", ReadingTimer.isRunning())
    }

    /**
     * 测试：暂停计时器
     */
    @Test
    fun testPause() {
        ReadingTimer.start()
        Thread.sleep(100)  // 运行一段时间
        
        ReadingTimer.pause()

        assertFalse("暂停后计时器不应该运行", ReadingTimer.isRunning())
        assertTrue("暂停后应该有累计时间", ReadingTimer.getAccumulatedTime() > 0)
    }

    /**
     * 测试：暂停未运行的计时器应该被跳过
     */
    @Test
    fun testPauseWhenNotRunning() {
        assertFalse("初始状态计时器不应该运行", ReadingTimer.isRunning())
        
        ReadingTimer.pause()

        assertFalse("暂停后计时器仍不应该运行", ReadingTimer.isRunning())
        assertEquals("累计时间应该为 0", 0L, ReadingTimer.getAccumulatedTime())
    }

    /**
     * 测试：恢复计时器
     */
    @Test
    fun testResume() {
        ReadingTimer.start()
        Thread.sleep(100)
        ReadingTimer.pause()

        val accumulatedBeforeResume = ReadingTimer.getAccumulatedTime()
        
        ReadingTimer.resume()

        assertTrue("恢复后计时器应该运行", ReadingTimer.isRunning())
        assertEquals("恢复后累计时间应该保持", accumulatedBeforeResume, ReadingTimer.getAccumulatedTime())
    }

    /**
     * 测试：累计时间计算
     */
    @Test
    fun testAccumulatedTime() {
        ReadingTimer.start()
        Thread.sleep(200)  // 运行 200ms
        ReadingTimer.pause()

        val accumulated = ReadingTimer.getAccumulatedTime()
        assertTrue("累计时间应该大于 0", accumulated > 0)
        assertTrue("累计时间应该接近 200ms", accumulated >= 150 && accumulated <= 300)
    }

    /**
     * 测试：多次启动暂停累计时间
     */
    @Test
    fun testMultipleStartPauseCycles() {
        // 第一次
        ReadingTimer.start()
        Thread.sleep(100)
        ReadingTimer.pause()
        val time1 = ReadingTimer.getAccumulatedTime()

        // 第二次
        ReadingTimer.start()
        Thread.sleep(100)
        ReadingTimer.pause()
        val time2 = ReadingTimer.getAccumulatedTime()

        assertTrue("第二次累计时间应该大于第一次", time2 > time1)
        assertTrue("累计时间应该接近 200ms", time2 >= 150 && time2 <= 300)
    }

    /**
     * 测试：getCurrentTotalTime 在运行时包含当前会话时间
     */
    @Test
    fun testGetCurrentTotalTime() {
        ReadingTimer.start()
        Thread.sleep(100)

        val totalTime = ReadingTimer.getCurrentTotalTime()
        val accumulatedTime = ReadingTimer.getAccumulatedTime()

        assertTrue("总时间应该大于累计时间", totalTime >= accumulatedTime)
    }

    /**
     * 测试：设置提醒阈值
     */
    @Test
    fun testSetReminderThreshold() {
        val thresholdMinutes = 90
        ReadingTimer.setReminderThreshold(thresholdMinutes)

        val expectedThreshold = thresholdMinutes * 60 * 1000L
        assertEquals("提醒阈值应该匹配", expectedThreshold, ReadingTimer.getReminderThreshold())
    }

    /**
     * 测试：设置无效的提醒阈值应该被忽略
     */
    @Test
    fun testSetInvalidReminderThreshold() {
        val originalThreshold = ReadingTimer.getReminderThreshold()
        
        ReadingTimer.setReminderThreshold(-10)

        assertEquals("无效阈值应该被忽略", originalThreshold, ReadingTimer.getReminderThreshold())
    }

    /**
     * 测试：设置延长时间
     */
    @Test
    fun testSetExtensionTime() {
        val extensionMinutes = 30
        ReadingTimer.setExtensionTime(extensionMinutes)

        val expectedExtension = extensionMinutes * 60 * 1000L
        assertEquals("延长时间应该匹配", expectedExtension, ReadingTimer.getExtensionTime())
    }

    /**
     * 测试：设置无效的延长时间应该被忽略
     */
    @Test
    fun testSetInvalidExtensionTime() {
        val originalExtension = ReadingTimer.getExtensionTime()
        
        ReadingTimer.setExtensionTime(0)

        assertEquals("无效延长时间应该被忽略", originalExtension, ReadingTimer.getExtensionTime())
    }

    /**
     * 测试：shouldShowReminder - 未达到阈值
     */
    @Test
    fun testShouldShowReminder_BelowThreshold() {
        ReadingTimer.setReminderThreshold(120)  // 120 分钟
        ReadingTimer.start()
        Thread.sleep(100)  // 只运行 100ms
        ReadingTimer.pause()

        assertFalse("未达到阈值时不应该显示提醒", ReadingTimer.shouldShowReminder())
    }

    /**
     * 测试：shouldShowReminder - 达到阈值
     */
    @Test
    fun testShouldShowReminder_ReachedThreshold() {
        ReadingTimer.setReminderThreshold(0)  // 设置为 0 分钟，立即触发
        ReadingTimer.start()
        Thread.sleep(100)
        ReadingTimer.pause()

        assertTrue("达到阈值时应该显示提醒", ReadingTimer.shouldShowReminder())
    }

    /**
     * 测试：延长提醒时间
     */
    @Test
    fun testExtendReminderTime() {
        ReadingTimer.setReminderThreshold(60)   // 60 分钟
        ReadingTimer.setExtensionTime(30)       // 延长 30 分钟

        val initialExtensionCount = ReadingTimer.getExtensionCount()
        
        ReadingTimer.extendReminderTime()

        assertEquals("延长次数应该增加", initialExtensionCount + 1, ReadingTimer.getExtensionCount())
    }

    /**
     * 测试：延长提醒时间后阈值增加
     */
    @Test
    fun testExtendReminderTime_ThresholdIncrease() {
        ReadingTimer.setReminderThreshold(1)    // 1 分钟 = 60000ms
        ReadingTimer.setExtensionTime(1)        // 延长 1 分钟 = 60000ms

        // 运行超过 1 分钟
        ReadingTimer.start()
        Thread.sleep(100)
        ReadingTimer.pause()

        // 第一次应该显示提醒（因为阈值很小）
        val shouldShowBefore = ReadingTimer.shouldShowReminder()

        // 延长时间
        ReadingTimer.extendReminderTime()

        // 延长后，新阈值 = 60000 + 60000 = 120000ms
        // 当前累计时间只有约 100ms，不应该显示提醒
        val shouldShowAfter = ReadingTimer.shouldShowReminder()

        assertFalse("延长后不应该立即显示提醒", shouldShowAfter)
    }

    /**
     * 测试：重置计时器
     */
    @Test
    fun testReset() {
        ReadingTimer.start()
        Thread.sleep(100)
        ReadingTimer.pause()
        ReadingTimer.extendReminderTime()

        ReadingTimer.reset()

        assertEquals("重置后累计时间应该为 0", 0L, ReadingTimer.getAccumulatedTime())
        assertEquals("重置后延长次数应该为 0", 0, ReadingTimer.getExtensionCount())
        assertFalse("重置后计时器不应该运行", ReadingTimer.isRunning())
    }

    /**
     * 测试：保存和恢复计时数据
     */
    @Test
    fun testSaveAndRestore() {
        // 模拟保存的数据
        val savedAccumulatedTime = 3600000L  // 1 小时
        val savedExtensionCount = 2

        `when`(mockPrefs.getLong("accumulated_time", 0L)).thenReturn(savedAccumulatedTime)
        `when`(mockPrefs.getInt("extension_count", 0)).thenReturn(savedExtensionCount)
        `when`(mockPrefs.getLong("last_reminder_time", 0L)).thenReturn(0L)

        ReadingTimer.restore()

        assertEquals("恢复后累计时间应该匹配", savedAccumulatedTime, ReadingTimer.getAccumulatedTime())
        assertEquals("恢复后延长次数应该匹配", savedExtensionCount, ReadingTimer.getExtensionCount())
    }

    /**
     * 测试：销毁计时器
     */
    @Test
    fun testDestroy() {
        ReadingTimer.start()
        Thread.sleep(100)

        ReadingTimer.destroy()

        assertFalse("销毁后计时器不应该运行", ReadingTimer.isRunning())
    }

    /**
     * 测试：销毁运行中的计时器会先暂停
     */
    @Test
    fun testDestroyWhileRunning() {
        ReadingTimer.start()
        Thread.sleep(100)

        assertTrue("销毁前计时器应该运行", ReadingTimer.isRunning())

        ReadingTimer.destroy()

        assertFalse("销毁后计时器不应该运行", ReadingTimer.isRunning())
    }
}
