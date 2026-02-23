package io.legado.app.ui.vip

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.databinding.ItemVipOrderBinding
import io.legado.app.network.dto.VipOrder

/**
 * 订单列表适配器
 */
class VipOrderAdapter(
    private val onPayClick: (VipOrder) -> Unit
) : RecyclerView.Adapter<VipOrderAdapter.ViewHolder>() {

    private val orders = mutableListOf<VipOrder>()

    fun setData(data: List<VipOrder>) {
        orders.clear()
        orders.addAll(data)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemVipOrderBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(orders[position])
    }

    override fun getItemCount(): Int = orders.size

    inner class ViewHolder(
        private val binding: ItemVipOrderBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(order: VipOrder) {
            binding.apply {
                // 订单号
                tvOrderNo.text = "订单号：${order.orderNo}"

                // 套餐名称
                tvConfigName.text = order.configName

                // 时长
                tvDuration.text = "时长：${formatDuration(order.duration)}"

                // 支付方式
                tvPayType.text = "支付方式：${formatPayType(order.payType)}"

                // 金额
                tvAmount.text = order.getAmountText()

                // 创建时间
                tvCreateTime.text = order.createTime

                // 支付状态
                tvStatus.text = order.getPayStatusDescription()
                updateStatusStyle(order.payStatus)

                // 待支付订单显示支付按钮
                if (order.isPending()) {
                    btnPay.visibility = View.VISIBLE
                    btnPay.setOnClickListener { onPayClick(order) }
                } else {
                    btnPay.visibility = View.GONE
                }
            }
        }

        private fun updateStatusStyle(payStatus: Int) {
            val context = binding.root.context
            when (payStatus) {
                VipOrder.PAY_STATUS_PAID -> {
                    binding.tvStatus.setTextColor(Color.parseColor("#4CAF50"))
                    binding.tvStatus.setBackgroundResource(R.drawable.bg_order_status_paid)
                }
                VipOrder.PAY_STATUS_PENDING -> {
                    binding.tvStatus.setTextColor(Color.parseColor("#FF9800"))
                    binding.tvStatus.setBackgroundResource(R.drawable.bg_order_status_pending)
                }
                VipOrder.PAY_STATUS_CANCELLED -> {
                    binding.tvStatus.setTextColor(Color.parseColor("#9E9E9E"))
                    binding.tvStatus.setBackgroundResource(R.drawable.bg_order_status_cancelled)
                }
                else -> {
                    binding.tvStatus.setTextColor(Color.parseColor("#9E9E9E"))
                    binding.tvStatus.setBackgroundResource(R.drawable.bg_order_status_cancelled)
                }
            }
        }

        private fun formatDuration(days: Int): String {
            return when {
                days >= 365 -> "${days / 365}年"
                days >= 30 -> "${days / 30}个月"
                else -> "${days}天"
            }
        }

        private fun formatPayType(payType: String?): String {
            return when (payType) {
                "alipay" -> "支付宝"
                "wechat" -> "微信支付"
                else -> "未知"
            }
        }
    }
}
