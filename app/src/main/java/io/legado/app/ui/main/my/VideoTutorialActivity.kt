package io.legado.app.ui.main.my

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Html
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityVideoTutorialBinding
import io.legado.app.lib.network.ApiClient
import io.legado.app.network.dto.TrainingInfo
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 视频教程页面
 */
class VideoTutorialActivity : BaseActivity<ActivityVideoTutorialBinding>() {

    override val binding by viewBinding(ActivityVideoTutorialBinding::inflate)
    
    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmpty: TextView
    private lateinit var tvError: TextView
    private lateinit var btnRetry: TextView
    
    private val adapter = VideoAdapter()

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.titleBar.setTitle(R.string.video_tutorial)
        initViews()
        loadVideoList()
    }
    
    private fun initViews() {
        recyclerView = binding.rvVideoList
        progressBar = binding.progressBar
        tvEmpty = binding.tvEmpty
        tvError = binding.tvError
        btnRetry = binding.btnRetry
        
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
        
        btnRetry.setOnClickListener { loadVideoList() }
    }
    
    private fun loadVideoList() {
        showLoading()
        
        lifecycleScope.launch {
            try {
                val response = ApiClient.getInstance().getVideoTutorialList()
                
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
     * 视频列表适配器
     */
    inner class VideoAdapter : RecyclerView.Adapter<VideoAdapter.ViewHolder>() {
        
        private val items = mutableListOf<TrainingInfo>()
        
        fun setData(data: List<TrainingInfo>) {
            items.clear()
            items.addAll(data)
            notifyDataSetChanged()
        }
        
        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder {
            val view = android.view.LayoutInflater.from(parent.context)
                .inflate(R.layout.item_video_tutorial, parent, false)
            return ViewHolder(view)
        }
        
        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            
            holder.tvTitle.text = item.title ?: ""
            holder.tvDescription.text = item.description ?: ""
            
            holder.itemView.setOnClickListener {
                // 播放视频
                val videoUrl = item.videoUrl
                if (!videoUrl.isNullOrEmpty()) {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW)
                        intent.setDataAndType(Uri.parse(videoUrl), "video/*")
                        startActivity(intent)
                    } catch (e: Exception) {
                        toastOnUi("无法播放视频")
                    }
                } else {
                    toastOnUi("视频链接为空")
                }
            }
        }
        
        override fun getItemCount(): Int = items.size
        
        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvTitle: TextView = view.findViewById(R.id.tv_video_title)
            val tvDescription: TextView = view.findViewById(R.id.tv_video_description)
            val ivPlay: ImageView = view.findViewById(R.id.iv_play)
        }
    }
}
