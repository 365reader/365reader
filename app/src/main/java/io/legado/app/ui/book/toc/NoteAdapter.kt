package io.legado.app.ui.book.toc

import android.content.Context
import android.view.ViewGroup
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.entities.Bookmark
import io.legado.app.databinding.ItemNoteBinding
import io.legado.app.utils.gone
import io.legado.app.utils.visible
import splitties.views.onLongClick

class NoteAdapter(context: Context, val callback: Callback) :
    RecyclerAdapter<Bookmark, ItemNoteBinding>(context) {

    override fun getViewBinding(parent: ViewGroup): ItemNoteBinding {
        return ItemNoteBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemNoteBinding,
        item: Bookmark,
        payloads: MutableList<Any>
    ) {
        binding.tvChapterName.text = item.chapterName
        if (item.bookText.isEmpty()) {
            binding.tvBookText.gone()
        } else {
            binding.tvBookText.visible()
            binding.tvBookText.text = item.bookText
        }
        if (item.content.isEmpty()) {
            binding.tvNoteContent.gone()
        } else {
            binding.tvNoteContent.visible()
            binding.tvNoteContent.text = "✏️ ${item.content}"
        }
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemNoteBinding) {
        binding.root.setOnClickListener {
            getItem(holder.layoutPosition)?.let { bookmark ->
                callback.onClick(bookmark)
            }
        }
        binding.root.onLongClick {
            getItem(holder.layoutPosition)?.let { bookmark ->
                callback.onLongClick(bookmark, holder.layoutPosition)
            }
        }
    }

    interface Callback {
        fun onClick(bookmark: Bookmark)
        fun onLongClick(bookmark: Bookmark, pos: Int)
    }
}
