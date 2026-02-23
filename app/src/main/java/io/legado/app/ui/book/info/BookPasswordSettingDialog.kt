package io.legado.app.ui.book.info

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.data.entities.Book
import io.legado.app.databinding.DialogPasswordSettingBinding
import io.legado.app.lib.theme.accentColor
import io.legado.app.utils.setLayout
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.utils.visible

/**
 * 书籍密码设置对话框
 */
class BookPasswordSettingDialog() : BaseDialogFragment(R.layout.dialog_password_setting) {

    private var book: Book? = null
    private var callback: Callback? = null
    private val binding by viewBinding(DialogPasswordSettingBinding::bind)

    constructor(book: Book, callback: Callback) : this() {
        this.book = book
        this.callback = callback
    }

    override fun onStart() {
        super.onStart()
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        val currentBook = book ?: return
        val hasPassword = currentBook.hasPassword()
        
        // 设置图标颜色
        binding.ivLockIcon.setColorFilter(accentColor)
        
        // 设置标题
        binding.tvTitle.text = if (hasPassword) {
            getString(R.string.modify_book_password)
        } else {
            getString(R.string.set_book_password)
        }
        
        // 如果已有密码，显示旧密码输入框和移除按钮
        binding.tilOldPassword.visible(hasPassword)
        binding.tvRemove.visible(hasPassword)
        
        binding.tvRemove.setOnClickListener {
            // 移除密码需要先验证旧密码
            val oldPassword = binding.etOldPassword.text?.toString() ?: ""
            if (oldPassword.isEmpty()) {
                toastOnUi(R.string.please_input_old_password)
                return@setOnClickListener
            }
            if (!currentBook.verifyPassword(oldPassword)) {
                toastOnUi(R.string.old_password_error)
                return@setOnClickListener
            }
            callback?.onPasswordRemoved()
            dismissAllowingStateLoss()
        }
        
        binding.tvCancel.setOnClickListener {
            dismissAllowingStateLoss()
        }
        
        binding.tvOk.setOnClickListener {
            val password = binding.etPassword.text?.toString() ?: ""
            val confirmPassword = binding.etConfirmPassword.text?.toString() ?: ""
            
            // 如果已有密码，需要先验证旧密码
            if (hasPassword) {
                val oldPassword = binding.etOldPassword.text?.toString() ?: ""
                if (oldPassword.isEmpty()) {
                    toastOnUi(R.string.password_empty)
                    return@setOnClickListener
                }
                if (!currentBook.verifyPassword(oldPassword)) {
                    toastOnUi(R.string.old_password_error)
                    return@setOnClickListener
                }
            }
            
            when {
                password.isEmpty() -> {
                    toastOnUi(R.string.password_empty)
                }
                password != confirmPassword -> {
                    toastOnUi(R.string.password_not_match)
                }
                else -> {
                    callback?.onPasswordSet(password)
                    dismissAllowingStateLoss()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        callback = null
    }

    interface Callback {
        fun onPasswordSet(password: String)
        fun onPasswordRemoved()
    }

    companion object {
        const val TAG = "BookPasswordSettingDialog"
    }
}
