package io.legado.app.ui.book.bookmark

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.TextPaint
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.utils.dpToPx
import io.legado.app.utils.spToPx
import splitties.init.appCtx

class BookmarkDecoration(val adapter: BookmarkAdapter) : RecyclerView.ItemDecoration() {

    private val headerLeft = 16f.dpToPx()
    private val headerHeight = 44f.dpToPx()
    private val headerMarginBottom = 6f.dpToPx() // 头部和卡片之间的间距
    private val iconSize = 6f.dpToPx()
    private val iconMarginEnd = 10f.dpToPx()
    
    // 总的偏移量 = 头部高度 + 底部间距
    private val totalOffset = headerHeight + headerMarginBottom

    private val headerPaint = Paint().apply {
        color = appCtx.backgroundColor
    }
    
    private val iconPaint = Paint().apply {
        color = appCtx.accentColor
        isAntiAlias = true
    }
    
    private val textPaint = TextPaint().apply {
        textSize = 15f.spToPx()
        color = appCtx.accentColor
        isAntiAlias = true
        isFakeBoldText = true
    }
    private val textRect = Rect()
    private val iconRect = RectF()

    override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val count = parent.childCount
        for (i in 0 until count) {
            val view = parent.getChildAt(i)
            val position = parent.getChildLayoutPosition(view)
            if (position < 0) continue
            
            val isHeader = adapter.isItemHeader(position)
            if (isHeader) {
                // 获取 view 的 layoutParams 来得到 margin
                val lp = view.layoutParams as RecyclerView.LayoutParams
                // 卡片的实际顶部位置（不含margin）
                val cardTop = view.top - lp.topMargin
                // 头部绘制区域：从 cardTop 往上 totalOffset 的位置开始
                val top = cardTop - totalOffset
                val bottom = cardTop - headerMarginBottom
                drawHeader(c, adapter.getHeaderText(position), 0f, top, parent.width.toFloat(), bottom)
            }
        }
    }

    override fun onDrawOver(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val layoutManager = parent.layoutManager as? LinearLayoutManager ?: return
        val firstVisiblePosition = layoutManager.findFirstVisibleItemPosition()
        if (firstVisiblePosition < 0) return
        
        val firstView = parent.findViewHolderForAdapterPosition(firstVisiblePosition)?.itemView ?: return
        val headerText = adapter.getHeaderText(firstVisiblePosition)
        
        // 检查下一个item是否是新分组的头部
        val nextPosition = firstVisiblePosition + 1
        val isNextHeader = nextPosition < adapter.itemCount && adapter.isItemHeader(nextPosition)
        
        if (isNextHeader) {
            // 如果下一个是新分组，悬浮头部需要被推上去
            val nextView = parent.findViewHolderForAdapterPosition(nextPosition)?.itemView
            if (nextView != null) {
                val nextLp = nextView.layoutParams as RecyclerView.LayoutParams
                val nextCardTop = nextView.top - nextLp.topMargin
                val nextHeaderTop = nextCardTop - totalOffset
                if (nextHeaderTop < headerHeight) {
                    // 悬浮头部被推上去
                    val top = nextHeaderTop - headerHeight
                    drawHeader(c, headerText, 0f, top, parent.width.toFloat(), top + headerHeight)
                    return
                }
            }
        }
        
        // 正常显示悬浮头部
        drawHeader(c, headerText, 0f, 0f, parent.width.toFloat(), headerHeight)
    }
    
    private fun drawHeader(c: Canvas, text: String, left: Float, top: Float, right: Float, bottom: Float) {
        // 绘制背景
        c.drawRect(left, top, right, bottom, headerPaint)
        
        // 计算文字位置
        textPaint.getTextBounds(text, 0, text.length, textRect)
        val centerY = top + (bottom - top) / 2
        
        // 绘制圆点图标
        iconRect.set(
            headerLeft,
            centerY - iconSize / 2,
            headerLeft + iconSize,
            centerY + iconSize / 2
        )
        c.drawOval(iconRect, iconPaint)
        
        // 绘制文字
        c.drawText(
            text,
            headerLeft + iconSize + iconMarginEnd,
            centerY + textRect.height() / 2,
            textPaint
        )
    }

    override fun getItemOffsets(
        outRect: Rect,
        view: View,
        parent: RecyclerView,
        state: RecyclerView.State
    ) {
        val position = parent.getChildLayoutPosition(view)
        val isHeader = adapter.isItemHeader(position)
        if (isHeader) {
            outRect.top = totalOffset.toInt()
        }
    }

}
