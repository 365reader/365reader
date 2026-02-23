package io.legado.app.ui.main.my

import android.app.Dialog
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.text.Html
import android.text.method.LinkMovementMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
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
 * 帮助对话框
 * 显示常见疑问列表
 */
class HelpDialog(
    context: Context,
    private val scope: CoroutineScope
) : Dialog(context) {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmpty: TextView
    private lateinit var tvError: TextView
    private lateinit var btnRetry: TextView
    
    private val adapter = FaqAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setContentView(R.layout.dialog_help)
        
        // 设置对话框宽度为屏幕宽度的95%
        window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.95).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        
        initViews()
        loadFaqList()
    }
    
    private fun initViews() {
        findViewById<ImageView>(R.id.iv_close)?.setOnClickListener { dismiss() }
        
        recyclerView = findViewById(R.id.rv_faq_list)
        progressBar = findViewById(R.id.progress_bar)
        tvEmpty = findViewById(R.id.tv_empty)
        tvError = findViewById(R.id.tv_error)
        btnRetry = findViewById(R.id.btn_retry)
        
        recyclerView.layoutManager = LinearLayoutManager(context)
        recyclerView.adapter = adapter
        
        btnRetry.setOnClickListener { loadFaqList() }
    }
    
    private fun loadFaqList() {
        showLoading()
        
        scope.launch {
            try {
                val response = ApiClient.getInstance().getFaqList()
                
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
     * FAQ列表适配器
     */
    inner class FaqAdapter : RecyclerView.Adapter<FaqAdapter.ViewHolder>() {
        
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
                .inflate(R.layout.item_faq, parent, false)
            return ViewHolder(view)
        }
        
        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            val isExpanded = expandedPositions.contains(position)
            
            holder.tvTitle.text = item.title ?: ""
            
            // 解析HTML富文本内容
            val htmlContent = item.content ?: ""
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                holder.tvContent.text = Html.fromHtml(htmlContent, Html.FROM_HTML_MODE_COMPACT)
            } else {
                @Suppress("DEPRECATION")
                holder.tvContent.text = Html.fromHtml(htmlContent)
            }
            holder.tvContent.movementMethod = LinkMovementMethod.getInstance()
            
            holder.tvContent.visibility = if (isExpanded) View.VISIBLE else View.GONE
            holder.ivArrow.rotation = if (isExpanded) 180f else 0f
            
            holder.itemView.setOnClickListener {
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
        
        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvTitle: TextView = view.findViewById(R.id.tv_faq_title)
            val tvContent: TextView = view.findViewById(R.id.tv_faq_content)
            val ivArrow: ImageView = view.findViewById(R.id.iv_arrow)
        }
    }
}
