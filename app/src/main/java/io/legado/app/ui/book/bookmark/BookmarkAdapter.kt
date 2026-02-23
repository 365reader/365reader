package io.legado.app.ui.book.bookmark

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.entities.Bookmark
import io.legado.app.databinding.ItemBookmarkBinding
import splitties.views.onClick
import splitties.views.onLongClick

class BookmarkAdapter(context: Context, val callback: Callback) :
    RecyclerAdapter<Bookmark, ItemBookmarkBinding>(context) {

    override fun getViewBinding(parent: ViewGroup): ItemBookmarkBinding {
        return ItemBookmarkBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemBookmarkBinding,
        item: Bookmark,
        payloads: MutableList<Any>
    ) {
        when (item.type) {
            Bookmark.TYPE_HIGHLIGHT -> {
                binding.ivIcon.setImageResource(R.drawable.ic_highlight)
                binding.ivIcon.setColorFilter(ContextCompat.getColor(context, R.color.highlight_color))
                binding.flIcon.setBackgroundResource(R.drawable.bg_bookmark_icon_highlight)
                binding.tvTypeTag.text = "划线"
                binding.tvTypeTag.setTextColor(ContextCompat.getColor(context, R.color.highlight_color))
                binding.tvTypeTag.setBackgroundResource(R.drawable.bg_bookmark_tag_highlight)
                if (item.bookText.isNotEmpty()) {
                    binding.tvContent.setBackgroundResource(R.drawable.bg_bookmark_content_highlight)
                }
            }
            Bookmark.TYPE_NOTE -> {
                binding.ivIcon.setImageResource(R.drawable.ic_note)
                binding.ivIcon.setColorFilter(ContextCompat.getColor(context, R.color.note_color))
                binding.flIcon.setBackgroundResource(R.drawable.bg_bookmark_icon_note)
                binding.tvTypeTag.text = "笔记"
                binding.tvTypeTag.setTextColor(ContextCompat.getColor(context, R.color.note_color))
                binding.tvTypeTag.setBackgroundResource(R.drawable.bg_bookmark_tag_note)
                if (item.content.isNotEmpty()) {
                    binding.tvContent.setBackgroundResource(R.drawable.bg_bookmark_content_note)
                }
            }
            else -> {
                binding.ivIcon.setImageResource(R.drawable.ic_bookmark)
                binding.ivIcon.setColorFilter(ContextCompat.getColor(context, R.color.accent))
                binding.flIcon.setBackgroundResource(R.drawable.bg_bookmark_icon)
                binding.tvTypeTag.text = "书签"
                binding.tvTypeTag.setTextColor(ContextCompat.getColor(context, R.color.accent))
                binding.tvTypeTag.setBackgroundResource(R.drawable.bg_bookmark_tag)
                if (item.content.isNotEmpty()) {
                    binding.tvContent.setBackgroundResource(R.drawable.bg_bookmark_content)
                }
            }
        }

        binding.tvChapterName.text = item.chapterName

        // 书籍文本/位置
        if (item.bookText.isEmpty()) {
            binding.tvBookText.visibility = View.GONE
        } else {
            binding.tvBookText.visibility = View.VISIBLE
            binding.tvBookText.text = item.bookText
        }

        // 内容区域
        if (item.type == Bookmark.TYPE_NOTE) {
            // 笔记：显示笔记内容
            if (item.content.isEmpty()) {
                binding.tvContent.visibility = View.GONE
            } else {
                binding.tvContent.visibility = View.VISIBLE
                binding.tvContent.text = "✏️ ${item.content}"
            }
        } else {
            if (item.content.isEmpty()) {
                binding.tvContent.visibility = View.GONE
            } else {
                binding.tvContent.visibility = View.VISIBLE
                binding.tvContent.text = item.content
            }
        }
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemBookmarkBinding) {
        binding.root.onClick {
            getItemByLayoutPosition(holder.layoutPosition)?.let {
                callback.onItemClick(it, holder.layoutPosition)
            }
        }
        binding.root.onLongClick {
            getItemByLayoutPosition(holder.layoutPosition)?.let {
                callback.onItemLongClick(it, holder.layoutPosition)
            }
        }
    }

    fun getHeaderText(position: Int): String {
        return with(getItem(position)) {
            "${this?.bookName ?: ""}(${this?.bookAuthor ?: ""})"
        }
    }

    fun isItemHeader(position: Int): Boolean {
        if (position == 0) return true
        val lastItem = getItem(position - 1)
        val curItem = getItem(position)
        return !(lastItem?.bookName == curItem?.bookName
                && lastItem?.bookAuthor == curItem?.bookAuthor)
    }

    interface Callback {
        fun onItemClick(bookmark: Bookmark, position: Int)
        fun onItemLongClick(bookmark: Bookmark, position: Int)
    }

}
