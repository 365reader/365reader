package io.legado.app.ad

import android.app.Activity
import android.content.Context
import android.view.ViewGroup
import io.legado.app.ad.provider.EmptyAdProvider
import io.legado.app.ad.provider.IAdProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.*

/**
 * AdManager 基础功能测试
 * 测试广告管理器的核心功能
 */
class AdManagerTest {

    private lateinit var mockContext: Context
    private lateinit var mockActivity: Activity
    private lateinit var mockViewGroup: ViewGroup

    @Before
    fun setup() {
        mockContext = mock(Context::class.java)
        mockActivity = mock(Activity::class.java)
        mockViewGroup = mock(ViewGroup::class.java)
        
        // 模拟 applicationContext
        `when`(mockContext.applicationContext).thenReturn(mockContext)
        
        // 重置 AdManager 状态
        AdManager.destroy()
    }

    @After
    fun tearDown() {
        AdManager.destroy()
    }

    /**
     * 测试：初始化 AdManager
     * 验证初始化后状态正确
     */
    @Test
    fun testInitialization() {
        val config = AdConfig(
            adProvider = "none",
            reminderThreshold = 120,
            rewardExtension = 60
        )

        AdManager.init(mockContext, config)

        assertTrue("AdManager 应该已初始化", AdManager.isInitialized())
        assertNotNull("配置应该不为空", AdManager.getConfig())
        assertEquals("配置应该匹配", config.adProvider, AdManager.getConfig()?.adProvider)
    }

    /**
     * 测试：重复初始化应该被跳过
     */
    @Test
    fun testDuplicateInitialization() {
        val config1 = AdConfig(adProvider = "none")
        val config2 = AdConfig(adProvider = "pangle")

        AdManager.init(mockContext, config1)
        AdManager.init(mockContext, config2)

        // 第二次初始化应该被跳过，配置保持第一次的
        assertEquals("配置应该保持第一次初始化的值", "none", AdManager.getConfig()?.adProvider)
    }

    /**
     * 测试：设置自定义 Provider
     */
    @Test
    fun testSetProvider() {
        val config = AdConfig(adProvider = "none")
        AdManager.init(mockContext, config)

        val customProvider = EmptyAdProvider()
        AdManager.setProvider(customProvider)

        assertEquals("Provider 名称应该匹配", "EmptyAdProvider", AdManager.getProvider().getProviderName())
    }

    /**
     * 测试：更新配置
     */
    @Test
    fun testUpdateConfig() {
        val initialConfig = AdConfig(adProvider = "none", reminderThreshold = 120)
        AdManager.init(mockContext, initialConfig)

        val newConfig = AdConfig(adProvider = "none", reminderThreshold = 180)
        AdManager.updateConfig(newConfig)

        assertEquals("配置应该已更新", 180, AdManager.getConfig()?.reminderThreshold)
    }

    /**
     * 测试：配置切换 Provider
     * 当配置的 adProvider 改变时，应该切换到对应的 Provider
     */
    @Test
    fun testProviderSwitchingOnConfigUpdate() {
        val config1 = AdConfig(adProvider = "none")
        AdManager.init(mockContext, config1)

        val initialProvider = AdManager.getProvider().getProviderName()
        assertEquals("初始 Provider 应该是 EmptyAdProvider", "EmptyAdProvider", initialProvider)

        // 更新配置，切换 Provider（由于未实现其他 Provider，仍然是 EmptyAdProvider）
        val config2 = AdConfig(adProvider = "pangle", appId = "test_app_id")
        AdManager.updateConfig(config2)

        // 验证配置已更新
        assertEquals("配置应该已更新", "pangle", AdManager.getConfig()?.adProvider)
    }

    /**
     * 测试：shouldShowAd - 配置为 none 时不显示广告
     */
    @Test
    fun testShouldShowAd_WithNoneProvider() = runBlocking {
        val config = AdConfig(adProvider = "none")
        AdManager.init(mockContext, config)

        val shouldShow = AdManager.shouldShowAd(AdType.SPLASH)

        assertFalse("配置为 none 时不应该显示广告", shouldShow)
    }

    /**
     * 测试：shouldShowAd - 广告类型未启用时不显示
     */
    @Test
    fun testShouldShowAd_WithDisabledAdType() = runBlocking {
        val config = AdConfig(
            adProvider = "pangle",
            appId = "test_app_id",
            splashEnabled = false
        )
        AdManager.init(mockContext, config)

        val shouldShow = AdManager.shouldShowAd(AdType.SPLASH)

        assertFalse("广告类型未启用时不应该显示广告", shouldShow)
    }

