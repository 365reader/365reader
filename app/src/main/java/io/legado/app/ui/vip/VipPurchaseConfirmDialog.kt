package io.legado.app.ui.vip

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import io.legado.app.databinding.DialogVipPurchaseConfirmBinding
import io.legado.app.network.dto.VipConfig

/**
 * 会员购买确认对话框
 * 显示套餐详情并让用户确认购买
 */
class VipPurchaseConfirmDialog : DialogFragment() {
    
    private var _binding: DialogVipPurchaseConfirmBinding? = null
    private val binding get() = _binding!!
    
    private var config: VipConfig? = null
    private var payType: String? = null
    private var onConfirm: ((VipConfig) -> Unit)? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, com.google.android.material.R.style.ThemeOverlay_MaterialComponents_Dialog_Alert)
    }
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogVipPurchaseConfirmBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        config?.let { setupView(it) }
        
        binding.btnCancel.setOnClickListener {
            dismiss()
        }
        
        binding.btnConfirm.setOnClickListener {
            config?.let { conf ->
                onConfirm?.invoke(conf)
                dismiss()
            }
        }
    }
    
    private fun setupView(config: VipConfig) {
        binding.apply {
            tvTitle.text = "确认购买"
            tvConfigName.text = config.name
            tvDuration.text = "时长: ${config.getDurationDescription()}"
            tvPrice.text = "价格: ${config.getPriceText()}"
            
            // 显示支付方式
            val payTypeName = when (payType) {
                "wechat" -> "微信支付"
                "alipay" -> "支付宝支付"
                else -> "未知支付方式"
            }
            tvPayType.text = "支付方式: $payTypeName"
            tvPayType.visibility = View.VISIBLE
            
            if (!config.description.isNullOrBlank()) {
                tvDescription.visibility = View.VISIBLE
                tvDescription.text = config.description
            } else {
                tvDescription.visibility = View.GONE
            }
            
            // 显示权益说明
            tvBenefits.text = """
                会员权益：
                • 免广告阅读体验
                • 享受更流畅的服务
                
                购买须知：
                • 支付成功后会员立即生效
                • 续费会在当前到期时间基础上延长
            """.trimIndent()
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
    
    companion object {
        private const val TAG = "VipPurchaseConfirmDialog"
        
        fun show(
            fragmentManager: FragmentManager,
            config: VipConfig,
            payType: String,
            onConfirm: (VipConfig) -> Unit
        ) {
            val dialog = VipPurchaseConfirmDialog()
            dialog.config = config
            dialog.payType = payType
            dialog.onConfirm = onConfirm
            dialog.show(fragmentManager, TAG)
        }
    }
}
