package io.legado.app.ui.login

import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import io.legado.app.R
import io.legado.app.lib.theme.primaryColor

/**
 * 手机号授权对话框
 * 询问用户是否同意授权获取手机号
 */
class PhoneAuthDialog : DialogFragment() {

    private var onResultCallback: ((Boolean) -> Unit)? = null

    companion object {
        fun newInstance(onResult: (Boolean) -> Unit): PhoneAuthDialog {
            return PhoneAuthDialog().apply {
                onResultCallback = onResult
            }
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return AlertDialog.Builder(requireContext())
            .setTitle("手机号授权")
            .setMessage("为了提供更好的服务，我们希望获取您的手机号用于账号绑定。您可以选择同意或跳过此步骤。")
            .setPositiveButton("@string/agree") { _, _ ->
                onResultCallback?.invoke(true)
            }
            .setNegativeButton("跳过") { _, _ ->
                onResultCallback?.invoke(false)
            }
            .setCancelable(false)
            .create()
            .apply {
                // 设置按钮颜色
                setOnShowListener {
                    getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(primaryColor)
                    getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(primaryColor)
                }
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        onResultCallback = null
    }
}