package io.legado.app.ui.vip

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.databinding.ItemVipConfigBinding
import io.legado.app.lib.theme.primaryColor
import io.legado.app.network.dto.VipConfig

/**
 * 会员套餐列表适配器
 */
class VipConfigAdapter(
    private val onPurchaseClick: (VipConfig) -> Unit
) : RecyclerView.Adapter<VipConfigAdapter.ViewHolder>() {
    
    private val items = mutableListOf<VipConfig>()
    
    fun setData(data: List<VipConfig>) {
        items.clear()
        items.addAll(data)
        notifyDataSetChanged()
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemVipConfigBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }
    
    override fun getItemCount(): Int = items.size
    
    inner class ViewHolder(private val binding: ItemVipConfigBinding) :
        RecyclerView.ViewHolder(binding.root) {
        
        fun bind(config: VipConfig) {
            binding.apply {
                // 会员名称
                tvName.text = config.name
                
                // 时长描述
                tvDuration.text = config.getDurationDescription()
                
                // 价格
                tvPrice.text = config.getPriceText()
                
                // 原价（如果有折扣）
                if (config.hasDiscount()) {
                    tvOriginalPrice.isVisible = true
                    tvOriginalPrice.text = config.getOriginalPriceText()
                    tvOriginalPrice.paintFlags = tvOriginalPrice.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                    
                    // 显示折扣标签
                    tvDiscount.isVisible = true
                    tvDiscount.text = "${config.getDiscountRate()}折"
                } else {
                    tvOriginalPrice.isVisible = false
                    tvDiscount.isVisible = false
                }
                
                // 权益描述
                if (!config.description.isNullOrBlank()) {
                    tvDescription.isVisible = true
                    tvDescription.text = config.description
                } else {
                    tvDescription.isVisible = false
                }
                
                // 推荐标签（可以根据业务需求显示）
                // 例如：最受欢迎的套餐
                tvRecommend.isVisible = config.level == 2 // 假设level=2是推荐套餐
                
                // 设置主题色
                tvPrice.setTextColor(root.context.primaryColor)
                
                // 立即购买按钮点击事件
                btnPurchase.setOnClickListener {
                    onPurchaseClick(config)
                }
            }
        }
    }
}
