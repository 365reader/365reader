package io.legado.app.ui.main.bookshelf

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.webkit.WebView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.lib.network.ApiClient
import io.legado.app.network.dto.TrainingInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 书籍添加说明对话框
 * 显示书籍添加说明列表，支持HTML富文本
 */
class BookGuideDialog(
    context: Context,
    private val scope: CoroutineScope
) : Dialog(context) {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmpty: TextView
    private lateinit var tvError: TextView
    private lateinit var btnRetry: TextView
    
    private val adapter = BookGuideAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_book_guide)
        
        // 设置对话框宽度为屏幕宽度的95%
        window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.95).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        
        initViews()
        loadBookGuideList()
    }
    
    private fun initViews() {
        findViewById<ImageView>(R.id.iv_close)?.setOnClickListener { dismiss() }
        findViewById<TextView>(R.id.tv_title)?.text = context.getString(R.string.book_guide)
        
        recyclerView = findViewById(R.id.rv_list)
        progressBar = findViewById(R.id.progress_bar)
        tvEmpty = findViewById(R.id.tv_empty)
        tvError = findViewById(R.id.tv_error)
        btnRetry = findViewById(R.id.btn_retry)
        
        recyclerView.layoutManager = LinearLayoutManager(context)
        recyclerView.adapter = adapter
        
        btnRetry.setOnClickListener { loadBookGuideList() }
    }
    
    private fun loadBookGuideList() {
        showLoading()
        
        scope.launch {
            try {
                val response = ApiClient.getInstance().getBookGuideList()
                
                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse?.isSuccess() == true && apiResponse.data != null) {
                            val list = apiResponse.data
                            if (list.isNotEmpty()) {
                                showContent(list)
                            } else {
                                showEmpty()
                            }
                        } else {
                            showError(apiResponse?.message ?: "加载失败")
                        }
                    } else {
                        showError("网络请求失败")
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    showError("加载失败: ${e.message}")
                }
            }
        }
    }
    
    private fun showLoading() {
        progressBar.visibility = View.VISIBLE
        recyclerView.visibility = View.GONE
        tvEmpty.visibility = View.GONE
        tvError.visibility = View.GONE
        btnRetry.visibility = View.GONE
    }
    
    private fun showContent(list: List<TrainingInfo>) {
        progressBar.visibility = View.GONE
        recyclerView.visibility = View.VISIBLE
        tvEmpty.visibility = View.GONE
        tvError.visibility = View.GONE
        btnRetry.visibility = View.GONE
        adapter.setData(list)
    }
    
    private fun showEmpty() {
        progressBar.visibility = View.GONE
        recyclerView.visibility = View.GONE
        tvEmpty.visibility = View.VISIBLE
        tvError.visibility = View.GONE
        btnRetry.visibility = View.GONE
    }
    
    private fun showError(message: String) {
        progressBar.visibility = View.GONE
        recyclerView.visibility = View.GONE
        tvEmpty.visibility = View.GONE
        tvError.visibility = View.VISIBLE
        tvError.text = message
        btnRetry.visibility = View.VISIBLE
    }
    
    /**
     * 书籍添加说明列表适配器
     */
    inner class BookGuideAdapter : RecyclerView.Adapter<BookGuideAdapter.ViewHolder>() {
        
        private val items = mutableListOf<TrainingInfo>()
        private val expandedPositions = mutableSetOf<Int>()
        
        fun setData(data: List<TrainingInfo>) {
            items.clear()
            items.addAll(data)
            expandedPositions.clear()
            notifyDataSetChanged()
        }
        
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_book_guide, parent, false)
            return ViewHolder(view)
        }
        
        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            val isExpanded = expandedPositions.contains(position)
            
            holder.tvTitle.text = item.title ?: ""
            
            // 使用WebView显示HTML富文本内容
            val htmlContent = item.content ?: ""
            if (isExpanded && htmlContent.isNotEmpty()) {
                holder.webView.visibility = View.VISIBLE
                holder.webView.loadDataWithBaseURL(
                    null,
                    wrapHtmlContent(htmlContent),
                    "text/html",
                    "UTF-8",
                    null
                )
            } else {
                holder.webView.visibility = View.GONE
            }
            
            holder.ivArrow.rotation = if (isExpanded) 180f else 0f
            
            holder.headerLayout.setOnClickListener {
                val pos = holder.adapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    if (expandedPositions.contains(pos)) {
                        expandedPositions.remove(pos)
                    } else {
                        expandedPositions.add(pos)
                    }
                    notifyItemChanged(pos)
                }
            }
        }
        
        override fun getItemCount(): Int = items.size
        
        /**
         * 包装HTML内容，添加基础样式
         */
        private fun wrapHtmlContent(content: String): String {
            return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <style>
                        body {
                            font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
                            font-size: 14px;
                            line-height: 1.6;
                            color: #333;
                            padding: 8px;
                            margin: 0;
                            word-wrap: break-word;
                        }
                        h1, h2, h3, h4, h5, h6 {
                            margin-top: 12px;
                            margin-bottom: 8px;
                        }
                        p {
                            margin: 8px 0;
                        }
                        ul, ol {
                            padding-left: 20px;
                            margin: 8px 0;
                        }
                        li {
                            margin: 4px 0;
                        }
                        a {
                            color: #4A90D9;
                        }
                        img {
                            max-width: 100%;
                            height: auto;
                        }
                        code {
                            background-color: #f5f5f5;
                            padding: 2px 4px;
                            border-radius: 3px;
                            font-size: 13px;
                        }
                        pre {
                            background-color: #f5f5f5;
                            padding: 10px;
                            border-radius: 5px;
                            overflow-x: auto;
                        }
                    </style>
                </head>
                <body>
                    $content
                </body>
                </html>
            """.trimIndent()
        }
        
        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val headerLayout: LinearLayout = view.findViewById(R.id.header_layout)
            val tvTitle: TextView = view.findViewById(R.id.tv_title)
            val ivArrow: ImageView = view.findViewById(R.id.iv_arrow)
            val webView: WebView = view.findViewById(R.id.web_view)
            
            init {
                // 配置WebView
                webView.settings.apply {
                    javaScriptEnabled = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                }
                webView.setBackgroundColor(0x00000000)
            }
        }
    }
}
