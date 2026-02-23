package io.legado.app.ui.book.read

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.FragmentManager
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.databinding.DialogPasswordBinding
import io.legado.app.lib.theme.accentColor
import io.legado.app.utils.setLayout
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 书籍密码验证对话框
 */
class BookPasswordDialog : BaseDialogFragment(R.layout.dialog_password) {

    companion object {
        const val TAG = "BookPasswordDialog"

        fun show(fragmentManager: FragmentManager, callback: Callback) {
            BookPasswordDialog().apply {
                this.callback = callback
            }.show(fragmentManager, TAG)
        }
    }

    private var callback: Callback? = null
    private val binding by viewBinding(DialogPasswordBinding::bind)

    override fun onStart() {
        super.onStart()
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.setCancelable(false)
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        // 设置图标颜色
        binding.ivLockIcon.setColorFilter(accentColor)
        
        binding.tvCancel.setOnClickListener {
            callback?.onCancel()
            dismissAllowingStateLoss()
        }
        
        binding.tvOk.setOnClickListener {
            val password = binding.etPassword.text?.toString() ?: ""
            if (password.isEmpty()) {
                toastOnUi(R.string.password_empty)
            } else {
                callback?.onPasswordInput(password)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        callback = null
    }

    interface Callback {
        fun onPasswordInput(password: String)
        fun onCancel()
    }
}
