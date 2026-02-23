package io.legado.app.ui.book.import.wifi

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.EventBus
import io.legado.app.databinding.ActivityWifiTransferBinding
import io.legado.app.service.WebService
import io.legado.app.utils.NetworkUtils
import io.legado.app.utils.observeEventSticky
import io.legado.app.utils.sendToClip
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.utils.gone
import io.legado.app.utils.visible

/**
 * WiFi传书页面
 * 用于启动本地Web服务，让用户通过电脑浏览器上传书籍
 */
class WifiTransferActivity : BaseActivity<ActivityWifiTransferBinding>() {

    override val binding by viewBinding(ActivityWifiTransferBinding::inflate)
    
    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, WifiTransferActivity::class.java))
        }
    }
    
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initView()
        observeWebService()
        startWebService()
    }
    
    /**
     * 初始化视图
     */
    private fun initView() {
        // 设置复制按钮点击事件
        binding.btnCopyAddress.setOnClickListener {
            copyAddress()
        }
        
        // 初始状态显示启动中
        binding.tvServiceStatus.text = getString(R.string.wifi_service_starting)
        binding.tvAddress.text = ""
    }
    
    /**
     * 监听WebService状态变化
     */
    private fun observeWebService() {
        observeEventSticky<String>(EventBus.WEB_SERVICE) { hostAddress ->
            updateServiceStatus(hostAddress)
        }
    }
    
    /**
     * 更新服务状态显示
     */
    private fun updateServiceStatus(hostAddress: String) {
        if (WebService.isRun && hostAddress.isNotEmpty() && !hostAddress.contains("不可用")) {
            // 服务已启动
            binding.tvServiceStatus.text = getString(R.string.wifi_service_started)
            binding.tvAddress.text = hostAddress
            binding.tvNetworkError.gone()
            binding.btnCopyAddress.isEnabled = true
        } else if (hostAddress.contains("不可用") || !hasNetworkConnection()) {
            // 网络不可用
            binding.tvServiceStatus.text = getString(R.string.wifi_service_starting)
            binding.tvAddress.text = ""
            binding.tvNetworkError.visible()
            binding.btnCopyAddress.isEnabled = false
        } else {
            // 服务启动中
            binding.tvServiceStatus.text = getString(R.string.wifi_service_starting)
            binding.tvAddress.text = ""
            binding.tvNetworkError.gone()
            binding.btnCopyAddress.isEnabled = false
        }
    }
    
    /**
     * 检查网络连接
     */
    private fun hasNetworkConnection(): Boolean {
        return NetworkUtils.getLocalIPAddress().isNotEmpty()
    }
    
    /**
     * 启动Web服务
     */
    private fun startWebService() {
        if (!hasNetworkConnection()) {
            binding.tvNetworkError.visible()
            toastOnUi(R.string.network_unavailable)
            return
        }
        
        if (!WebService.isRun) {
            WebService.start(this)
        } else {
            // 服务已在运行，直接更新状态
            updateServiceStatus(WebService.hostAddress)
        }
    }
    
    /**
     * 停止Web服务
     */
    private fun stopWebService() {
        if (WebService.isRun) {
            WebService.stop(this)
        }
    }
    
    /**
     * 复制地址到剪贴板
     */
    private fun copyAddress() {
        val address = binding.tvAddress.text.toString()
        if (address.isNotEmpty()) {
            sendToClip(address)
            toastOnUi(R.string.address_copied)
        }
    }
    
    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.wifi_transfer, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }
    
    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_help -> showHelpDialog()
        }
        return super.onCompatOptionsItemSelected(item)
    }
    
    /**
     * 显示书籍添加帮助对话框
     */
    private fun showHelpDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.wifi_transfer_help_title)
            .setMessage(R.string.wifi_transfer_help_content)
            .setPositiveButton(R.string.sure, null)
            .show()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // 页面销毁时停止服务
        stopWebService()
    }
}