    /**
     * 测试：shouldShowAd - 配置无效时不显示
     */
    @Test
    fun testShouldShowAd_WithInvalidConfig() = runBlocking {
        val config = AdConfig(
            adProvider = "pangle",
            appId = null,  // 无效配置：appId 为空
            splashEnabled = true
        )
        AdManager.init(mockContext, config)

        val shouldShow = AdManager.shouldShowAd(AdType.SPLASH)

        assertFalse("配置无效时不应该显示广告", shouldShow)
    }

    /**
     * 测试：showSplashAd 调用 Provider
     */
    @Test
    fun testShowSplashAd() {
        val config = AdConfig(adProvider = "none")
        AdManager.init(mockContext, config)

        val callback = object : AdCallback {
            var loadFailedCalled = false
            override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                loadFailedCalled = true
            }
        }

        AdManager.showSplashAd(mockActivity, mockViewGroup, callback)

        // EmptyAdProvider 会立即调用 onAdLoadFailed
        assertTrue("应该调用 onAdLoadFailed", callback.loadFailedCalled)
    }

    /**
     * 测试：showChapterEndAd 调用 Provider
     */
    @Test
    fun testShowChapterEndAd() {
        val config = AdConfig(adProvider = "none")
        AdManager.init(mockContext, config)

        val callback = object : AdCallback {
            var loadFailedCalled = false
            override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                loadFailedCalled = true
            }
        }

        AdManager.showChapterEndAd(mockActivity, callback)

        // EmptyAdProvider 会立即调用 onAdLoadFailed
        assertTrue("应该调用 onAdLoadFailed", callback.loadFailedCalled)
    }

    /**
     * 测试：showBannerAd 调用 Provider
     */
    @Test
    fun testShowBannerAd() {
        val config = AdConfig(adProvider = "none")
        AdManager.init(mockContext, config)

        val callback = object : AdCallback {
            var loadFailedCalled = false
            override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                loadFailedCalled = true
            }
        }

        AdManager.showBannerAd(mockViewGroup, callback)

        // EmptyAdProvider 会立即调用 onAdLoadFailed
        assertTrue("应该调用 onAdLoadFailed", callback.loadFailedCalled)
    }

    /**
     * 测试：showReminderAd 调用 Provider
     */
    @Test
    fun testShowReminderAd() {
        val config = AdConfig(adProvider = "none")
        AdManager.init(mockContext, config)

        val callback = object : AdCallback {
            var loadFailedCalled = false
            override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                loadFailedCalled = true
            }
        }

        AdManager.showReminderAd(mockActivity, callback)

        // EmptyAdProvider 会立即调用 onAdLoadFailed
        assertTrue("应该调用 onAdLoadFailed", callback.loadFailedCalled)
    }

    /**
     * 测试：销毁 AdManager
     */
    @Test
    fun testDestroy() {
        val config = AdConfig(adProvider = "none")
        AdManager.init(mockContext, config)

        assertTrue("销毁前应该已初始化", AdManager.isInitialized())

        AdManager.destroy()

        assertFalse("销毁后应该未初始化", AdManager.isInitialized())
        assertNull("销毁后配置应该为空", AdManager.getConfig())
    }

    /**
     * 测试：getConfig 返回当前配置
     */
    @Test
    fun testGetConfig() {
        val config = AdConfig(
            adProvider = "pangle",
            appId = "test_app_id",
            reminderThreshold = 150
        )
        AdManager.init(mockContext, config)

        val retrievedConfig = AdManager.getConfig()

        assertNotNull("配置不应该为空", retrievedConfig)
        assertEquals("adProvider 应该匹配", "pangle", retrievedConfig?.adProvider)
        assertEquals("appId 应该匹配", "test_app_id", retrievedConfig?.appId)
        assertEquals("reminderThreshold 应该匹配", 150, retrievedConfig?.reminderThreshold)
    }

    /**
     * 测试：未初始化时 getConfig 返回 null
     */
    @Test
    fun testGetConfig_WhenNotInitialized() {
        val config = AdManager.getConfig()
        assertNull("未初始化时配置应该为空", config)
    }
}
