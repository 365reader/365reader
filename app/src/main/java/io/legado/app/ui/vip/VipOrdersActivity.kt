package io.legado.app.ui.vip

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityVipOrdersBinding
import io.legado.app.lib.alipay.AlipayManager
import io.legado.app.lib.alipay.AlipayResult
import io.legado.app.lib.wechat.WechatPayManager
import io.legado.app.lib.wechat.WechatPayResult
import io.legado.app.network.dto.VipOrder
import io.legado.app.network.exception.TokenExpiredException
import io.legado.app.ui.login.WechatLoginActivity
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.launch

/**
 * 我的订单页面
 */
class VipOrdersActivity : BaseActivity<ActivityVipOrdersBinding>() {

    override val binding by viewBinding(ActivityVipOrdersBinding::inflate)

    private val viewModel by lazy { VipOrdersViewModel() }
    private val payManager by lazy { WechatPayManager.getInstance(this) }
    private val alipayManager by lazy { AlipayManager.getInstance(this) }
    private lateinit var adapter: VipOrderAdapter

    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, VipOrdersActivity::class.java))
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        setupRecyclerView()
        loadOrders()
    }

    private fun setupRecyclerView() {
        adapter = VipOrderAdapter(
            onPayClick = { order -> payOrder(order) }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        binding.refreshLayout.setOnRefreshListener {
            loadOrders()
        }
    }

    private fun loadOrders() {
        binding.refreshLayout.isRefreshing = true

        lifecycleScope.launch {
            try {
                val orders = viewModel.loadOrders()
                adapter.setData(orders)
                updateEmptyState(orders.isEmpty())
            } catch (e: TokenExpiredException) {
                // Token过期，跳转到登录页面
                toastOnUi(e.message ?: "登录信息已过期，请重新登录")
                navigateToLogin()
            } catch (e: Exception) {
                if (e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.SocketTimeoutException) {
                    toastOnUi("网络异常，请连接网络稍后再试")
                } else {
                    toastOnUi("加载失败: ${e.message}")
                }
            } finally {
                binding.refreshLayout.isRefreshing = false
            }
        }
    }
    
    /**
     * 跳转到登录页面
     */
    private fun navigateToLogin() {
        WechatLoginActivity.start(this, showGuestMode = false)
        finish()
    }

    private fun updateEmptyState(isEmpty: Boolean) {
        binding.llEmpty.visibility = if (isEmpty) android.view.View.VISIBLE else android.view.View.GONE
        binding.recyclerView.visibility = if (isEmpty) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun payOrder(order: VipOrder) {
        lifecycleScope.launch {
            try {
                binding.refreshLayout.isRefreshing = true

                when (order.payType) {
                    "alipay" -> {
                        val orderInfo = viewModel.getAlipayParams(order.orderNo)
                        val result = alipayManager.pay(orderInfo)
                        handleAlipayResult(result)
                    }
                    else -> {
                        val payParams = viewModel.getWechatPayParams(order.orderNo)
                        val result = payManager.pay(payParams)
                        handleWechatPayResult(result)
                    }
                }
            } catch (e: Exception) {
                if (e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.SocketTimeoutException) {
                    toastOnUi("网络异常，请连接网络稍后再试")
                } else {
                    toastOnUi("支付失败: ${e.message}")
                }
            } finally {
                binding.refreshLayout.isRefreshing = false
            }
        }
    }

    private fun handleWechatPayResult(result: WechatPayResult) {
        when (result) {
            is WechatPayResult.Success -> {
                toastOnUi("支付成功")
                loadOrders()
            }
            is WechatPayResult.Cancel -> toastOnUi("已取消支付")
            is WechatPayResult.Error -> toastOnUi("支付失败: ${result.errorMsg}")
        }
    }

    private fun handleAlipayResult(result: AlipayResult) {
        when (result) {
            is AlipayResult.Success -> {
                toastOnUi("支付成功")
                loadOrders()
            }
            is AlipayResult.Processing -> {
                toastOnUi("支付处理中")
                loadOrders()
            }
            is AlipayResult.Cancel -> toastOnUi("已取消支付")
            is AlipayResult.Error -> toastOnUi("支付失败: ${result.errorMsg}")
        }
    }
}
