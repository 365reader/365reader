package io.legado.app.ui.login

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import io.legado.app.R
import io.legado.app.databinding.DialogUserAgreementBinding
import io.legado.app.lib.theme.primaryColor
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 隐私政策对话框
 */
class PrivacyPolicyDialog : DialogFragment() {

    private val binding by viewBinding(DialogUserAgreementBinding::bind)

    companion object {
        private const val TAG = "PrivacyPolicyDialog"

        fun show(fragmentManager: FragmentManager) {
            val dialog = PrivacyPolicyDialog()
            dialog.show(fragmentManager, TAG)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.dialog_user_agreement, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        binding.apply {
            // 设置标题
            tvTitle.text = getString(R.string.privacy_policy)
            
            // 设置隐私政策内容
            tvContent.text = getPrivacyPolicyContent()
            
            // 设置按钮点击事件
            btnConfirm.setOnClickListener {
                dismiss()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // 设置对话框大小
        dialog?.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            (resources.displayMetrics.heightPixels * 0.8).toInt()
        )
    }
    private fun getPrivacyPolicyContent(): String {
        return """
            隐私政策
            
            我们非常重视您的隐私保护！
            
            1. 信息收集
            我们可能收集以下信息：
            - 账户信息（用户名、头像等）
            - 设备信息（设备型号、操作系统版本等）
            - 设备标识符（OAID）
            - 使用数据（阅读记录、偏好设置等）
            
            2. 信息使用
            我们使用收集的信息来：
            - 提供和改进服务
            - 个性化用户体验
            - 发送重要通知
            
            3. 信息共享
            我们不会向第三方出售、交易或转让您的个人信息。
            
            4. 信息安全
            我们采用行业标准的安全措施保护您的信息。
            
            5. Cookie使用
            我们使用Cookie来改善用户体验。
            
            6. 第三方SDK信息收集说明
            本应用集成了以下第三方SDK：
            
            (1) 穿山甲广告SDK（北京巨量引擎网络技术有限公司）
            - 使用目的：提供广告展示服务
            - 收集信息类型：设备标识符（OAID）、设备型号、操作系统版本、网络状态信息
            - 隐私政策：https://www.csjplatform.com/privacy
            
            (2) APP支付客户端SDK（支付宝(杭州)信息技术有限公司）
            - 使用目的：支付功能
            - 收集信息类型：设备标识信息、网络信息、设备型号
            - 隐私政策：https://opendocs.alipay.com/open/54/01g6qm
            
            (3) 微信OpenSDK Android（深圳市腾讯计算机系统有限公司）
            - 使用目的：登录、分享、支付
            - 收集信息类型：网络信息、存储的个人文件
            - 隐私政策：https://support.weixin.qq.com/cgi-bin/mmsupportacctnodeweb-bin/pages/RYiYJkLOrQwu0nb8
            
            (4) QQ互联sdk Android版本（深圳市腾讯计算机系统有限公司）
            - 使用目的：登录、分享
            - 收集信息类型：存储的个人文件、手机状态和身份、网络信息
            - 隐私政策：https://wiki.connect.qq.com/qq互联sdk隐私保护声明
            
            (5) 抖音SDK安卓版（北京微播视界科技有限公司）
            - 使用目的：分享、登录
            - 收集信息类型：设备标识信息（OAID、AndroidID）、设备型号、网络信息
            - 隐私政策：https://developer.open-douyin.com/docs/resource/zh-CN/dop/operation-standard/service-protocol/douyinsdk_pingtaiyinsizhengce
            
            上述SDK仅在您同意本隐私政策后才会进行初始化和信息采集。
            完整SDK列表请查看隐私政策全文。
            
            7. 儿童隐私
            我们不会故意收集13岁以下儿童的个人信息。
            
            8. 政策更新
            我们可能会更新此隐私政策，更新后会在应用内通知。
            
            如有隐私相关问题，请联系我们。
            
            最后更新时间：2025年2月
        """.trimIndent()
    }
}