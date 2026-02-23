package io.legado.app.ui.vip

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityVipPurchaseBinding
import io.legado.app.lib.auth.AuthManager
import io.legado.app.lib.network.ApiClient
import io.legado.app.lib.wechat.WechatPayManager
import io.legado.app.lib.wechat.WechatPayResult
import io.legado.app.lib.alipay.AlipayManager
import io.legado.app.lib.alipay.AlipayResult
import io.legado.app.lib.alipay.AlipayAvailability
import io.legado.app.network.dto.VipConfig
import io.legado.app.network.dto.WechatUserInfo
import io.legado.app.network.exception.TokenExpiredException
import io.legado.app.ui.login.WechatLoginActivity
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 会员购买页面
 * 展示用户会员状态和所有可用的会员套餐
 */
class VipPurchaseActivity : BaseActivity<ActivityVipPurchaseBinding>() {

    override val binding by viewBinding(ActivityVipPurchaseBinding::inflate)
    
    private val viewModel by lazy { VipPurchaseViewModel() }
    private val payManager by lazy { WechatPayManager.getInstance(this) }
    private val alipayManager by lazy { AlipayManager.getInstance(this) }
    private val authManager by lazy { AuthManager.getInstance(this) }
    private lateinit var adapter: VipConfigAdapter
    
    private var selectedPayType: String = PAY_TYPE_ALIPAY
    private var isUserLoggedIn: Boolean = false
    
