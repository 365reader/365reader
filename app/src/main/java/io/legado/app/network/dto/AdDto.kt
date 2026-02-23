package io.legado.app.network.dto

import com.google.gson.annotations.SerializedName

/**
 * 广告配置响应
 */
data class AdConfigResponse(
    @SerializedName("adProvider")
    val adProvider: String,
    
    @SerializedName("appId")
    val appId: String?,
    
    @SerializedName("splashAdId")
    val splashAdId: String?,
    
    @SerializedName("interstitialAdId")
    val interstitialAdId: String?,
    
    @SerializedName("bannerAdId")
    val bannerAdId: String?,
    
    @SerializedName("rewardAdId")
    val rewardAdId: String?,
    
    @SerializedName("splashEnabled")
    val splashEnabled: Boolean,
    
    @SerializedName("chapterEndEnabled")
    val chapterEndEnabled: Boolean,
    
    @SerializedName("bannerEnabled")
    val bannerEnabled: Boolean,
    
    @SerializedName("reminderEnabled")
    val reminderEnabled: Boolean,
    
    @SerializedName("chapterEndInterval")
    val chapterEndInterval: Int? = 1,
    
    @SerializedName("bannerStartChapter")
    val bannerStartChapter: Int? = 0,
    
    @SerializedName("rewardVipEnabled")
    val rewardVipEnabled: Boolean? = false,
    
    @SerializedName("mediationRewardVipAdId")
    val mediationRewardVipAdId: String? = null,
    
    @SerializedName("rewardVipDuration1")
    val rewardVipDuration1: Int? = 60,
    
    @SerializedName("rewardVipDuration2")
    val rewardVipDuration2: Int? = 120,
    
    @SerializedName("rewardVipDuration3")
    val rewardVipDuration3: Int? = 0,
    
    @SerializedName("rewardVipDuration4")
    val rewardVipDuration4: Int? = 0,
    
    @SerializedName("rewardVipDuration5")
    val rewardVipDuration5: Int? = 0,
    
    @SerializedName("reminderThreshold")
    val reminderThreshold: Int,
    
    @SerializedName("configRefreshInterval")
    val configRefreshInterval: Int,
    
    @SerializedName("useMediation")
    val useMediation: Boolean? = null,
    
    @SerializedName("updateTime")
    val updateTime: Long
) {
    /**
     * 转换为 AdConfig
     * 后台已根据useMediation选择正确的广告位ID
     */
    fun toAdConfig(): io.legado.app.ad.AdConfig {
        val isMediation = useMediation ?: true
        android.util.Log.d("AdDto", "toAdConfig: useMediation=$isMediation, interstitialAdId=$interstitialAdId, rewardAdId=$rewardAdId, mediationRewardVipAdId=$mediationRewardVipAdId")
        io.legado.app.constant.AppLog.put("AdDto: toAdConfig useMediation=$isMediation")
        
        return io.legado.app.ad.AdConfig(
            adProvider = adProvider,
            appId = appId,
            splashAdId = splashAdId,
            interstitialAdId = interstitialAdId,
            bannerAdId = bannerAdId,
            rewardAdId = rewardAdId,
            rewardVipAdId = mediationRewardVipAdId,
            splashEnabled = splashEnabled,
            chapterEndEnabled = chapterEndEnabled,
            bannerEnabled = bannerEnabled,
            reminderEnabled = reminderEnabled,
            chapterEndInterval = chapterEndInterval ?: 1,
            bannerStartChapter = bannerStartChapter ?: 0,
            rewardVipEnabled = rewardVipEnabled ?: false,
            rewardVipDuration1 = rewardVipDuration1 ?: 60,
            rewardVipDuration2 = rewardVipDuration2 ?: 120,
            rewardVipDuration3 = rewardVipDuration3 ?: 0,
            rewardVipDuration4 = rewardVipDuration4 ?: 0,
            rewardVipDuration5 = rewardVipDuration5 ?: 0,
            reminderThreshold = reminderThreshold,
            configRefreshInterval = configRefreshInterval,
            useMediation = isMediation,
            updateTime = updateTime
        )
    }
}
