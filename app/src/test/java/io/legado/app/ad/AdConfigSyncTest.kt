package io.legado.app.ad

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import io.legado.app.ad.sync.AdConfigSync
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.*

/**
 * AdConfigSync 配置同步测试
 * 测试广告配置同步机制
 */
class AdConfigSyncTest {

    private lateinit var mockContext: Context
    private lateinit var mockPrefs: SharedPreferences
    private lateinit var mockEditor: SharedPreferences.Editor
    private val gson = Gson()

    @Before
    fun setup() {
        mockContext = mock(Context::class.java)
        mockPrefs = mock(SharedPreferences::class.java)
        mockEditor = mock(SharedPreferences.Editor::class.java)

        // 模拟 SharedPreferences
        `when`(mockContext.applicationContext).thenReturn(mockContext)
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs)
        `when`(mockPrefs.edit()).thenReturn(mockEditor)
        `when`(mockEditor.putString(anyString(), anyString())).thenReturn(mockEditor)
        `when`(mockEditor.putLong(anyString(), anyLong())).thenReturn(mockEditor)
        `when`(mockEditor.remove(anyString())).thenReturn(mockEditor)
        `when`(mockEditor.clear()).thenReturn(mockEditor)
    }

    @After
    fun tearDown() {
        AdConfigSync.stop()
        AdConfigSync.clearCache()
    }

    /**
     * 测试：缓存配置的保存和加载
     */
    @Test
    fun testCacheConfigSaveAndLoad() {
        val testConfig = AdConfig(
            adProvider = "pangle",
            appId = "test_app_id",
            reminderThreshold = 150,
            rewardExtension = 45
        )

        val configJson = gson.toJson(testConfig)
        
        // 模拟保存
        `when`(mockPrefs.getString("ad_config_json", null)).thenReturn(configJson)

        // 这里我们无法直接测试 AdConfigSync 的私有方法
        // 但我们可以验证配置的序列化和反序列化
        val deserializedConfig = gson.fromJson(configJson, AdConfig::class.java)

        assertNotNull("反序列化的配置不应该为空", deserializedConfig)
        assertEquals("adProvider 应该匹配", testConfig.adProvider, deserializedConfig.adProvider)
        assertEquals("appId 应该匹配", testConfig.appId, deserializedConfig.appId)
        assertEquals("reminderThreshold 应该匹配", testConfig.reminderThreshold, deserializedConfig.reminderThreshold)
        assertEquals("rewardExtension 应该匹配", testConfig.rewardExtension, deserializedConfig.rewardExtension)
    }

    /**
     * 测试：配置的 JSON 序列化
     */
    @Test
    fun testConfigSerialization() {
        val config = AdConfig(
            adProvider = "gdt",
            appId = "gdt_app_id",
            splashAdId = "splash_123",
            interstitialAdId = "interstitial_456",
            bannerAdId = "banner_789",
            rewardAdId = "reward_012",
            splashEnabled = true,
            chapterEndEnabled = false,
            bannerEnabled = true,
            reminderEnabled = true,
            reminderThreshold = 90,
            rewardExtension = 30,
            splashSkipSeconds = 3,
            configRefreshInterval = 45
        )

        val json = gson.toJson(config)
        assertNotNull("JSON 不应该为空", json)
        assertTrue("JSON 应该包含 adProvider", json.contains("gdt"))
        assertTrue("JSON 应该包含 appId", json.contains("gdt_app_id"))

        val deserializedConfig = gson.fromJson(json, AdConfig::class.java)
        assertEquals("反序列化后配置应该匹配", config.adProvider, deserializedConfig.adProvider)
        assertEquals("反序列化后 appId 应该匹配", config.appId, deserializedConfig.appId)
        assertEquals("反序列化后 splashEnabled 应该匹配", config.splashEnabled, deserializedConfig.splashEnabled)
    }

    /**
     * 测试：配置的 JSON 反序列化
     */
    @Test
    fun testConfigDeserialization() {
        val json = """
            {
                "adProvider": "baidu",
                "appId": "baidu_app_id",
                "splashAdId": "splash_id",
                "interstitialAdId": "interstitial_id",
                "bannerAdId": "banner_id",
                "rewardAdId": "reward_id",
                "splashEnabled": false,
                "chapterEndEnabled": true,
                "bannerEnabled": false,
                "reminderEnabled": true,
                "reminderThreshold": 180,
                "rewardExtension": 90,
                "splashSkipSeconds": 7,
                "configRefreshInterval": 120,
                "updateTime": 1234567890
            }
        """.trimIndent()

        val config = gson.fromJson(json, AdConfig::class.java)

        assertNotNull("配置不应该为空", config)
        assertEquals("adProvider 应该匹配", "baidu", config.adProvider)
        assertEquals("appId 应该匹配", "baidu_app_id", config.appId)
        assertEquals("splashAdId 应该匹配", "splash_id", config.splashAdId)
        assertFalse("splashEnabled 应该为 false", config.splashEnabled)
        assertTrue("chapterEndEnabled 应该为 true", config.chapterEndEnabled)
        assertEquals("reminderThreshold 应该匹配", 180, config.reminderThreshold)
        assertEquals("rewardExtension 应该匹配", 90, config.rewardExtension)
    }

    /**
     * 测试：空配置的反序列化
     */
    @Test
    fun testEmptyConfigDeserialization() {
        val json = "{}"
        val config = gson.fromJson(json, AdConfig::class.java)

        assertNotNull("配置不应该为空", config)
        assertEquals("默认 adProvider 应该是 none", "none", config.adProvider)
        assertNull("默认 appId 应该为 null", config.appId)
        assertTrue("默认 splashEnabled 应该为 true", config.splashEnabled)
        assertEquals("默认 reminderThreshold 应该为 120", 120, config.reminderThreshold)
    }

    /**
     * 测试：配置验证 - 有效配置
     */
    @Test
    fun testConfigValidation_ValidConfig() {
        val config = AdConfig(
            adProvider = "pangle",
            appId = "valid_app_id",
            reminderThreshold = 120,
            rewardExtension = 60,
            splashSkipSeconds = 5,
            configRefreshInterval = 60
        )

        assertTrue("有效配置应该通过验证", config.isValid())
    }

    /**
     * 测试：配置验证 - none 提供商总是有效
     */
    @Test
    fun testConfigValidation_NoneProvider() {
        val config = AdConfig(
            adProvider = "none",
            appId = null
        )

        assertTrue("none 提供商应该总是有效", config.isValid())
    }

    /**
     * 测试：配置验证 - 无效配置（缺少 appId）
     */
    @Test
    fun testConfigValidation_MissingAppId() {
        val config = AdConfig(
            adProvider = "pangle",
            appId = null
        )

        assertFalse("缺少 appId 的配置应该无效", config.isValid())
    }

    /**
     * 测试：配置验证 - 无效配置（空 appId）
     */
    @Test
    fun testConfigValidation_EmptyAppId() {
        val config = AdConfig(
            adProvider = "gdt",
            appId = ""
        )

        assertFalse("空 appId 的配置应该无效", config.isValid())
    }

    /**
     * 测试：配置验证 - 无效配置（负数阈值）
     */
    @Test
    fun testConfigValidation_NegativeThreshold() {
        val config = AdConfig(
            adProvider = "pangle",
            appId = "valid_app_id",
            reminderThreshold = -10
        )

        assertFalse("负数阈值的配置应该无效", config.isValid())
    }

    /**
     * 测试：配置验证 - 无效配置（未知提供商）
     */
    @Test
    fun testConfigValidation_UnknownProvider() {
        val config = AdConfig(
            adProvider = "unknown_provider",
            appId = "valid_app_id"
        )

        assertFalse("未知提供商的配置应该无效", config.isValid())
    }

    /**
     * 测试：hasAnyAdEnabled - 有广告启用
     */
    @Test
    fun testHasAnyAdEnabled_WithAdsEnabled() {
        val config = AdConfig(
            adProvider = "pangle",
            appId = "test_app_id",
            splashEnabled = true,
            chapterEndEnabled = false,
            bannerEnabled = false,
            reminderEnabled = false
        )

        assertTrue("应该检测到有广告启用", config.hasAnyAdEnabled())
    }

    /**
     * 测试：hasAnyAdEnabled - 所有广告禁用
     */
    @Test
    fun testHasAnyAdEnabled_AllAdsDisabled() {
        val config = AdConfig(
            adProvider = "pangle",
            appId = "test_app_id",
            splashEnabled = false,
            chapterEndEnabled = false,
            bannerEnabled = false,
            reminderEnabled = false
        )

        assertFalse("所有广告禁用时应该返回 false", config.hasAnyAdEnabled())
    }

    /**
     * 测试：hasAnyAdEnabled - none 提供商
     */
    @Test
    fun testHasAnyAdEnabled_NoneProvider() {
        val config = AdConfig(
            adProvider = "none",
            splashEnabled = true,
            chapterEndEnabled = true,
            bannerEnabled = true,
            reminderEnabled = true
        )

        assertFalse("none 提供商应该返回 false", config.hasAnyAdEnabled())
    }

    /**
     * 测试：配置更新时间
     */
    @Test
    fun testConfigUpdateTime() {
        val currentTime = System.currentTimeMillis()
        val config = AdConfig(
            adProvider = "pangle",
            appId = "test_app_id",
            updateTime = currentTime
        )

        assertEquals("更新时间应该匹配", currentTime, config.updateTime)
    }

    /**
     * 测试：配置刷新间隔
     */
    @Test
    fun testConfigRefreshInterval() {
        val config1 = AdConfig(configRefreshInterval = 30)
        val config2 = AdConfig(configRefreshInterval = 120)

        assertEquals("刷新间隔应该匹配", 30, config1.configRefreshInterval)
        assertEquals("刷新间隔应该匹配", 120, config2.configRefreshInterval)
    }

    /**
     * 测试：最后同步时间
     */
    @Test
    fun testLastSyncTime() {
        val testTime = 1234567890L
        `when`(mockPrefs.getLong("last_sync_time", 0L)).thenReturn(testTime)

        val lastSyncTime = AdConfigSync.getLastSyncTime()

        assertEquals("最后同步时间应该匹配", testTime, lastSyncTime)
    }

    /**
     * 测试：清除缓存
     */
    @Test
    fun testClearCache() {
        AdConfigSync.clearCache()

        verify(mockEditor, atLeastOnce()).remove(anyString())
    }

    /**
     * 测试：停止同步
     */
    @Test
    fun testStopSync() {
        // 这个测试主要验证 stop 方法不会抛出异常
        AdConfigSync.stop()
        
        // 再次调用也不应该抛出异常
        AdConfigSync.stop()
    }
}
