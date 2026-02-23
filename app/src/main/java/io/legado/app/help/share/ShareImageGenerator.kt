package io.legado.app.help.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.FileProvider
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.model.ReadBook
import java.io.File
import java.io.FileOutputStream

/**
 * 分享文字图片生成器
 * 将选中的文字生成为精美的图片卡片，用于分享
 */
object ShareImageGenerator {

    private const val CARD_WIDTH = 1080 // 图片宽度（像素）
    private const val APP_NAME = "365小说阅读器"
    private const val APP_URL = "https://open.365reader.com"

    /**
     * 生成分享图片并调用系统分享
     */
    fun shareTextAsImage(context: Context, selectedText: String) {
        val bitmap = generateShareImage(context, selectedText) ?: return
        val file = saveBitmapToCache(context, bitmap) ?: return
        shareImageFile(context, file)
        bitmap.recycle()
    }

    /**
     * 生成分享卡片图片
     */
    private fun generateShareImage(context: Context, selectedText: String): Bitmap? {
        return try {
            val inflater = LayoutInflater.from(context)
            val view = inflater.inflate(R.layout.layout_share_text_card, null)

            // 设置选中的文字
            val tvShareText = view.findViewById<TextView>(R.id.tv_share_text)
            tvShareText.text = selectedText

            // 设置书籍来源信息
            val tvBookSource = view.findViewById<TextView>(R.id.tv_book_source)
            val bookName = ReadBook.book?.name ?: ""
            val chapterTitle = ReadBook.curTextChapter?.title ?: ""
            tvBookSource.text = if (bookName.isNotEmpty()) {
                "——摘自《$bookName》"
            } else {
                ""
            }

            // 设置应用截图（使用应用图标）
            val ivScreenshot = view.findViewById<ImageView>(R.id.iv_app_screenshot)
            ivScreenshot.setImageResource(R.mipmap.ic_launcher)

            // 设置应用名称和网址
            view.findViewById<TextView>(R.id.tv_app_name).text = APP_NAME
            view.findViewById<TextView>(R.id.tv_app_url).text = APP_URL

            // 测量和布局视图
            val widthSpec = View.MeasureSpec.makeMeasureSpec(CARD_WIDTH, View.MeasureSpec.EXACTLY)
            val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            view.measure(widthSpec, heightSpec)
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)

            // 渲染为Bitmap
            val bitmap = Bitmap.createBitmap(
                view.measuredWidth,
                view.measuredHeight,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bitmap)
            view.draw(canvas)
            bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * 保存Bitmap到缓存目录
     */
    private fun saveBitmapToCache(context: Context, bitmap: Bitmap): File? {
        return try {
            val cachePath = File(
                context.externalCacheDir ?: context.cacheDir,
                "share_images"
            )
            if (!cachePath.exists()) cachePath.mkdirs()
            val file = File(cachePath, "share_text_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * 通过系统分享面板分享图片文件
     */
    private fun shareImageFile(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, AppConst.authority, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "分享到"))
    }
}
