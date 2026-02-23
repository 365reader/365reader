package io.legado.app.ad

/**
 * 广告提供商枚举
 * 定义系统支持的所有广告联盟
 */
enum class AdProviderType(val value: String, val description: String) {
    /**
     * 无广告
     * 不展示任何广告
     */
    NONE("none", "无广告"),

    /**
     * 穿山甲
     * 字节跳动旗下的广告联盟
     */
    PANGLE("pangle", "穿山甲"),

    /**
     * 优量汇
     * 腾讯旗下的广告联盟
     */
    GDT("gdt", "优量汇"),

    /**
     * 百度联盟
     * 百度旗下的广告联盟
     */
    BAIDU("baidu", "百度联盟");

    companion object {
        /**
         * 根据字符串值获取广告提供商类型
         */
        fun fromValue(value: String): AdProviderType? {
            return values().find { it.value == value }
        }

        /**
         * 检查是否为有效的广告提供商
         */
        fun isValid(value: String): Boolean {
            return fromValue(value) != null
        }
    }
}
