package io.legado.app.ui.book.info.edit

import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.data.entities.Book
import io.legado.app.databinding.DialogBookInfoEditBinding
import io.legado.app.utils.setLayout
import io.legado.app.utils.viewbindingdelegate.viewBinding

class BookInfoEditDialog : BaseDialogFragment(R.layout.dialog_book_info_edit) {

    companion object {
        const val TAG = "BookInfoEditDialog"

        fun newInstance(book: Book): BookInfoEditDialog {
            return BookInfoEditDialog().apply {
                arguments = Bundle().apply {
                    putString("bookUrl", book.bookUrl)
                    putString("bookName", book.name)
                    putString("author", book.author)
                    putString("coverUrl", book.getDisplayCover())
                    putString("origin", book.origin)
                    // 保存原始信息用于重置
                    putString("originCoverUrl", book.coverUrl)
                }
            }
        }
    }

    private val binding by viewBinding(DialogBookInfoEditBinding::bind)
    private var callback: Callback? = null
    private var newCoverUrl: String? = null
    private var resetCover = false

    // 从相册选择图片
    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        result.data?.data?.let { uri ->
            newCoverUrl = uri.toString()
            resetCover = false
            val bookName = binding.etBookName.text?.toString()?.trim() ?: ""
            val author = binding.etAuthor.text?.toString()?.trim() ?: ""
            val origin = arguments?.getString("origin")
            binding.ivCover.load(uri.toString(), bookName, author, false, origin)
        }
    }

    interface Callback {
        fun onBookInfoSaved(name: String, author: String, coverUrl: String?, resetCover: Boolean)
    }

    fun setCallback(callback: Callback) {
        this.callback = callback
    }

    override fun onStart() {
        super.onStart()
        setLayout(0.9f, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        initView()
        initEvent()
    }

    private fun initView() {
        arguments?.let { args ->
            val bookName = args.getString("bookName", "")
            val author = args.getString("author", "")
            val coverUrl = args.getString("coverUrl")
            val origin = args.getString("origin")

            binding.etBookName.setText(bookName)
            binding.etAuthor.setText(author)
            binding.ivCover.load(coverUrl, bookName, author, false, origin)
        }
    }

    private fun initEvent() {
        // 点击封面打开相册
        binding.flCover.setOnClickListener {
            openGallery()
        }

        // 重置按钮
        binding.tvReset.setOnClickListener {
            resetToDefault()
        }

        binding.tvCancel.setOnClickListener {
            dismiss()
        }

        binding.tvConfirm.setOnClickListener {
            val name = binding.etBookName.text?.toString()?.trim() ?: ""
            val author = binding.etAuthor.text?.toString()?.trim() ?: ""

            if (name.isEmpty()) {
                binding.etBookName.error = getString(R.string.book_name)
                return@setOnClickListener
            }

            callback?.onBookInfoSaved(name, author, newCoverUrl, resetCover)
            dismiss()
        }
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        intent.type = "image/*"
        pickImageLauncher.launch(intent)
    }

    private fun resetToDefault() {
        arguments?.let { args ->
            val bookName = args.getString("bookName", "")
            val author = args.getString("author", "")
            val originCoverUrl = args.getString("originCoverUrl")
            val origin = args.getString("origin")

            binding.etBookName.setText(bookName)
            binding.etAuthor.setText(author)
            binding.ivCover.load(originCoverUrl, bookName, author, false, origin)

            newCoverUrl = null
            resetCover = true
        }
    }
}
