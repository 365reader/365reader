package io.legado.app.ui.main.my

import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import io.legado.app.R
import io.legado.app.base.BaseFragment
import io.legado.app.data.appDb
import io.legado.app.data.entities.UserInfo
import io.legado.app.databinding.FragmentMyConfigBinding
import io.legado.app.lib.theme.accentColor
import io.legado.app.ui.about.ReadRecordActivity
import io.legado.app.ui.book.bookmark.AllBookmarkActivity

import io.legado.app.ui.book.import.local.ImportBookActivity
import io.legado.app.ui.book.manage.BookshelfManageActivity

import io.legado.app.ui.login.WechatLoginActivity
import io.legado.app.ui.main.MainFragmentInterface
import io.legado.app.ui.vip.VipPurchaseActivity
import io.legado.app.utils.startActivity
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.lib.network.ApiClient
import io.legado.app.integration.AuthIntegrationManager
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.ThemeConfig
import io.legado.app.utils.defaultSharedPreferences
import io.legado.app.utils.postEvent
import io.legado.app.utils.putPrefString
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class MyFragment() : BaseFragment(R.layout.fragment_my_config), MainFragmentInterface {

    constructor(position: Int) : this() {
        val bundle = Bundle()
        bundle.putInt("position", position)
        arguments = bundle
    }

    override val position: Int? get() = arguments?.getInt("position")

    private val binding by viewBinding(FragmentMyConfigBinding::bind)

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        setSupportToolbar(binding.titleBar.toolbar)
        initUserInfoView()
        initMenuItems()
        initVipCard()
        observeUserInfo()
        updateReadingStats()
    }

    /**
     * 初始化用户信息区域
     */
    private fun initUserInfoView() {
        // 设置头像边框
        val avatarBackground = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setStroke(3, android.graphics.Color.WHITE)
        }
        binding.ivAvatar.background = avatarBackground

        // 点击头部区域（头像+昵称+状态）
        binding.rlUserHeader.setOnClickListener {
            lifecycleScope.launch {
                val authManager = io.legado.app.lib.auth.AuthManager.getInstance(requireContext())
                val isLoggedIn = authManager.isLoggedIn()

                if (isLoggedIn) {
                    val currentUser = appDb.userInfoDao.getCurrentUser()
                    if (currentUser != null && !currentUser.isGuest) {
                        // 根据会员状态跳转
                        navigateByMemberStatus()
                    } else {
                        WechatLoginActivity.start(requireContext(), showGuestMode = false)
                    }
                } else {
                    WechatLoginActivity.start(requireContext(), showGuestMode = false)
                }
            }
        }

        // 点击箭头跳转到阅读记录
        binding.ivArrow.setOnClickListener {
            startActivity<ReadRecordActivity>()
        }
        
        // 点击阅读统计区域也跳转到阅读记录
        binding.llReadingStats.setOnClickListener {
            startActivity<ReadRecordActivity>()
        }
    }

    /**
     * 初始化VIP卡片
     */
    private fun initVipCard() {
        // 免费会员卡片 - 跳转到激励广告VIP页面
        binding.cardFreeVip.setOnClickListener {
            startActivity<io.legado.app.ui.vip.FreeVipActivity>()
        }
        
        // 开通会员卡片 - 支付功能暂未上架，提示用户去获取免费会员
        binding.cardVip.setOnClickListener {
            toastOnUi("功能暂未开放，去获取免费会员吧")
        }
        
        // 更新免费会员卡片状态
        updateFreeVipCardUI()
    }
    
    /**
     * 更新免费会员卡片UI
     */
    private fun updateFreeVipCardUI() {
        val rewardMinutes = io.legado.app.help.VipManager.getRewardVipRemainingMinutes()
        
        if (rewardMinutes > 0) {
            binding.tvFreeVipTitle.text = getString(R.string.free_vip_active)
            binding.tvFreeVipDesc.text = formatFreeVipRemainingTime(rewardMinutes)
        } else {
            binding.tvFreeVipTitle.text = getString(R.string.free_vip_card_title)
            binding.tvFreeVipDesc.text = getString(R.string.free_vip_card_desc)
        }
    }

    /**
     * 格式化免费会员剩余时间（用于卡片显示）
     */
    private fun formatFreeVipRemainingTime(minutes: Int): String {
        return when {
            minutes >= 60 -> {
                val hours = minutes / 60
                val mins = minutes % 60
                if (mins > 0) "剩余: ${hours}小时${mins}分钟" else "剩余: ${hours}小时"
            }
            else -> "剩余: ${minutes}分钟"
        }
    }

    /**
     * 初始化菜单项
     */
    private fun initMenuItems() {
        // 快捷功能区域 - 网格菜单
        setupGridMenuItem(binding.menuBookmark.root, R.drawable.ic_bookmark, getString(R.string.bookmark)) {
            startActivity<AllBookmarkActivity>()
        }
        setupGridMenuItem(binding.menuHistory.root, R.drawable.ic_history, getString(R.string.read_record)) {
            startActivity<ReadRecordActivity>()
        }
        setupGridMenuItem(binding.menuImportBook.root, R.drawable.ic_cfg_source, getString(R.string.book_source_manage)) {
            startActivity<ImportBookActivity>()
        }
        setupGridMenuItem(binding.menuBookshelf.root, R.drawable.ic_arrange, getString(R.string.bookshelf_management)) {
            startActivity<BookshelfManageActivity>()
        }

        // 其他设置区域 - 列表菜单
        setupListMenuItemWithSubtitle(binding.menuTheme.root, R.drawable.ic_cfg_theme,
            getString(R.string.theme_mode), getThemeModeText()) {
            showThemeModeDialog()
        }
        // 视频教程菜单已隐藏
        // setupListMenuItem(binding.menuVideo.root, R.drawable.ic_play_24dp,
        //     getString(R.string.video_tutorial), getString(R.string.video_tutorial_summary)) {
        //     startActivity<VideoTutorialActivity>()
        // }
        setupListMenuItem(binding.menuAgreement.root, R.drawable.ic_document,
            getString(R.string.user_agreement), null) {
            io.legado.app.ui.auth.UserAgreementActivity.start(
                requireContext(), 
                io.legado.app.ui.auth.UserAgreementActivity.TYPE_USER_AGREEMENT
            )
        }
        setupListMenuItem(binding.menuPrivacy.root, R.drawable.ic_privacy,
            getString(R.string.privacy_policy), null) {
            io.legado.app.ui.auth.UserAgreementActivity.start(
                requireContext(),
                io.legado.app.ui.auth.UserAgreementActivity.TYPE_PRIVACY_POLICY
            )
        }
        setupListMenuItem(binding.menuOpensource.root, R.drawable.ic_document,
            getString(R.string.opensource_notice), null) {
            io.legado.app.ui.auth.UserAgreementActivity.start(
                requireContext(),
                io.legado.app.ui.auth.UserAgreementActivity.TYPE_OPENSOURCE
            )
        }
        setupListMenuItem(binding.menuSystemInfo.root, R.drawable.ic_cfg_about,
            getString(R.string.system_info), null) {
            showSystemInfoDialog()
        }
        setupListMenuItem(binding.menuSystemUpdate.root, R.drawable.ic_system_update,
            "系统更新", null) {
            checkAppUpdate()
        }
        setupListMenuItem(binding.menuPermission.root, R.drawable.ic_settings,
            getString(R.string.permission_setting), null) {
            openAppSettings()
        }

        // 退出登录按钮
        binding.btnLogout.setOnClickListener {
            showLogoutDialog()
        }
        // 设置退出按钮颜色
        updateLogoutButtonColor()
        
        // 分享菜单
        initShareMenuItems()
    }
    
    /**
     * 初始化分享菜单项
     */
    private fun initShareMenuItems() {
        // 分享QQ - 使用分享图标，与进群咨询的企鹅图标区分
        binding.menuShareQq.root.apply {
            findViewById<ImageView>(R.id.iv_icon)?.apply {
                setImageResource(R.drawable.ic_qq_share)
                clearColorFilter()
            }
            findViewById<TextView>(R.id.tv_title)?.text = getString(R.string.share_qq)
            findViewById<TextView>(R.id.tv_subtitle)?.visibility = View.GONE
            setOnClickListener { shareToQQ() }
        }
        // 分享微信
        setupListMenuItem(binding.menuShareWechat.root, R.drawable.ic_wechat,
            getString(R.string.share_wechat), getString(R.string.share_wechat_moments)) {
            shareToWechat()
        }
        // 进群询问 - 不染色，保留原始图标颜色
        binding.menuJoinQqGroup.root.apply {
            findViewById<ImageView>(R.id.iv_icon)?.apply {
                setImageResource(R.drawable.ic_qq_group)
                clearColorFilter()
            }
            findViewById<TextView>(R.id.tv_title)?.text = getString(R.string.join_qq_group)
            findViewById<TextView>(R.id.tv_subtitle)?.apply {
                text = getString(R.string.join_qq_group_desc)
                visibility = View.VISIBLE
            }
            setOnClickListener { joinQQGroup() }
        }
    }
    
    /**
     * 分享到QQ
     */
    private fun shareToQQ() {
        lifecycleScope.launch {
            try {
                // 1. 准备分享的内容
                val title = "推荐一款超好用的小说阅读器"
                val summary = "清爽的阅读听书体验，功能丰富免费使用"
                val targetUrl = io.legado.app.BuildConfig.APP_SHARE_URL
                
                // 2. 准备图片 (保存APP图标到缓存文件)
                val imagePath = withContext(IO) {
                    try {
                        val cachePath = java.io.File(requireContext().externalCacheDir ?: requireContext().cacheDir, "share_images")
                        if (!cachePath.exists()) cachePath.mkdirs()
                        val imageFile = java.io.File(cachePath, "share_icon.png")
                        
                        // 从资源中解码图标并保存
                        val bitmap = android.graphics.BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
                        java.io.FileOutputStream(imageFile).use { out ->
                            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                        }
                        
                        imageFile.absolutePath
                    } catch (e: Exception) {
                        e.printStackTrace()
                        null
                    }
                }
                
                // 3. 调用QQ SDK分享
                io.legado.app.help.share.QQShareHelper.shareToQQ(
                    requireActivity(),
                    title,
                    summary,
                    targetUrl,
                    imagePath ?: "", 
                    getString(R.string.app_name),
                    object : io.legado.app.help.share.QQShareHelper.ShareListener {
                        override fun onSuccess() {
                            // 分享成功回调
                        }
                        
                        override fun onError(errorMsg: String) {
                            toastOnUi("QQ分享失败: $errorMsg，尝试使用系统分享")
                            shareWithSystemChooser(getShareText())
                        }
                        
                        override fun onCancel() {
                            toastOnUi("分享已取消")
                        }
                    }
                )
            } catch (e: Exception) {
                e.printStackTrace()
                shareWithSystemChooser(getShareText())
            }
        }
    }
    
    /**
     * 分享到微信 - 弹出选择对话框
     */
    private fun shareToWechat() {
        val options = arrayOf("发送给朋友", "分享到朋友圈")
        AlertDialog.Builder(requireContext())
            .setTitle("分享到微信")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> shareToWechatFriend()
                    1 -> shareToWechatMoments()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
    
    /**
     * 分享到微信好友（富链接卡片）
     */
    private fun shareToWechatFriend() {
        if (!io.legado.app.help.share.WechatShareHelper.isWechatInstalled(requireContext())) {
            toastOnUi("微信未安装")
            return
        }
        val title = "推荐一款超好用的小说阅读器"
        val description = "清爽的阅读听书体验，功能丰富免费使用"
        val targetUrl = io.legado.app.BuildConfig.APP_SHARE_URL
        val thumbBitmap = android.graphics.BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
        io.legado.app.help.share.WechatShareHelper.shareToFriend(
            requireContext(), title, description, targetUrl, thumbBitmap
        )
    }
    
    /**
     * 分享到微信朋友圈（富链接卡片）
     */
    private fun shareToWechatMoments() {
        if (!io.legado.app.help.share.WechatShareHelper.isWechatInstalled(requireContext())) {
            toastOnUi("微信未安装")
            return
        }
        val title = "推荐一款超好用的小说阅读器"
        val description = "清爽的阅读听书体验，功能丰富免费使用"
        val targetUrl = io.legado.app.BuildConfig.APP_SHARE_URL
        val thumbBitmap = android.graphics.BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
        io.legado.app.help.share.WechatShareHelper.shareToTimeline(
            requireContext(), title, description, targetUrl, thumbBitmap
        )
    }
    
    /**
     * 使用系统分享选择器
     */
    private fun shareWithSystemChooser(text: String) {
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, text)
        }
        startActivity(android.content.Intent.createChooser(intent, getString(R.string.share)))
    }

    /**
     * 跳转到QQ群
     */
    private fun joinQQGroup() {
        val qqGroupNumber = io.legado.app.BuildConfig.QQ_GROUP_NUMBER
        if (qqGroupNumber.isBlank()) {
            toastOnUi("QQ群号未配置")
            return
        }
        // 方式1：直接通过群号加群（兼容性更好）
        val intent = android.content.Intent().apply {
            action = android.content.Intent.ACTION_VIEW
            data = android.net.Uri.parse(
                "mqqapi://card/show_pslcard?src_type=internal&version=1&uin=$qqGroupNumber&card_type=group&source=qrcode"
            )
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            // 方式2：尝试通过QQ浏览器打开
            try {
                val browserIntent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://qm.qq.com/q/$qqGroupNumber")
                )
                startActivity(browserIntent)
            } catch (e2: Exception) {
                // 方式3：复制群号到剪贴板
                val clipboard = requireContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("QQ群号", qqGroupNumber)
                clipboard.setPrimaryClip(clip)
                toastOnUi("群号已复制到剪贴板：$qqGroupNumber，请打开QQ搜索加群")
            }
        }
    }

    /**
     * 获取分享文本
     */
    private fun getShareText(): String {
        return "推荐一款超好用的小说阅读器，清爽的阅读听书体验，功能丰富免费使用，下载地址：${io.legado.app.BuildConfig.APP_SHARE_URL}"
    }

    /**
     * 获取菜单图标颜色
     * 白天模式使用蓝色，黑夜模式使用主题强调色
     */
    private fun getMenuIconColor(): Int {
        val isNightMode = (resources.configuration.uiMode and 
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) == 
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        return if (!isNightMode) {
            // 白天模式使用蓝色
            android.graphics.Color.parseColor("#2196F3")
        } else {
            accentColor
        }
    }

    /**
     * 更新退出按钮颜色
     */
    private fun updateLogoutButtonColor() {
        val isNightMode = (resources.configuration.uiMode and 
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) == 
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val color = if (!isNightMode) {
            android.graphics.Color.parseColor("#2196F3")
        } else {
            android.graphics.Color.parseColor("#F44336")
        }
        binding.btnLogout.setTextColor(color)
    }

    private fun setupGridMenuItem(itemView: View, iconRes: Int, title: String, onClick: () -> Unit) {
        itemView.findViewById<ImageView>(R.id.iv_icon)?.apply {
            setImageResource(iconRes)
            setColorFilter(getMenuIconColor())
        }
        itemView.findViewById<TextView>(R.id.tv_title)?.text = title
        itemView.setOnClickListener { onClick() }
    }

    private fun setupListMenuItem(itemView: View, iconRes: Int, title: String, subtitle: String?, onClick: () -> Unit) {
        itemView.findViewById<ImageView>(R.id.iv_icon)?.apply {
            setImageResource(iconRes)
            setColorFilter(getMenuIconColor())
        }
        itemView.findViewById<TextView>(R.id.tv_title)?.text = title
        itemView.findViewById<TextView>(R.id.tv_subtitle)?.visibility = View.GONE
        itemView.setOnClickListener { onClick() }
    }

    private fun setupListMenuItemWithSubtitle(itemView: View, iconRes: Int, title: String, subtitle: String, onClick: () -> Unit) {
        itemView.findViewById<ImageView>(R.id.iv_icon)?.apply {
            setImageResource(iconRes)
            setColorFilter(getMenuIconColor())
        }
        itemView.findViewById<TextView>(R.id.tv_title)?.text = title
        itemView.findViewById<TextView>(R.id.tv_subtitle)?.apply {
            text = subtitle
            visibility = View.VISIBLE
        }
        itemView.setOnClickListener { onClick() }
    }

    private fun getThemeModeText(): String {
        val themeMode = requireContext().defaultSharedPreferences
            .getString(PreferKey.themeMode, "0") ?: "0"
        return when (themeMode) {
            "0" -> getString(R.string.flow_sys)
            "1" -> getString(R.string.day_theme)
            "2" -> getString(R.string.night_theme)
            else -> getString(R.string.flow_sys)
        }
    }

    private fun showThemeModeDialog() {
        val themes = arrayOf(
            getString(R.string.flow_sys),
            getString(R.string.day_theme),
            getString(R.string.night_theme)
        )
        val currentMode = requireContext().defaultSharedPreferences
            .getString(PreferKey.themeMode, "0") ?: "0"
        val checkedItem = (currentMode.toIntOrNull() ?: 0).coerceIn(0, 2)

        AlertDialog.Builder(requireContext())
            .setTitle(R.string.theme_mode)
            .setSingleChoiceItems(themes, checkedItem) { dialog, which ->
                val newMode = which.toString()
                if (newMode != currentMode) {
                    requireContext().putPrefString(PreferKey.themeMode, newMode)
                    ThemeConfig.applyDayNight(requireContext())
                    binding.menuTheme.root.findViewById<TextView>(R.id.tv_subtitle)?.text = themes[which]
                    postEvent(EventBus.RECREATE, "")
                }
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showLogoutDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.exit)
            .setMessage("确定要退出登录吗？")
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.ok) { _, _ ->
                lifecycleScope.launch {
                    AuthIntegrationManager.getInstance(requireContext()).logout()
                    // 退出登录跳转到微信登录页面（有游客浏览），清除Activity栈
                    val intent = android.content.Intent(requireContext(), WechatLoginActivity::class.java).apply {
                        putExtra(WechatLoginActivity.EXTRA_SHOW_GUEST_MODE, true)
                        flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    activity?.finish()
                }
            }
            .show()
    }

    /**
     * 打开系统应用信息页面（权限设置）
     */
    private fun openAppSettings() {
        try {
            val intent = android.content.Intent(
                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            ).apply {
                data = android.net.Uri.fromParts("package", requireContext().packageName, null)
            }
            startActivity(intent)
        } catch (e: Exception) {
            toastOnUi("无法打开系统设置")
        }
    }

    /**
     * 检查APP更新
     */
    private fun checkAppUpdate() {
        toastOnUi("正在检查更新...")
        io.legado.app.help.update.AppUpdate.serverUpdate.check(lifecycleScope)
            .onSuccess { updateInfo ->
                showDialogFragment(
                    io.legado.app.ui.about.UpdateDialog(updateInfo)
                )
            }.onError {
                toastOnUi("已是最新版本")
            }
    }

    /**
     * 显示系统信息对话框
     */
    private fun showSystemInfoDialog() {
        val info = buildSystemInfo()
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.system_info)
            .setMessage(info)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.copy_info) { _, _ ->
                val clipboard = requireContext().getSystemService(
                    android.content.Context.CLIPBOARD_SERVICE
                ) as android.content.ClipboardManager
                clipboard.setPrimaryClip(
                    android.content.ClipData.newPlainText("system_info", info)
                )
                toastOnUi("信息已复制")
            }
            .show()
    }

    /**
     * 构建系统信息文本
     */
    private fun buildSystemInfo(): String {
        val appInfo = io.legado.app.constant.AppConst.appInfo
        val sb = StringBuilder()
        sb.appendLine("app信息")
        sb.appendLine("版本号${appInfo.versionName}-${appInfo.versionCode}")
        sb.appendLine()
        sb.appendLine("设备信息")
        sb.appendLine("  APILevel：${android.os.Build.VERSION.SDK_INT}")
        sb.appendLine("  romName：${getRomName()}")
        sb.appendLine("  romVersion：${getRomVersion()}")
        sb.appendLine("  system：Android ${android.os.Build.VERSION.RELEASE}")
        sb.appendLine("  model：${android.os.Build.MODEL}")
        sb.appendLine("  brand：${android.os.Build.BRAND}")
        sb.appendLine("  N/O：${io.legado.app.constant.AppConst.androidId}")
        sb.appendLine()
        sb.appendLine("报障时需提交本页截图或此页面的复制信息")
        return sb.toString()
    }

    private fun getRomName(): String {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java, String::class.java)
            val harmonyVersion = method.invoke(null, "hw_sc.build.platform.version", "") as String
            if (harmonyVersion.isNotEmpty()) return "HarmonyOS"
            val miui = method.invoke(null, "ro.miui.ui.version.name", "") as String
            if (miui.isNotEmpty()) return "MIUI"
            val colorOs = method.invoke(null, "ro.build.display.id", "") as String
            if (colorOs.contains("ColorOS", true)) return "ColorOS"
            android.os.Build.DISPLAY
        } catch (e: Exception) {
            android.os.Build.DISPLAY
        }
    }

    private fun getRomVersion(): String {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java, String::class.java)
            val harmonyVersion = method.invoke(null, "hw_sc.build.platform.version", "") as String
            if (harmonyVersion.isNotEmpty()) return harmonyVersion
            val miuiVersion = method.invoke(null, "ro.miui.ui.version.name", "") as String
            if (miuiVersion.isNotEmpty()) return miuiVersion
            android.os.Build.DISPLAY
        } catch (e: Exception) {
            android.os.Build.DISPLAY
        }
    }

    /**
     * 观察用户信息变化
     */
    private fun observeUserInfo() {
        lifecycleScope.launch {
            appDb.userInfoDao.getCurrentUserFlow().collectLatest { userInfo ->
                updateUserInfoUI(userInfo)
            }
        }
    }

    /**
     * 获取本地广告奖励VIP状态文本（顶部区域显示）
     */
    private fun getLocalAdVipStatusText(): String? {
        val rewardMinutes = io.legado.app.help.VipManager.getRewardVipRemainingMinutes()
        if (rewardMinutes > 0) {
            return "免费会员"
        }
        return null
    }

    /**
     * 根据会员状态跳转到对应页面
     * - 显示"免费会员"时 → 免费会员页面
     * - 显示线上会员（如"新客会员·Lv1"）时 → 会员购买页
     * - 显示"非会员"时 → 会员购买页
     */
    private fun navigateByMemberStatus() {
        // 根据当前显示的状态文字判断
        val currentStatusText = binding.tvUserStatus.text.toString()
        val hasLocalFreeVip = io.legado.app.help.VipManager.getRewardVipRemainingMinutes() > 0
        
        when {
            // 当前显示的是"免费会员"（纯本地免费会员，不是线上会员）
            currentStatusText == "免费会员" && hasLocalFreeVip -> {
                startActivity<io.legado.app.ui.vip.FreeVipActivity>()
            }
            // 其他情况（线上会员、非会员）→ 跳转会员购买页
            else -> {
                startActivity<VipPurchaseActivity>()
            }
        }
    }

    /**
     * 更新用户信息UI
     */
    private fun updateUserInfoUI(userInfo: UserInfo?) {
        if (userInfo != null && !userInfo.isGuest) {
            binding.tvNickname.text = userInfo.nickname ?: "用户"
            binding.tvUserStatus.text = when {
                userInfo.membershipType == 1 -> getString(R.string.vip_member)
                else -> getLocalAdVipStatusText() ?: getString(R.string.non_member)
            }

            // 更新VIP卡片
            if (userInfo.membershipType == 1) {
                binding.tvVipTitle.text = getString(R.string.vip_member)
                binding.tvVipDesc.text = "尊享无广告阅读体验"
            } else {
                binding.tvVipTitle.text = getString(R.string.non_member)
                binding.tvVipDesc.text = getString(R.string.non_vip_tip)
            }

            if (!userInfo.avatar.isNullOrEmpty()) {
                Glide.with(this)
                    .load(userInfo.avatar)
                    .transform(CircleCrop())
                    .placeholder(R.drawable.ic_default_avatar)
                    .error(R.drawable.ic_default_avatar)
                    .into(binding.ivAvatar)
            } else {
                binding.ivAvatar.setImageResource(R.drawable.ic_default_avatar)
            }
        } else {
            binding.tvNickname.text = getString(R.string.click_to_login)
            binding.tvUserStatus.text = getString(R.string.login_to_enjoy_more)
            binding.ivAvatar.setImageResource(R.drawable.ic_default_avatar)

            // VIP卡片显示未登录状态
            binding.tvVipTitle.text = getString(R.string.non_member)
            binding.tvVipDesc.text = getString(R.string.non_vip_tip)
        }
    }

    override fun onResume() {
        super.onResume()
        loadUserInfoFromServer()
        // 更新主题模式显示
        binding.menuTheme.root.findViewById<TextView>(R.id.tv_subtitle)?.text = getThemeModeText()
        // 更新免费会员卡片状态
        updateFreeVipCardUI()
        // 更新阅读时间统计
        updateReadingStats()
    }

    /**
     * 更新阅读时间统计
     */
    private fun updateReadingStats() {
        lifecycleScope.launch {
            val (todayTime, totalTime) = withContext(IO) {
                val startOfDay = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                
                val today = appDb.readRecordDao.getTodayReadTime(startOfDay) ?: 0L
                val total = appDb.readRecordDao.allTime
                Pair(today, total)
            }
            
            binding.tvTodayReadTime.text = formatReadingTime(todayTime)
            binding.tvTotalReadTime.text = formatReadingTime(totalTime)
        }
    }

    /**
     * 格式化阅读时间显示
     */
    private fun formatReadingTime(timeMs: Long): String {
        val minutes = (timeMs / 1000 / 60).toInt()
        return when {
            minutes < 1 -> "0分钟"
            minutes < 60 -> "${minutes}分钟"
            minutes < 1440 -> {
                val hours = minutes / 60
                val mins = minutes % 60
                if (mins > 0) "${hours}小时${mins}分" else "${hours}小时"
            }
            else -> {
                val days = minutes / 1440
                val hours = (minutes % 1440) / 60
                if (hours > 0) "${days}天${hours}小时" else "${days}天"
            }
        }
    }

    /**
     * 计算会员剩余天数
     */
    private fun calculateRemainingDays(expireTimeStr: String?): String {
        if (expireTimeStr.isNullOrBlank()) return ""
        
        return try {
            val expireDate = expireTimeStr.substringBefore("T")
            val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            val expireTime = format.parse(expireDate)?.time ?: return ""
            val currentTime = System.currentTimeMillis()
            
            val diffDays = ((expireTime - currentTime) / (24 * 60 * 60 * 1000)).toInt()
            
            when {
                diffDays < 0 -> "已过期"
                diffDays == 0 -> "今日到期"
                diffDays == 1 -> "剩余: 1天"
                else -> "剩余: ${diffDays}天"
            }
        } catch (e: Exception) {
            ""
        }
    }

    /**
     * 从服务器加载用户信息
     */
    private fun loadUserInfoFromServer() {
        lifecycleScope.launch {
            try {
                val authManager = io.legado.app.lib.auth.AuthManager.getInstance(requireContext())
                if (!authManager.isLoggedIn()) {
                    showNotLoggedInState()
                    return@launch
                }

                val response = ApiClient.getInstance().getCurrentUserInfo()

                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.isSuccess() == true && apiResponse.data != null) {
                        updateUserInfoFromServer(apiResponse.data)
                    } else if (apiResponse?.isTokenExpired() == true) {
                        handleTokenExpired()
                    } else {
                        val localUser = appDb.userInfoDao.getCurrentUser()
                        updateUserInfoUI(localUser)
                    }
                } else {
                    val localUser = appDb.userInfoDao.getCurrentUser()
                    updateUserInfoUI(localUser)
                }
            } catch (e: com.google.gson.JsonSyntaxException) {
                handleTokenExpired()
            } catch (e: Exception) {
                e.printStackTrace()
                val localUser = appDb.userInfoDao.getCurrentUser()
                updateUserInfoUI(localUser)
            }
        }
    }

    private fun handleTokenExpired() {
        lifecycleScope.launch {
            val authManager = io.legado.app.lib.auth.AuthManager.getInstance(requireContext())
            authManager.clearAuthToken()
            appDb.userInfoDao.deleteAll()
            showNotLoggedInState()
            toastOnUi("登录信息已过期，请重新登录")
        }
    }

    private fun showNotLoggedInState() {
        binding.tvNickname.text = getString(R.string.click_to_login)
        binding.tvUserStatus.text = getString(R.string.login_to_enjoy_more)
        binding.ivAvatar.setImageResource(R.drawable.ic_default_avatar)
    }

    private fun updateUserInfoFromServer(userInfo: io.legado.app.network.dto.WechatUserInfo) {
        binding.tvNickname.text = userInfo.nickname ?: userInfo.username ?: "用户"

        // 顶部区域：只显示会员类型，不显示剩余时间
        binding.tvUserStatus.text = when {
            userInfo.isVipMember() -> {
                val typeName = userInfo.getMemberTypeNameValue()
                val level = userInfo.getMemberLevelValue()
                buildString {
                    append(typeName)
                    if (level > 0) append(" · Lv$level")
                }
            }
            else -> getLocalAdVipStatusText() ?: getString(R.string.non_member)
        }

        // 更新VIP卡片：显示到期时间
        if (userInfo.isVipMember()) {
            binding.tvVipTitle.text = getString(R.string.vip_member)
            val expireDate = userInfo.vipExpireTime?.substringBefore("T") ?: ""
            binding.tvVipDesc.text = if (expireDate.isNotEmpty()) "到期: $expireDate" else "尊享无广告阅读体验"
        } else {
            binding.tvVipTitle.text = getString(R.string.non_member)
            binding.tvVipDesc.text = getString(R.string.non_vip_tip)
        }

        if (!userInfo.avatar.isNullOrEmpty()) {
            Glide.with(this)
                .load(userInfo.avatar)
                .transform(CircleCrop())
                .placeholder(R.drawable.ic_default_avatar)
                .error(R.drawable.ic_default_avatar)
                .into(binding.ivAvatar)
        } else {
            binding.ivAvatar.setImageResource(R.drawable.ic_default_avatar)
        }
    }

    override fun onCompatCreateOptionsMenu(menu: android.view.Menu) {
        menuInflater.inflate(R.menu.main_my, menu)
    }

    override fun onCompatOptionsItemSelected(item: android.view.MenuItem) {
        when (item.itemId) {
            R.id.menu_help -> HelpDialog(requireContext(), lifecycleScope).show()
        }
    }
}
