package io.legado.app.ad

/**
 * 广告配置数据类
 * 从后台获取的广告参数设置
 */
data class AdConfig(
    val adProvider: String = "none",           // 广告提供商: none, pangle, gdt, baidu
    val appId: String? = null,                 // SDK AppID
    val splashAdId: String? = null,            // 开屏广告位ID
    val interstitialAdId: String? = null,      // 插屏广告位ID
    val bannerAdId: String? = null,            // Banner广告位ID
    val rewardAdId: String? = null,            // 激励视频广告位ID（阅读提醒用）
    val rewardVipAdId: String? = null,         // 免费会员激励视频广告位ID
    val splashEnabled: Boolean = true,         // 开屏广告开关
    val chapterEndEnabled: Boolean = true,     // 章节结束广告开关
    val bannerEnabled: Boolean = true,         // Banner广告开关
    val reminderEnabled: Boolean = true,       // 阅读提醒广告开关
    val chapterEndInterval: Int = 1,           // 章节结束广告间隔(章): 每隔多少章显示一次
    val bannerStartChapter: Int = 0,           // Banner广告显示起始章节: 阅读多少章后开始显示
    val rewardVipEnabled: Boolean = false,     // 激励广告VIP权益开关
    val rewardVipDuration1: Int = 60,          // 看1个广告获得的VIP时长(分钟)
    val rewardVipDuration2: Int = 120,         // 看2个广告获得的VIP时长(分钟)
    val rewardVipDuration3: Int = 0,           // 看3个广告获得的VIP时长(分钟)
    val rewardVipDuration4: Int = 0,           // 看4个广告获得的VIP时长(分钟)
    val rewardVipDuration5: Int = 0,           // 看5个广告获得的VIP时长(分钟)
    val reminderThreshold: Int = 120,          // 阅读提醒阈值(分钟)
    val rewardExtension: Int = 60,             // 观看广告后延长阅读时间(分钟)
    val configRefreshInterval: Int = 60,       // 配置刷新间隔(分钟)
    val useMediation: Boolean? = null,         // 是否开启聚合功能（null=默认true，支持聚合代码位）
    val updateTime: Long = 0L                  // 配置更新时间
) {
    /**
     * 检查配置是否有效
     */
    fun isValid(): Boolean {
        return when (adProvider) {
            "none" -> true
            "pangle", "gdt", "baidu" -> {
                !appId.isNullOrBlank() &&
                reminderThreshold > 0 &&
                configRefreshInterval > 0
            }
            else -> false
        }
    }

    /**
     * 检查是否启用了任何广告
     */
    fun hasAnyAdEnabled(): Boolean {
        return adProvider != "none" && (
            splashEnabled || chapterEndEnabled || bannerEnabled || reminderEnabled
        )
    }
    
    /**
     * 检查是否应该显示章节结束广告
     * @param currentChapter 当前章节索引（从0开始）
     */
    fun shouldShowChapterEndAd(currentChapter: Int): Boolean {
        if (!chapterEndEnabled || chapterEndInterval <= 0) return false
        // 章节索引从0开始，所以+1得到实际章节数
        return (currentChapter + 1) % chapterEndInterval == 0
    }
    
    /**
     * 检查是否应该显示Banner广告
     * @param currentChapter 当前章节索引（从0开始）
     */
    fun shouldShowBannerAd(currentChapter: Int): Boolean {
        if (!bannerEnabled) return false
        // 章节索引从0开始，所以+1得到实际章节数
        return (currentChapter + 1) >= bannerStartChapter
    }

    /**
     * 根据观看广告数量获取对应的VIP时长
     * @param adCount 观看的广告数量(1-5)
     * @return VIP时长(分钟)，0表示该档位未启用
     */
    fun getRewardVipDuration(adCount: Int): Int {
        return when (adCount) {
            1 -> rewardVipDuration1
            2 -> rewardVipDuration2
            3 -> rewardVipDuration3
            4 -> rewardVipDuration4
            5 -> rewardVipDuration5
            else -> 0
        }
    }
    
    /**
     * 获取所有启用的激励档位列表
     * @return 启用的档位列表，每个元素为 Pair(广告数量, VIP时长)
     */
    fun getEnabledRewardTiers(): List<Pair<Int, Int>> {
        if (!rewardVipEnabled) return emptyList()
        
        val tiers = mutableListOf<Pair<Int, Int>>()
        if (rewardVipDuration1 > 0) tiers.add(1 to rewardVipDuration1)
        if (rewardVipDuration2 > 0) tiers.add(2 to rewardVipDuration2)
        if (rewardVipDuration3 > 0) tiers.add(3 to rewardVipDuration3)
        if (rewardVipDuration4 > 0) tiers.add(4 to rewardVipDuration4)
        if (rewardVipDuration5 > 0) tiers.add(5 to rewardVipDuration5)
        return tiers
    }
}
