package io.legado.app.ui.login

import android.app.Dialog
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
 * 用户协议对话框
 */
class UserAgreementDialog : DialogFragment() {

    private val binding by viewBinding(DialogUserAgreementBinding::bind)

    companion object {
        private const val TAG = "UserAgreementDialog"

        fun show(fragmentManager: FragmentManager) {
            val dialog = UserAgreementDialog()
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
            tvTitle.text = "用户协议"
            
            // 设置协议内容
            tvContent.text = getUserAgreementContent()
            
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

    private fun getUserAgreementContent(): String {
        return """
            用户服务协议
            
            欢迎使用阅读应用！
            
            1. 服务条款
            本协议是您与阅读应用之间关于使用阅读服务的法律协议。
            
            2. 用户账户
            您需要注册账户才能使用某些功能。您有责任保护账户安全。
            
            3. 用户行为
            您承诺不会利用本服务从事违法违规活动。
            
            4. 知识产权
            本应用的所有内容均受知识产权法保护。
            
            5. 免责声明
            本应用按"现状"提供服务，不承担任何明示或暗示的担保责任。
            
            6. 协议修改
            我们保留随时修改本协议的权利，修改后的协议将在应用内公布。
            
            7. 法律适用
            本协议适用中华人民共和国法律。
            
            如有疑问，请联系我们的客服团队。
            
            最后更新时间：2024年12月
        """.trimIndent()
    }
}