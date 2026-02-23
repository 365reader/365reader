package io.legado.app.ad

/**
 * 广告回调接口
 * 定义广告生命周期的各种回调事件
 */
interface AdCallback {
    /**
     * 广告加载成功
     * 当广告素材成功加载完成时调用
     */
    fun onAdLoaded() {}

    /**
     * 广告加载失败
     * @param errorCode 错误码
     * @param errorMsg 错误信息
     */
    fun onAdLoadFailed(errorCode: Int, errorMsg: String) {}

    /**
     * 广告展示成功
     * 当广告成功展示在屏幕上时调用
     */
    fun onAdShow() {}

    /**
     * 广告展示失败
     * @param errorCode 错误码
     * @param errorMsg 错误信息
     */
    fun onAdShowFailed(errorCode: Int, errorMsg: String) {}

    /**
     * 广告被点击
     * 当用户点击广告时调用
     */
    fun onAdClicked() {}

    /**
     * 广告关闭
     * 当用户关闭广告时调用
     */
    fun onAdClosed() {}

    /**
     * 激励视频播放完成（用户获得奖励）
     * 仅用于激励视频广告，当用户完整观看视频后调用
     */
    fun onRewardEarned() {}

    /**
     * 开屏广告跳过
     * 仅用于开屏广告，当用户点击跳过按钮时调用
     */
    fun onAdSkipped() {}
}

/**
 * 简单的广告回调实现
 * 提供默认的空实现，方便使用者只重写需要的方法
 */
open class SimpleAdCallback : AdCallback {
    override fun onAdLoaded() {}
    override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {}
    override fun onAdShow() {}
    override fun onAdShowFailed(errorCode: Int, errorMsg: String) {}
    override fun onAdClicked() {}
    override fun onAdClosed() {}
    override fun onRewardEarned() {}
    override fun onAdSkipped() {}
}
