package io.legado.app.lib.alipay

/**
 * 支付宝可用性状态
 */
enum class AlipayAvailability {
    /**
     * 支付宝可用
     */
    AVAILABLE,
    
    /**
     * 未安装支付宝（可以使用网页支付）
     */
    NOT_INSTALLED,
    
    /**
     * 支付宝版本过低
     */
    VERSION_TOO_LOW
}
