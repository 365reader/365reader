package io.legado.app.ui.vip

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.ad.AdCallback
import io.legado.app.ad.AdManager
import io.legado.app.base.BaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.databinding.ActivityFreeVipBinding
import io.legado.app.help.VipManager
import io.legado.app.help.vip.OfflineVipManager
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.launch

/**
 * 免费会员页面
 * 用户可以通过观看激励视频广告获得临时VIP权益
 */
class FreeVipActivity : BaseActivity<ActivityFreeVipBinding>() {

    companion object {
        private const val TAG = "FreeVipActivity"

        fun start(context: Context) {
            context.startActivity(Intent(context, FreeVipActivity::class.java))
        }
    }

    override val binding by viewBinding(ActivityFreeVipBinding::inflate)

    private var isLoading = false

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initToolbar()
        initViews()
        // 先显示本地缓存的配置
        updateUI()
        // 然后从后端同步最新配置后刷新UI
        syncConfigAndRefresh()
    }

    private fun initToolbar() {
        binding.titleBar.setTitle(R.string.free_vip_title)
        binding.titleBar.setNavigationOnClickListener { finish() }
    }

    private fun initViews() {
        binding.btnWatchAd.setOnClickListener {
            watchRewardAd()
        }
    }

    /**
     * 从后端同步最新广告配置，然后刷新UI
     */
    private fun syncConfigAndRefresh() {
        lifecycleScope.launch {
            try {
                binding.progressBar.visibility = View.VISIBLE
                val success = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    io.legado.app.ad.sync.AdConfigSync.syncNow()
                }
                if (success) {
                    AppLog.put("FreeVipActivity: 配置同步成功，刷新UI")
                }
            } catch (e: Exception) {
                AppLog.put("FreeVipActivity: 配置同步失败: ${e.message}")
            } finally {
                binding.progressBar.visibility = View.GONE
                updateUI()
            }
        }
    }

    private fun updateUI() {
        // 更新当前VIP状态 - 只使用VipManager的值
        val remainingMinutes = VipManager.getRewardVipRemainingMinutes()

        if (remainingMinutes > 0) {
            binding.tvCurrentStatus.text = getString(R.string.free_vip_current_status, formatTime(remainingMinutes))
            binding.tvCurrentStatus.visibility = View.VISIBLE
        } else {
            binding.tvCurrentStatus.visibility = View.GONE
        }

        // 更新今日观看次数
        val todayCount = AdManager.getTodayAdCount()
        binding.tvTodayCount.text = getString(R.string.free_vip_today_count, todayCount)

        // 更新激励档位列表
        updateRewardTiers()

        // 检查是否启用激励广告VIP
        if (!AdManager.isRewardVipEnabled()) {
            binding.btnWatchAd.isEnabled = false
            binding.btnWatchAd.text = getString(R.string.free_vip_not_enabled)
        } else {
            binding.btnWatchAd.isEnabled = true
            binding.btnWatchAd.text = getString(R.string.free_vip_watch_ad)
        }
    }

    private fun updateRewardTiers() {
        val tiers = AdManager.getEnabledRewardTiers()
        if (tiers.isEmpty()) {
            binding.llRewardTiers.visibility = View.GONE
            return
        }

        binding.llRewardTiers.visibility = View.VISIBLE
        binding.llRewardTiers.removeAllViews()

        val todayCount = AdManager.getTodayAdCount()

        tiers.forEach { (adCount, duration) ->
            val tierView = layoutInflater.inflate(R.layout.item_reward_tier, binding.llRewardTiers, false)
            val tvTier = tierView.findViewById<android.widget.TextView>(R.id.tv_tier)
            val ivCheck = tierView.findViewById<android.widget.ImageView>(R.id.iv_check)

            tvTier.text = getString(R.string.free_vip_tier_format, adCount, formatTime(duration))

            // 标记已完成的档位
            if (todayCount >= adCount) {
                ivCheck.visibility = View.VISIBLE
                tvTier.alpha = 0.6f
            } else {
                ivCheck.visibility = View.GONE
                tvTier.alpha = 1.0f
            }

            binding.llRewardTiers.addView(tierView)
        }
    }

    private fun formatTime(minutes: Int): String {
        return when {
            minutes >= 60 -> {
                val hours = minutes / 60
                val mins = minutes % 60
                if (mins > 0) "${hours}小时${mins}分钟" else "${hours}小时"
            }
            else -> "${minutes}分钟"
        }
    }

    private fun watchRewardAd() {
        if (isLoading) return

        if (!AdManager.isRewardVipEnabled()) {
            toastOnUi(R.string.free_vip_not_enabled)
            return
        }

        isLoading = true
        binding.btnWatchAd.isEnabled = false
        binding.progressBar.visibility = View.VISIBLE

        AdManager.showRewardVipAd(this, object : AdCallback {
            override fun onAdLoaded() {
                AppLog.put("$TAG: 激励广告加载成功")
            }

            override fun onAdShow() {
                AppLog.put("$TAG: 激励广告展示")
            }

            override fun onAdClicked() {
                AppLog.put("$TAG: 激励广告点击")
            }

            override fun onAdClosed() {
                AppLog.put("$TAG: 激励广告关闭")
                runOnUiThread {
                    isLoading = false
                    binding.btnWatchAd.isEnabled = true
                    binding.progressBar.visibility = View.GONE
                    updateUI()
                }
            }

            override fun onRewardEarned() {
                AppLog.put("$TAG: 获得激励奖励")
                runOnUiThread {
                    toastOnUi(R.string.free_vip_reward_earned)
                    updateUI()
                }
            }

            override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                AppLog.put("$TAG: 激励广告加载失败: $errorCode - $errorMsg")
                runOnUiThread {
                    isLoading = false
                    binding.btnWatchAd.isEnabled = true
                    binding.progressBar.visibility = View.GONE
                    toastOnUi(getString(R.string.free_vip_ad_load_failed, errorMsg))
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        updateUI()
    }
}
