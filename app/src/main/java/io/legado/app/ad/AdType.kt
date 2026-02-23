package io.legado.app.ad

/**
 * 广告类型枚举
 * 定义系统支持的所有广告类型
 */
enum class AdType(val value: String, val description: String) {
    /**
     * 开屏广告
     * App启动时展示的全屏广告
     */
    SPLASH("splash", "开屏广告"),

    /**
     * 章节结束广告
     * 每章阅读完毕翻页时展示的插屏广告
     */
    CHAPTER_END("chapter_end", "章节结束广告"),

    /**
     * 底部Banner广告
     * 阅读页面底部持续展示的横幅广告
     */
    BANNER("banner", "底部Banner广告"),

    /**
     * 阅读提醒广告
     * 累计阅读达到设定时长后弹出的插全屏广告，使用rewardAdId
     */
    REMINDER("reminder", "阅读提醒广告");

    companion object {
        /**
         * 根据字符串值获取广告类型
         */
        fun fromValue(value: String): AdType? {
            return values().find { it.value == value }
        }
    }
}
