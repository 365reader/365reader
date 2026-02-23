package io.legado.app.ui.font

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.constant.AppLog
import io.legado.app.databinding.ItemFontBinding
import io.legado.app.utils.*
import java.io.File
import java.net.URLDecoder

class FontAdapter(
    context: Context,
    curFilePath: String,
    curSystemIndex: Int,
    val callBack: CallBack
) : RecyclerAdapter<FileDoc, ItemFontBinding>(context) {

    private val curName = kotlin.runCatching {
        URLDecoder.decode(curFilePath, "utf-8")
    }.getOrNull()?.substringAfterLast(File.separator)

    /** 当前选中的是否是系统字体（无自定义字体路径时为系统字体） */
    val curIsSystemFont = curFilePath.isEmpty()

    /** 当前选中的系统字体索引 */
    val curSystemIndex = curSystemIndex

    override fun getViewBinding(parent: ViewGroup): ItemFontBinding {
        return ItemFontBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemFontBinding,
        item: FileDoc,
        payloads: MutableList<Any>
    ) {
        binding.run {
            val systemIndex = getSystemTypefaceIndex(item)
            if (systemIndex >= 0) {
                // 系统内置字体项
                tvFont.typeface = getSystemTypeface(systemIndex)
                tvFont.text = item.name
                root.setOnClickListener { callBack.onSystemFontSelect(systemIndex) }
                if (curIsSystemFont && curSystemIndex == systemIndex) {
                    ivChecked.visible()
                } else {
                    ivChecked.invisible()
                }
            } else {
                // 自定义字体文件
                kotlin.runCatching {
                    val typeface: Typeface? = if (item.isContentScheme) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.contentResolver
                                .openFileDescriptor(item.uri, "r")?.use {
                                    Typeface.Builder(it.fileDescriptor).build()
                                }
                        } else {
                            Typeface.createFromFile(RealPathUtil.getPath(context, item.uri))
                        }
                    } else {
                        Typeface.createFromFile(item.uri.path!!)
                    }
                    tvFont.typeface = typeface
                }.onFailure {
                    it.printOnDebug()
                    AppLog.put("读取字体 ${item.name} 出错\n${it.localizedMessage}", it, true)
                }
                tvFont.text = item.name
                root.setOnClickListener { callBack.onFontSelect(item) }
                if (!curIsSystemFont && item.name == curName) {
                    ivChecked.visible()
                } else {
                    ivChecked.invisible()
                }
            }
        }
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemFontBinding) {
        holder.itemView.setOnClickListener {
            getItem(holder.layoutPosition)?.let { item ->
                val systemIndex = getSystemTypefaceIndex(item)
                if (systemIndex >= 0) {
                    callBack.onSystemFontSelect(systemIndex)
                } else {
                    callBack.onFontSelect(item)
                }
            }
        }
    }

    interface CallBack {
        fun onFontSelect(docItem: FileDoc)
        fun onSystemFontSelect(index: Int)
    }

    companion object {
        private const val SYSTEM_FONT_SCHEME = "system"

        fun getSystemTypefaceIndex(item: FileDoc): Int {
            return if (item.uri.scheme == SYSTEM_FONT_SCHEME) {
                item.uri.host?.toIntOrNull() ?: -1
            } else {
                -1
            }
        }

        fun getSystemTypeface(index: Int): Typeface {
            return when (index) {
                1 -> Typeface.SERIF
                2 -> Typeface.MONOSPACE
                else -> Typeface.SANS_SERIF
            }
        }

        fun createSystemFontItem(name: String, index: Int): FileDoc {
            return FileDoc(
                name = name,
                isDir = false,
                size = 0,
                lastModified = 0,
                uri = Uri.parse("$SYSTEM_FONT_SCHEME://$index")
            )
        }
    }
}