    companion object {
        const val PAY_TYPE_WECHAT = "wechat"
        const val PAY_TYPE_ALIPAY = "alipay"
        
        fun start(context: Context) {
            context.startActivity(Intent(context, VipPurchaseActivity::class.java))
        }
    }
    
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        android.util.Log.d("VipPurchase", "onActivityCreated 开始执行")
        setupTitleBar()
        setupPayTypeSelection()
        setupRecyclerView()
        loadUserMemberInfo()
        loadVipConfigs()
        android.util.Log.d("VipPurchase", "onActivityCreated 执行完成")
    }
    
    private fun setupTitleBar() {
        // TitleBar 会自动处理返回按钮
    }

    /**
     * 加载用户会员信息
     * 如果已登录，调用 auth/wechat/userinfo 接口获取会员信息
     * 如果未登录，显示未登录提示
     */
    private fun loadUserMemberInfo() {
        android.util.Log.d("VipPurchase", "========== loadUserMemberInfo 开始 ==========")
        lifecycleScope.launch {
            try {
                // 检查是否已登录
                isUserLoggedIn = authManager.isLoggedIn()
                android.util.Log.d("VipPurchase", "isLoggedIn: $isUserLoggedIn")
                
                if (!isUserLoggedIn) {
                    android.util.Log.d("VipPurchase", "用户未登录，调用 showNotLoggedInStatus()")
                    showNotLoggedInStatus()
                    return@launch
                }
                
                // 已登录，调用接口获取用户信息
                android.util.Log.d("VipPurchase", "用户已登录，开始调用 getCurrentUserInfo 接口")
                val response = ApiClient.getInstance().getCurrentUserInfo()
                android.util.Log.d("VipPurchase", "HTTP响应: isSuccessful=${response.isSuccessful}, code=${response.code()}")
                
                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    android.util.Log.d("VipPurchase", "API响应: code=${apiResponse?.code}, message=${apiResponse?.message}")
                    android.util.Log.d("VipPurchase", "API响应 data: ${apiResponse?.data}")
                    
                    if (apiResponse?.isSuccess() == true && apiResponse.data != null) {
                        val userInfo = apiResponse.data
                        android.util.Log.d("VipPurchase", "用户信息详情:")
                        android.util.Log.d("VipPurchase", "  - isVip: ${userInfo.isVip}")
                        android.util.Log.d("VipPurchase", "  - memberType: ${userInfo.memberType}")
                        android.util.Log.d("VipPurchase", "  - memberTypeName: ${userInfo.memberTypeName}")
                        android.util.Log.d("VipPurchase", "  - memberLevel: ${userInfo.memberLevel}")
                        android.util.Log.d("VipPurchase", "  - vipExpireTime: ${userInfo.vipExpireTime}")
                        android.util.Log.d("VipPurchase", "  - isVipMember(): ${userInfo.isVipMember()}")
                        
                        // 和MyFragment保持完全一致的判断逻辑
                        if (userInfo.isVipMember()) {
                            android.util.Log.d("VipPurchase", "判断结果: 是VIP会员，调用 showVipStatus()")
                            showVipStatus(userInfo)
                        } else {
                            android.util.Log.d("VipPurchase", "判断结果: 非VIP会员，调用 showNonVipStatus()")
                            showNonVipStatus()
                        }
                    } else if (apiResponse?.isTokenExpired() == true) {
                        android.util.Log.d("VipPurchase", "Token已过期")
                        isUserLoggedIn = false
                        showNotLoggedInStatus()
                    } else {
                        android.util.Log.d("VipPurchase", "API返回失败或data为空，调用 showNonVipStatus()")
                        showNonVipStatus()
                    }
                } else {
                    android.util.Log.d("VipPurchase", "HTTP请求失败: ${response.code()}")
                    if (response.code() == 401) {
                        isUserLoggedIn = false
                        showNotLoggedInStatus()
                    } else {
                        showNonVipStatus()
                    }
                }
            } catch (e: com.google.gson.JsonSyntaxException) {
                android.util.Log.e("VipPurchase", "JSON解析错误: ${e.message}", e)
                isUserLoggedIn = false
                showNotLoggedInStatus()
            } catch (e: Exception) {
                android.util.Log.e("VipPurchase", "异常: ${e.message}", e)
                e.printStackTrace()
                showNonVipStatus()
            }
            android.util.Log.d("VipPurchase", "========== loadUserMemberInfo 结束 ==========")
        }
    }
    
    /**
     * 更新会员信息UI - 保留此方法以兼容其他调用
     */
    private fun updateMemberInfoUI(userInfo: WechatUserInfo) {
        if (userInfo.isVipMember()) {
            showVipStatus(userInfo)
        } else {
            showNonVipStatus()
        }
    }
    
    /**
     * 显示未登录状态
     */
    private fun showNotLoggedInStatus() {
        binding.ivVipBadge.visibility = View.GONE
        binding.tvMemberStatus.text = "未登录"
        binding.tvVipLevelTag.visibility = View.GONE
        binding.layoutVipInfo.visibility = View.GONE
        binding.tvNonVipTip.visibility = View.VISIBLE
        binding.tvNonVipTip.text = "请先登录，登录后可购买会员"
    }
    
    /**
     * 显示会员状态 - 和MyFragment保持一致
     */
    private fun showVipStatus(userInfo: WechatUserInfo) {
        binding.ivVipBadge.visibility = View.VISIBLE
        
        // 显示会员类型名称和等级 - 和MyFragment完全一致
        val typeName = userInfo.getMemberTypeNameValue()
        val level = userInfo.getMemberLevelValue()
        binding.tvMemberStatus.text = buildString {
            append(typeName)
            if (level > 0) append(" · Lv$level")
        }
        
        // 显示会员等级标签
        if (level > 0) {
            binding.tvVipLevelTag.visibility = View.VISIBLE
            binding.tvVipLevelTag.text = "Lv$level"
        } else {
            binding.tvVipLevelTag.visibility = View.VISIBLE
            binding.tvVipLevelTag.text = "VIP"
        }
        
        // 显示会员信息区域，隐藏非会员提示
        binding.layoutVipInfo.visibility = View.VISIBLE
        binding.tvNonVipTip.visibility = View.GONE
        
        // 显示到期时间 - 和MyFragment一致的格式
        val expireDate = userInfo.vipExpireTime?.substringBefore("T") ?: ""
        binding.tvExpireValue.text = if (expireDate.isNotEmpty()) expireDate else "--"
        
        // 计算剩余天数
        val remainingDays = calculateRemainingDays(userInfo.vipExpireTime)
        if (remainingDays > 0) {
            binding.tvRemainingDaysValue.text = "${remainingDays}天"
            if (remainingDays <= 7) {
                binding.tvRemainingDaysValue.setTextColor(
                    resources.getColor(android.R.color.holo_orange_light, null)
                )
            }
        } else {
            binding.tvRemainingDaysValue.text = "--"
        }
    }
    
    /**
     * 显示非会员状态
     */
    private fun showNonVipStatus() {
        binding.ivVipBadge.visibility = View.GONE
        binding.tvMemberStatus.text = "普通用户"
        binding.tvVipLevelTag.visibility = View.GONE
        binding.layoutVipInfo.visibility = View.GONE
        binding.tvNonVipTip.visibility = View.VISIBLE
        binding.tvNonVipTip.text = "开通会员，享受无广告阅读体验"
    }
    
    /**
     * 计算剩余天数
     */
    private fun calculateRemainingDays(expireTime: String?): Long {
        if (expireTime.isNullOrBlank()) return 0
        return try {
            val formats = listOf(
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()),
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()),
                SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            )
            var expireDate: java.util.Date? = null
            for (format in formats) {
                try {
                    expireDate = format.parse(expireTime)
                    if (expireDate != null) break
                } catch (e: Exception) { continue }
            }
            if (expireDate != null) {
                val diff = expireDate.time - System.currentTimeMillis()
                if (diff > 0) diff / (1000 * 60 * 60 * 24) else 0
            } else 0
        } catch (e: Exception) { 0 }
    }

    private fun setupPayTypeSelection() {
        binding.radioGroupPayType.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.radio_wechat_pay -> {
                    toastOnUi("微信支付功能暂未开放")
                    binding.radioAlipay.isChecked = true
                    selectedPayType = PAY_TYPE_ALIPAY
                }
                R.id.radio_alipay -> {
                    selectedPayType = PAY_TYPE_ALIPAY
                    checkAlipayAvailability()
                }
            }
        }
    }
    
    private fun checkAlipayAvailability() {
        when (alipayManager.isAlipayAvailable()) {
            AlipayAvailability.NOT_INSTALLED -> toastOnUi("未安装支付宝，将使用网页支付")
            AlipayAvailability.VERSION_TOO_LOW -> toastOnUi("支付宝版本过低，请升级支付宝")
            else -> { }
        }
    }
    
    private fun setupRecyclerView() {
        adapter = VipConfigAdapter { config -> onConfigSelected(config) }
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
    }
    
    private fun loadVipConfigs() {
        binding.refreshLayout.isRefreshing = true
        lifecycleScope.launch {
            try {
                val configs = viewModel.loadVipConfigs()
                adapter.setData(configs)
                if (configs.isEmpty()) toastOnUi("暂无可用的会员套餐")
            } catch (e: Exception) {
                if (e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.SocketTimeoutException) {
                    toastOnUi("网络异常，请连接网络稍后再试")
                } else {
                    toastOnUi("加载失败: ${e.message}")
                }
            } finally {
                binding.refreshLayout.isRefreshing = false
            }
        }
        binding.refreshLayout.setOnRefreshListener {
            loadUserMemberInfo()
            loadVipConfigs()
        }
    }
    
    private fun onConfigSelected(config: VipConfig) {
        // 检查是否已登录
        if (!isUserLoggedIn) {
            toastOnUi("请先登录后再购买会员")
            navigateToLogin()
            return
        }
        createOrderAndPay(config)
    }

    private fun createOrderAndPay(config: VipConfig) {
        lifecycleScope.launch {
            try {
                binding.refreshLayout.isRefreshing = true
                val order = viewModel.createOrder(config.id, selectedPayType)
                toastOnUi("订单创建成功")
                
                when (selectedPayType) {
                    PAY_TYPE_WECHAT -> {
                        val payParams = viewModel.getPayParams(order.orderNo)
                        val payResult = payManager.pay(payParams)
                        handleWechatPayResult(payResult, order.orderNo)
                    }
                    PAY_TYPE_ALIPAY -> {
                        val orderInfo = viewModel.getAlipayParams(order.orderNo)
                        val payResult = alipayManager.pay(orderInfo)
                        handleAlipayResult(payResult, order.orderNo)
                    }
                }
            } catch (e: TokenExpiredException) {
                toastOnUi(e.message ?: "登录信息已过期，请重新登录")
                navigateToLogin()
            } catch (e: Exception) {
                if (e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.SocketTimeoutException) {
                    toastOnUi("网络异常，请连接网络稍后再试")
                } else {
                    toastOnUi("操作失败: ${e.message}")
                }
            } finally {
                binding.refreshLayout.isRefreshing = false
            }
        }
    }
    
    private fun navigateToLogin() {
        WechatLoginActivity.start(this, showGuestMode = false)
    }

    private fun handleWechatPayResult(result: WechatPayResult, orderNo: String) {
        when (result) {
            is WechatPayResult.Success -> {
                toastOnUi("支付成功")
                refreshMemberStatusAndFinish(orderNo)
            }
            is WechatPayResult.Cancel -> toastOnUi("已取消支付")
            is WechatPayResult.Error -> toastOnUi("支付失败: ${result.errorMsg}")
        }
    }
    
    private fun handleAlipayResult(result: AlipayResult, orderNo: String) {
        when (result) {
            is AlipayResult.Success -> {
                toastOnUi("支付成功")
                refreshMemberStatusAndFinish(orderNo)
            }
            is AlipayResult.Processing -> {
                toastOnUi("支付处理中，请稍后查看订单状态")
                refreshMemberStatusAndFinish(orderNo)
            }
            is AlipayResult.Cancel -> toastOnUi("已取消支付")
            is AlipayResult.Error -> toastOnUi("支付失败: ${result.errorMsg}")
        }
    }
    
    private fun refreshMemberStatusAndFinish(orderNo: String) {
        lifecycleScope.launch {
            try {
                kotlinx.coroutines.delay(2000)
                val order = viewModel.getOrder(orderNo)
                if (order.isPaid()) {
                    toastOnUi("会员已开通")
                    sendBroadcast(Intent("io.legado.app.VIP_STATUS_CHANGED"))
                    finish()
                } else {
                    toastOnUi("支付处理中，请稍后查看订单状态")
                }
            } catch (e: Exception) {
                if (e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.SocketTimeoutException) {
                    toastOnUi("网络异常，请连接网络稍后再试")
                } else {
                    toastOnUi("查询订单失败: ${e.message}")
                }
            }
        }
    }
    
    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.vip_purchase, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }
    
    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_my_orders -> VipOrdersActivity.start(this)
            R.id.menu_help -> showHelpDialog()
        }
        return super.onCompatOptionsItemSelected(item)
    }
    
    private fun showHelpDialog() {
        val helpText = """
            会员权益：
            1. 免广告阅读体验
            2. 享受更流畅的阅读服务
            
            购买说明：
            1. 选择支付方式
            2. 选择合适的会员套餐
            3. 完成支付
            4. 支付成功后会员立即生效
            
            注意事项：
            - 会员时长从购买成功时开始计算
            - 续费会在当前会员到期时间基础上延长
            - 如有问题请联系客服
        """.trimIndent()
        
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("会员说明")
            .setMessage(helpText)
            .setPositiveButton("知道了", null)
            .show()
    }
}
