package io.legado.app.ui.book.toc

import android.content.Context
import android.view.ViewGroup
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.entities.Bookmark
import io.legado.app.databinding.ItemHighlightBinding
import io.legado.app.utils.gone
import splitties.views.onLongClick

class HighlightAdapter(context: Context, val callback: Callback) :
    RecyclerAdapter<Bookmark, ItemHighlightBinding>(context) {

    override fun getViewBinding(parent: ViewGroup): ItemHighlightBinding {
        return ItemHighlightBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemHighlightBinding,
        item: Bookmark,
        payloads: MutableList<Any>
    ) {
        binding.tvChapterName.text = item.chapterName
        binding.tvContent.gone(item.bookText.isEmpty())
        binding.tvContent.text = item.bookText
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemHighlightBinding) {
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
