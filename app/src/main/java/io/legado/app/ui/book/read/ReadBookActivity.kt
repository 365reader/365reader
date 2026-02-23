package io.legado.app.ui.book.read

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.get
import androidx.core.view.size
import androidx.lifecycle.lifecycleScope
import com.jaredrummler.android.colorpicker.ColorPickerDialogListener
import io.legado.app.BuildConfig
import io.legado.app.R
import io.legado.app.constant.AppConst
import io.legado.app.constant.AppLog
import io.legado.app.constant.BookType
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.constant.Status
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.Bookmark
import io.legado.app.data.entities.BookProgress
import io.legado.app.data.entities.BookSource
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.AppWebDav
import io.legado.app.help.IntentData
import io.legado.app.help.TTS
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.book.isAudio
import io.legado.app.help.book.isEpub
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isLocalTxt
import io.legado.app.help.book.isMobi
import io.legado.app.help.book.removeType
import io.legado.app.help.book.update
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.config.ReadTipConfig
import io.legado.app.ad.AdManager
import io.legado.app.ad.AdType
import io.legado.app.ad.BannerAdPreloader
import io.legado.app.ad.SimpleAdCallback
import io.legado.app.ad.ReadingTimer
import io.legado.app.ad.ui.ReadingReminderDialog
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.source.getSourceType
import io.legado.app.help.storage.Backup
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.dialogs.selector
import io.legado.app.lib.theme.accentColor
import io.legado.app.model.ReadAloud
import io.legado.app.model.ReadBook
import io.legado.app.model.analyzeRule.AnalyzeRule
import io.legado.app.model.analyzeRule.AnalyzeRule.Companion.setChapter
import io.legado.app.model.analyzeRule.AnalyzeRule.Companion.setCoroutineContext
import io.legado.app.model.localBook.EpubFile
import io.legado.app.model.localBook.MobiFile
import io.legado.app.receiver.NetworkChangedListener
import io.legado.app.receiver.TimeBatteryReceiver
import io.legado.app.service.BaseReadAloudService
import io.legado.app.ui.about.AppLogDialog
import io.legado.app.ui.book.bookmark.BookmarkDialog
import io.legado.app.ui.book.changesource.ChangeBookSourceDialog
import io.legado.app.ui.book.changesource.ChangeChapterSourceDialog
import io.legado.app.ui.book.info.BookInfoActivity
import io.legado.app.ui.book.read.config.AutoReadDialog
import io.legado.app.ui.book.read.config.BgTextConfigDialog.Companion.BG_COLOR
import io.legado.app.ui.book.read.config.BgTextConfigDialog.Companion.TEXT_COLOR
import io.legado.app.ui.book.read.config.MoreConfigDialog
import io.legado.app.ui.book.read.config.ReadAloudDialog
import io.legado.app.ui.book.read.config.ReadStyleDialog
import io.legado.app.ui.book.read.config.TipConfigDialog.Companion.TIP_COLOR
import io.legado.app.ui.book.read.config.TipConfigDialog.Companion.TIP_DIVIDER_COLOR
import io.legado.app.ui.book.read.page.ContentTextView
import io.legado.app.ui.book.read.page.ReadView
import io.legado.app.ui.book.read.page.entities.PageDirection
import io.legado.app.ui.book.read.page.entities.TextPage
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.ui.book.read.page.provider.LayoutProgressListener
import io.legado.app.ui.book.searchContent.SearchContentActivity
import io.legado.app.ui.book.searchContent.SearchResult
import io.legado.app.ui.book.source.edit.BookSourceEditActivity
import io.legado.app.ui.book.toc.TocActivityResult
import io.legado.app.ui.book.toc.rule.TxtTocRuleDialog
import io.legado.app.ui.browser.WebViewActivity
import io.legado.app.ui.dict.DictDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.replace.ReplaceRuleActivity
import io.legado.app.ui.replace.edit.ReplaceEditActivity
import io.legado.app.ui.widget.PopupAction
import io.legado.app.ui.widget.dialog.PhotoDialog
import io.legado.app.utils.ACache
import io.legado.app.utils.Debounce
import io.legado.app.utils.LogUtils
import io.legado.app.utils.NetworkUtils
import io.legado.app.utils.StartActivityContract
import io.legado.app.utils.applyOpenTint
import io.legado.app.utils.buildMainHandler
import io.legado.app.utils.dismissDialogFragment
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefString
import io.legado.app.utils.hexString
import io.legado.app.utils.iconItemOnLongClick
import io.legado.app.utils.invisible
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.isTrue
import io.legado.app.utils.launch
import io.legado.app.utils.navigationBarGravity
import io.legado.app.utils.observeEvent
import io.legado.app.utils.observeEventSticky
import io.legado.app.utils.postEvent
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.showHelp
import io.legado.app.utils.startActivity
import io.legado.app.utils.startActivityForBook
import io.legado.app.utils.sysScreenOffTime
import io.legado.app.utils.throttle
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.visible
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 阅读界面
 */
class ReadBookActivity : BaseReadBookActivity(),
    View.OnTouchListener,
    ReadView.CallBack,
    TextActionMenu.CallBack,
    ContentTextView.CallBack,
    PopupMenu.OnMenuItemClickListener,
    ReadMenu.CallBack,
    SearchMenu.CallBack,
    ReadAloudDialog.CallBack,
    ChangeBookSourceDialog.CallBack,
    ChangeChapterSourceDialog.CallBack,
    ReadBook.CallBack,
    AutoReadDialog.CallBack,
    TxtTocRuleDialog.CallBack,
    ColorPickerDialogListener,
    LayoutProgressListener {

    private val tocActivity =
        registerForActivityResult(TocActivityResult()) {
            it?.let {
                viewModel.openChapter(it.first, it.second)
            }
        }
    private val sourceEditActivity =
        registerForActivityResult(StartActivityContract(BookSourceEditActivity::class.java)) {
            if (it.resultCode == RESULT_OK) {
                viewModel.upBookSource {
                    upMenuView()
                }
            }
        }
    private val replaceActivity =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == RESULT_OK) {
                viewModel.replaceRuleChanged()
            }
        }
    private val searchContentActivity =
        registerForActivityResult(StartActivityContract(SearchContentActivity::class.java)) {
            val data = it.data ?: return@registerForActivityResult
            val key = data.getLongExtra("key", System.currentTimeMillis())
            val index = data.getIntExtra("index", 0)
            val searchResult = IntentData.get<SearchResult>("searchResult$key")
            val searchResultList = IntentData.get<List<SearchResult>>("searchResultList$key")
            if (searchResult != null && searchResultList != null) {
                viewModel.searchContentQuery = searchResult.query
                binding.searchMenu.upSearchResultList(searchResultList)
                isShowingSearchResult = true
                viewModel.searchResultIndex = index
                binding.searchMenu.updateSearchResultIndex(index)
                binding.searchMenu.selectedSearchResult?.let { currentResult ->
                    ReadBook.saveCurrentBookProgress() //退出全文搜索恢复此时进度
                    skipToSearch(currentResult)
                    showActionMenu()
                }
            }
        }
    private val bookInfoActivity =
        registerForActivityResult(StartActivityContract(BookInfoActivity::class.java)) {
            if (it.resultCode == RESULT_OK) {
                setResult(RESULT_DELETED)
                super.finish()
            } else {
                ReadBook.loadOrUpContent()
            }
        }
    private val selectImageDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            ACache.get().put(AppConst.imagePathKey, uri.toString())
            viewModel.saveImage(it.value, uri)
        }
    }
    
    // 章节结束广告页面返回处理
    private val chapterEndAdActivity =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            AppLog.put("章节结束广告页面已关闭，resultCode: ${it.resultCode}")
            isShowingChapterEndAd = false
            // 广告关闭后，用户可以继续正常阅读
        }
    private var menu: Menu? = null
    private var backupJob: Job? = null
    private var tts: TTS? = null
    val textActionMenu: TextActionMenu by lazy {
        TextActionMenu(this, this)
    }
    private val popupAction: PopupAction by lazy {
        PopupAction(this)
    }
    override val isInitFinish: Boolean get() = viewModel.isInitFinish
    override val isScroll: Boolean get() = binding.readView.isScroll
    private val isAutoPage get() = binding.readView.isAutoPage
    override var isShowingSearchResult = false
    override var isSelectingSearchResult = false
        set(value) {
            field = value && isShowingSearchResult
        }
    private val timeBatteryReceiver = TimeBatteryReceiver()
    private var screenTimeOut: Long = 0
    private var loadStates: Boolean = false
    override val pageFactory get() = binding.readView.pageFactory
    override val pageDelegate get() = binding.readView.pageDelegate
    override val headerHeight: Int get() = binding.readView.curPage.headerHeight
    private val nextPageDebounce by lazy { Debounce { keyPage(PageDirection.NEXT) } }
    private val prevPageDebounce by lazy { Debounce { keyPage(PageDirection.PREV) } }
    private var bookChanged = false
    private var pageChanged = false
    private var lastChapterIndex = -1  // 用于跟踪上一个章节索引，检测章节变化
    private var chapterEndAdShowCount = 0  // 章节结束广告已显示次数（用于间隔计算）
    private var isShowingChapterEndAd = false  // 标记是否正在显示章节结束广告
    private var isBannerAdLoaded = false  // 标记Banner广告是否已加载
    private var bannerAdClosedAtChapter = -1  // 用户关闭Banner广告时的章节索引，-1表示未关闭
    private var isShowingReminderDialog = false  // 标记是否正在显示阅读提醒对话框
    private var reminderCheckJob: Job? = null  // 阅读提醒检查任务
    private val handler by lazy { buildMainHandler() }
    private val screenOffRunnable by lazy { Runnable { keepScreenOn(false) } }
    private val executor = ReadBook.executor
    private val upSeekBarThrottle = throttle(200) {
        runOnUiThread {
            upSeekBarProgress()
            binding.readMenu.upSeekBar()
        }
    }

    //恢复跳转前进度对话框的交互结果
    private var confirmRestoreProcess: Boolean? = null
    private val networkChangedListener by lazy {
        NetworkChangedListener(this)
    }
    private var justInitData: Boolean = false
    private var syncDialog: AlertDialog? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        binding.cursorLeft.setColorFilter(accentColor)
        binding.cursorRight.setColorFilter(accentColor)
        binding.cursorLeft.setOnTouchListener(this)
        binding.cursorRight.setOnTouchListener(this)
        window.setBackgroundDrawable(null)
        upScreenTimeOut()
        ReadBook.register(this)
        
        // 预先设置 Banner 广告容器高度，确保页面排版时使用正确的高度
        presetBannerAdContainerHeight()
        
        onBackPressedDispatcher.addCallback(this) {
            if (isShowingSearchResult) {
                exitSearchMenu()
                restoreLastBookProcess()
                return@addCallback
            }
            //拦截返回供恢复阅读进度
            if (ReadBook.lastBookProgress != null && confirmRestoreProcess != false) {
                restoreLastBookProcess()
                return@addCallback
            }
            if (BaseReadAloudService.isPlay()) {
                ReadAloud.pause(this@ReadBookActivity)
                toastOnUi(R.string.read_aloud_pause)
                return@addCallback
            }
            if (isAutoPage) {
                autoPageStop()
                return@addCallback
            }
            if (getPrefBoolean("disableReturnKey") && !menuLayoutIsVisible) {
                return@addCallback
            }
            finish()
        }
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        viewModel.initReadBookConfig(intent)
        Looper.myQueue().addIdleHandler {
            checkBookPasswordAndInit()
            false
        }
        justInitData = true
    }

    /**
     * 检查书籍密码并初始化
     */
    private fun checkBookPasswordAndInit() {
        val bookUrl = intent.getStringExtra("bookUrl")
        val book = when {
            bookUrl.isNullOrEmpty() -> appDb.bookDao.lastReadBook
            else -> appDb.bookDao.getBook(bookUrl)
        }
        
        // 如果书籍已经验证过密码，跳过验证
        if (book != null && book.hasPassword() && !verifiedPasswordBooks.contains(book.bookUrl)) {
            // 书籍有密码且未验证过，显示密码验证对话框
            BookPasswordDialog.show(supportFragmentManager, object : BookPasswordDialog.Callback {
                override fun onPasswordInput(password: String) {
                    if (book.verifyPassword(password)) {
                        // 密码正确，记录已验证状态，关闭对话框并继续初始化
                        verifiedPasswordBooks.add(book.bookUrl)
                        dismissDialogFragment<BookPasswordDialog>()
                        viewModel.initData(intent)
                    } else {
                        // 密码错误
                        toastOnUi(R.string.password_error)
                        finish()
                    }
                }

                override fun onCancel() {
                    // 用户取消，退出阅读界面
                    finish()
                }
            })
        } else {
            // 没有密码或已验证，直接初始化
            viewModel.initData(intent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.initData(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        upSystemUiVisibility()
        if (hasFocus) {
            binding.readMenu.upBrightnessState()
        } else if (!menuLayoutIsVisible) {
            ReadBook.cancelPreDownloadTask()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        upSystemUiVisibility()
        binding.readView.upStatusBar()
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        if (!isTopResumedActivity) {
            ReadBook.cancelPreDownloadTask()
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onResume() {
        super.onResume()
        ReadBook.readStartTime = System.currentTimeMillis()
        if (bookChanged) {
            bookChanged = false
            ReadBook.callBack = this
            viewModel.initData(intent)
            justInitData = true
        } else {
            //web端阅读时，app处于阅读界面，本地记录会覆盖web保存的进度，在此处恢复
            ReadBook.webBookProgress?.let {
                ReadBook.setProgress(it)
                ReadBook.webBookProgress = null
            }
        }
        upSystemUiVisibility()
        registerReceiver(timeBatteryReceiver, timeBatteryReceiver.filter)
        binding.readView.upTime()
        screenOffTimerStart()
        // 网络监听，当从无网切换到网络环境时同步进度（注意注册的同时就会收到监听，因此界面激活时无需重复执行同步操作）
        networkChangedListener.register()
        networkChangedListener.onNetworkChanged = {
            // 当网络是可用状态且无需初始化时同步进度（初始化中已有同步进度逻辑）
            if (AppConfig.syncBookProgressPlus && NetworkUtils.isAvailable() && !justInitData) {
                ReadBook.syncProgress({ progress -> sureNewProgress(progress) })
            }
            // 网络恢复时尝试加载Banner广告（之前因无网络跳过的情况）
            if (NetworkUtils.isAvailable() && !isBannerAdLoaded && !isBannerAdLoading) {
                loadBannerAdIfNeeded()
            }
        }
        
        // 启动阅读计时器
        startReadingTimer()
        
        // 开始检查阅读提醒
        startReminderCheck()
    }

    override fun onPause() {
        super.onPause()
        autoPageStop()
        backupJob?.cancel()
        ReadBook.saveRead()
        ReadBook.cancelPreDownloadTask()
        unregisterReceiver(timeBatteryReceiver)
        upSystemUiVisibility()
        if (!BuildConfig.DEBUG) {
            if (AppConfig.syncBookProgressPlus) {
                ReadBook.syncProgress()
            } else {
                ReadBook.uploadProgress()
            }
            Backup.autoBack(this)
        }
        justInitData = false
        networkChangedListener.unRegister()
        
        // 暂停阅读计时器
        pauseReadingTimer()
        
        // 停止阅读提醒检查
        stopReminderCheck()
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.book_read, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        this.menu = menu
        upMenu()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onMenuOpened(featureId: Int, menu: Menu): Boolean {
        menu.findItem(R.id.menu_same_title_removed)?.isChecked =
            ReadBook.curTextChapter?.sameTitleRemoved == true
        return super.onMenuOpened(featureId, menu)
    }

    /**
     * 更新菜单
     */
    private fun upMenu() {
        val menu = menu ?: return
        val book = ReadBook.book ?: return
        val onLine = !book.isLocal
        for (i in 0 until menu.size) {
            val item = menu[i]
            when (item.groupId) {
                R.id.menu_group_on_line -> item.isVisible = false
                R.id.menu_group_text -> item.isVisible = book.isLocalTxt
                R.id.menu_group_epub -> item.isVisible = book.isEpub
                else -> when (item.itemId) {
                    R.id.menu_enable_replace -> {
                        item.isVisible = false
                        item.isChecked = book.getUseReplaceRule()
                    }
                    R.id.menu_re_segment -> item.isChecked = book.getReSegment()
//                    R.id.menu_enable_review -> {
//                        item.isVisible = BuildConfig.DEBUG
//                        item.isChecked = AppConfig.enableReview
//                    }

                    R.id.menu_reverse_content -> item.isVisible = onLine
                    R.id.menu_del_ruby_tag -> item.isChecked = book.getDelTag(Book.rubyTag)
                    R.id.menu_del_h_tag -> item.isChecked = book.getDelTag(Book.hTag)
                }
            }
        }
        lifecycleScope.launch {
            menu.findItem(R.id.menu_get_progress)?.isVisible = withContext(IO) {
                AppWebDav.isOk
            }
            menu.findItem(R.id.menu_cover_progress)?.isVisible = withContext(IO) {
                AppWebDav.isOk
            }
        }
    }

    /**
     * 菜单
     */
    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_change_source,
            R.id.menu_book_change_source -> {
                binding.readMenu.runMenuOut()
                ReadBook.book?.let {
                    showDialogFragment(ChangeBookSourceDialog(it.name, it.author))
                }
            }

            R.id.menu_chapter_change_source -> lifecycleScope.launch {
                val book = ReadBook.book ?: return@launch
                val chapter =
                    appDb.bookChapterDao.getChapter(book.bookUrl, ReadBook.durChapterIndex)
                        ?: return@launch
                binding.readMenu.runMenuOut()
                showDialogFragment(
                    ChangeChapterSourceDialog(book.name, book.author, chapter.index, chapter.title)
                )
            }

            R.id.menu_refresh,
            R.id.menu_refresh_dur -> {
                if (ReadBook.bookSource == null) {
                    upContent()
                } else {
                    ReadBook.book?.let {
                        ReadBook.curTextChapter = null
                        binding.readView.upContent()
                        viewModel.refreshContentDur(it)
                    }
                }
            }

            R.id.menu_refresh_after -> {
                if (ReadBook.bookSource == null) {
                    upContent()
                } else {
                    ReadBook.book?.let {
                        ReadBook.clearTextChapter()
                        binding.readView.upContent()
                        viewModel.refreshContentAfter(it)
                    }
                }
            }

            R.id.menu_refresh_all -> {
                if (ReadBook.bookSource == null) {
                    upContent()
                } else {
                    ReadBook.book?.let {
                        refreshContentAll(it)
                    }
                }
            }

            R.id.menu_download -> showDownloadDialog()
            R.id.menu_add_bookmark -> addBookmark()
            R.id.menu_simulated_reading -> showSimulatedReading()
            R.id.menu_edit_content -> showDialogFragment(ContentEditDialog())
            R.id.menu_update_toc -> ReadBook.book?.let {
                if (it.isEpub) {
                    BookHelp.clearCache(it)
                    EpubFile.clear()
                }
                if (it.isMobi) {
                    MobiFile.clear()
                }
                loadChapterList(it)
            }

            R.id.menu_enable_replace -> changeReplaceRuleState()
            R.id.menu_re_segment -> ReadBook.book?.let {
                it.setReSegment(!it.getReSegment())
                item.isChecked = it.getReSegment()
                ReadBook.loadContent(false)
            }

//            R.id.menu_enable_review -> {
//                AppConfig.enableReview = !AppConfig.enableReview
//                item.isChecked = AppConfig.enableReview
//                ReadBook.loadContent(false)
//            }

            R.id.menu_del_ruby_tag -> ReadBook.book?.let {
                item.isChecked = !item.isChecked
                if (item.isChecked) {
                    it.addDelTag(Book.rubyTag)
                } else {
                    it.removeDelTag(Book.rubyTag)
                }
                refreshContentAll(it)
            }

            R.id.menu_del_h_tag -> ReadBook.book?.let {
                item.isChecked = !item.isChecked
                if (item.isChecked) {
                    it.addDelTag(Book.hTag)
                } else {
                    it.removeDelTag(Book.hTag)
                }
                refreshContentAll(it)
            }

            R.id.menu_page_anim -> showPageAnimConfig {
                binding.readView.upPageAnim()
                ReadBook.loadContent(false)
            }

            R.id.menu_log -> showDialogFragment<AppLogDialog>()
            R.id.menu_toc_regex -> showDialogFragment(
                TxtTocRuleDialog(ReadBook.book?.tocUrl)
            )

            R.id.menu_reverse_content -> ReadBook.book?.let {
                viewModel.reverseContent(it)
            }

            R.id.menu_image_style -> {
                val imgStyles =
                    arrayListOf(
                        Book.imgStyleDefault, Book.imgStyleFull, Book.imgStyleText,
                        Book.imgStyleSingle
                    )
                selector(
                    R.string.image_style,
                    imgStyles
                ) { _, index ->
                    val imageStyle = imgStyles[index]
                    ReadBook.book?.setImageStyle(imageStyle)
                    if (imageStyle == Book.imgStyleSingle) {
                        ReadBook.book?.setPageAnim(0)  // 切换图片样式single后，自动切换为覆盖
                        binding.readView.upPageAnim()
                    }
                    ReadBook.loadContent(false)
                }
            }

            R.id.menu_get_progress -> ReadBook.book?.let {
                viewModel.syncBookProgress(it) { progress ->
                    sureSyncProgress(progress)
                }
            }

            R.id.menu_cover_progress -> ReadBook.book?.let {
                ReadBook.uploadProgress(true) { toastOnUi(R.string.upload_book_success) }
            }

            R.id.menu_same_title_removed -> {
                ReadBook.book?.let {
                    val contentProcessor = ContentProcessor.get(it)
                    val textChapter = ReadBook.curTextChapter
                    if (textChapter != null
                        && !textChapter.sameTitleRemoved
                        && !contentProcessor.removeSameTitleCache.contains(
                            textChapter.chapter.getFileName("nr")
                        )
                    ) {
                        toastOnUi("未找到可移除的重复标题")
                    }
                }
                viewModel.reverseRemoveSameTitle()
            }

            R.id.menu_effective_replaces -> showDialogFragment<EffectiveReplacesDialog>()

            R.id.menu_help -> showHelp()
        }
        return super.onCompatOptionsItemSelected(item)
    }

    private fun refreshContentAll(book: Book) {
        ReadBook.clearTextChapter()
        binding.readView.upContent()
        viewModel.refreshContentAll(book)
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        return onCompatOptionsItemSelected(item)
    }

    /**
     * 按键拦截,显示菜单
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val action = event.action
        val isDown = action == 0

        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (isDown && !binding.readMenu.canShowMenu) {
                binding.readMenu.runMenuIn()
                return true
            }
            if (!isDown && !binding.readMenu.canShowMenu) {
                binding.readMenu.canShowMenu = true
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * 鼠标滚轮事件
     */
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (0 != (event.source and InputDevice.SOURCE_CLASS_POINTER)) {
            if (event.action == MotionEvent.ACTION_SCROLL) {
                val axisValue = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                LogUtils.d("onGenericMotionEvent", "axisValue = $axisValue")
                // 获得垂直坐标上的滚动方向
                if (axisValue < 0.0f) { // 滚轮向下滚
                    mouseWheelPage(PageDirection.NEXT)
                } else { // 滚轮向上滚
                    mouseWheelPage(PageDirection.PREV)
                }
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }

    /**
     * 按键事件
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (menuLayoutIsVisible) {
            return super.onKeyDown(keyCode, event)
        }
        val longPress = event.repeatCount > 0
        when {
            isPrevKey(keyCode) -> {
                handleKeyPage(PageDirection.PREV, longPress)
                return true
            }

            isNextKey(keyCode) -> {
                handleKeyPage(PageDirection.NEXT, longPress)
                return true
            }
        }
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> if (volumeKeyPage(PageDirection.PREV, longPress)) {
                return true
            }

            KeyEvent.KEYCODE_VOLUME_DOWN -> if (volumeKeyPage(PageDirection.NEXT, longPress)) {
                return true
            }

            KeyEvent.KEYCODE_PAGE_UP -> {
                handleKeyPage(PageDirection.PREV, longPress)
                return true
            }

            KeyEvent.KEYCODE_PAGE_DOWN -> {
                handleKeyPage(PageDirection.NEXT, longPress)
                return true
            }

            KeyEvent.KEYCODE_SPACE -> {
                handleKeyPage(PageDirection.NEXT, longPress)
                return true
            }
        }

        return super.onKeyDown(keyCode, event)
    }

    /**
     * 松开按键事件
     */
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (volumeKeyPage(PageDirection.NONE, false)) {
                    return true
                }
            }

        }
        return super.onKeyUp(keyCode, event)
    }

    /**
     * view触摸,文字选择
     */
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(v: View, event: MotionEvent): Boolean = binding.run {
        if (!binding.readView.isTextSelected) {
            return false
        }
        when (event.action) {
            MotionEvent.ACTION_DOWN -> textActionMenu.dismiss()
            MotionEvent.ACTION_MOVE -> {
                when (v.id) {
                    R.id.cursor_left -> if (!readView.curPage.getReverseStartCursor()) {
                        readView.curPage.selectStartMove(
                            event.rawX + cursorLeft.width,
                            event.rawY - cursorLeft.height
                        )
                    } else {
                        readView.curPage.selectEndMove(
                            event.rawX - cursorRight.width,
                            event.rawY - cursorRight.height
                        )
                    }

                    R.id.cursor_right -> if (readView.curPage.getReverseEndCursor()) {
                        readView.curPage.selectStartMove(
                            event.rawX + cursorLeft.width,
                            event.rawY - cursorLeft.height
                        )
                    } else {
                        readView.curPage.selectEndMove(
                            event.rawX - cursorRight.width,
                            event.rawY - cursorRight.height
                        )
                    }
                }
            }

            MotionEvent.ACTION_UP -> {
                readView.curPage.resetReverseCursor()
                showTextActionMenu()
            }
        }
        return true
    }

    /**
     * 更新文字选择开始位置
     */
    override fun upSelectedStart(x: Float, y: Float, top: Float) = binding.run {
        cursorLeft.x = x - cursorLeft.width
        cursorLeft.y = y
        cursorLeft.visible(true)
        textMenuPosition.x = x
        textMenuPosition.y = top
    }

    /**
     * 更新文字选择结束位置
     */
    override fun upSelectedEnd(x: Float, y: Float) = binding.run {
        cursorRight.x = x
        cursorRight.y = y
        cursorRight.visible(true)
    }

    /**
     * 取消文字选择
     */
    override fun onCancelSelect() = binding.run {
        cursorLeft.invisible()
        cursorRight.invisible()
        textActionMenu.dismiss()
    }

    override fun onLongScreenshotTouchEvent(event: MotionEvent): Boolean {
        return binding.readView.onTouchEvent(event)
    }

    /**
     * 显示文本操作菜单
     */
    override fun showTextActionMenu() {
        val navigationBarHeight =
            if (!ReadBookConfig.hideNavigationBar && navigationBarGravity == Gravity.BOTTOM)
                binding.navigationBar.height else 0
        textActionMenu.show(
            binding.textMenuPosition,
            binding.root.height + navigationBarHeight,
            binding.textMenuPosition.x.toInt(),
            binding.textMenuPosition.y.toInt(),
            binding.cursorLeft.y.toInt() + binding.cursorLeft.height,
            binding.cursorRight.x.toInt(),
            binding.cursorRight.y.toInt() + binding.cursorRight.height
        )
    }

    /**
     * 当前选择的文本
     */
    override val selectedText: String get() = binding.readView.getSelectText()

    /**
     * 文本选择菜单操作
     */
    override fun onMenuItemSelected(itemId: Int): Boolean {
        when (itemId) {
            R.id.menu_aloud -> when (AppConfig.contentSelectSpeakMod) {
                1 -> lifecycleScope.launch {
                    binding.readView.aloudStartSelect()
                }

                else -> speak(binding.readView.getSelectText())
            }

            R.id.menu_bookmark -> binding.readView.curPage.let {
                val bookmark = it.createBookmark()
                if (bookmark == null) {
                    toastOnUi(R.string.create_bookmark_error)
                } else {
                    showDialogFragment(BookmarkDialog(bookmark))
                }
                return true
            }

            R.id.menu_highlight -> binding.readView.curPage.let {
                val bookmark = it.createBookmark()
                if (bookmark == null) {
                    toastOnUi(R.string.create_bookmark_error)
                } else {
                    bookmark.type = Bookmark.TYPE_HIGHLIGHT
                    lifecycleScope.launch {
                        withContext(IO) {
                            appDb.bookmarkDao.insert(bookmark)
                        }
                        ReadBook.addHighlight(bookmark)
                        ReadBook.curTextChapter?.let { chapter ->
                            chapter.pages.forEach { page -> page.invalidateAll() }
                        }
                        binding.readView.curPage.invalidate()
                        toastOnUi(R.string.highlight_added)
                    }
                }
                return true
            }

            R.id.menu_note -> binding.readView.curPage.let {
                val bookmark = it.createBookmark()
                if (bookmark == null) {
                    toastOnUi(R.string.create_bookmark_error)
                } else {
                    bookmark.type = Bookmark.TYPE_NOTE
                    showDialogFragment(BookmarkDialog(bookmark))
                }
                return true
            }

            R.id.menu_replace -> {
                val scopes = arrayListOf<String>()
                ReadBook.book?.name?.let {
                    scopes.add(it)
                }
                ReadBook.bookSource?.bookSourceUrl?.let {
                    scopes.add(it)
                }
                val text = selectedText.lineSequence().map { it.trim() }.joinToString("\n")
                replaceActivity.launch(
                    ReplaceEditActivity.startIntent(
                        this,
                        pattern = text,
                        scope = scopes.joinToString(";")
                    )
                )
                return true
            }

            R.id.menu_search_content -> {
                viewModel.searchContentQuery = selectedText
                openSearchActivity(selectedText)
                return true
            }

            R.id.menu_split_chapter -> {
                val splitInfo = binding.readView.getSplitChapterInfo()
                if (splitInfo == null) {
                    toastOnUi(R.string.split_chapter_fail)
                    return true
                }
                showSplitChapterConfirmDialog(splitInfo)
                return true
            }


        }
        return false
    }

    /**
     * 文本选择菜单操作完成
     */
    override fun onMenuActionFinally() = binding.run {
        textActionMenu.dismiss()
        readView.cancelSelect()
    }

    private fun speak(text: String) {
        if (tts == null) {
            tts = TTS()
        }
        tts?.speak(text)
    }

    /**
     * 显示分章确认对话框
     */
    private fun showSplitChapterConfirmDialog(splitInfo: Triple<Int, Int, String>) {
        alert(R.string.split_chapter_confirm_title) {
            setMessage(getString(R.string.split_chapter_confirm_msg))
            negativeButton(R.string.cancel)
            positiveButton(R.string.confirm_continue) {
                performSplitChapter(splitInfo)
            }
        }
    }

    /**
     * 执行分章操作
     * @param splitInfo Triple<章节索引, 选中文字在章节内容中的字符位置, 选中的文字>
     */
    private fun performSplitChapter(splitInfo: Triple<Int, Int, String>) {
        val (chapterIndex, charPosInChapter, selectedText) = splitInfo
        val book = ReadBook.book ?: return
        lifecycleScope.launch(IO) {
            try {
                val bookUrl = book.bookUrl
                val currentChapter = appDb.bookChapterDao.getChapter(bookUrl, chapterIndex)
                    ?: return@launch
                // 新章节标题：取选中文字的第一行作为章名
                val newTitle = selectedText.lineSequence().firstOrNull()?.trim()
                    ?: selectedText.trim()
                // 获取当前章节之后的所有章节，需要更新它们的index
                val allChapters = appDb.bookChapterDao.getChapterList(bookUrl)
                // 计算新章节的 start/end 位置（针对本地TXT书籍）
                val currentStart = currentChapter.start
                val currentEnd = currentChapter.end
                // 计算分割点的字节位置
                // charPosInChapter 是字符位置，需要转换为字节位置
                var splitBytePos: Long? = null
                if (currentStart != null && currentEnd != null) {
                    // 本地TXT书籍，通过读取内容来计算字节位置
                    val content = io.legado.app.model.localBook.LocalBook.getContent(book, currentChapter)
                    if (content != null) {
                        // 取到分割点的文本
                        val textBeforeSplit = if (charPosInChapter <= content.length) {
                            content.substring(0, charPosInChapter)
                        } else {
                            content
                        }
                        val charset = book.charset ?: "UTF-8"
                        val bytesBeforeSplit = textBeforeSplit.toByteArray(charset(charset)).size
                        splitBytePos = currentStart + bytesBeforeSplit
                    }
                }

                // 将当前章节之后的所有章节 index + 1
                val chaptersToUpdate = allChapters.filter { it.index > chapterIndex }
                chaptersToUpdate.forEach { it.index += 1 }

                // 创建新章节
                val newChapter = BookChapter(
                    url = "${bookUrl}_manual_split_${System.currentTimeMillis()}",
                    title = newTitle,
                    isVolume = false,
                    baseUrl = currentChapter.baseUrl,
                    bookUrl = bookUrl,
                    index = chapterIndex + 1,
                    isVip = currentChapter.isVip,
                    isPay = currentChapter.isPay,
                    resourceUrl = currentChapter.resourceUrl,
                    tag = currentChapter.tag,
                    start = splitBytePos,
                    end = currentEnd,
                    startFragmentId = currentChapter.startFragmentId,
                    endFragmentId = currentChapter.endFragmentId,
                    isManualSplit = true
                )

                // 更新原章节的 end 位置
                if (splitBytePos != null) {
                    currentChapter.end = splitBytePos
                }

                // 保存到数据库
                appDb.bookChapterDao.insert(currentChapter)
                appDb.bookChapterDao.insert(newChapter)
                if (chaptersToUpdate.isNotEmpty()) {
                    appDb.bookChapterDao.insert(*chaptersToUpdate.toTypedArray())
                }

                // 更新书籍的总章节数
                book.totalChapterNum = allChapters.size + 1
                appDb.bookDao.update(book)

                withContext(Main) {
                    // 刷新阅读内容
                    ReadBook.chapterSize = book.totalChapterNum
                    ReadBook.loadContent(resetPageOffset = true)
                    toastOnUi(R.string.split_chapter_success)
                }
            } catch (e: Exception) {
                AppLog.put("分章失败\n${e.localizedMessage}", e)
                withContext(Main) {
                    toastOnUi(R.string.split_chapter_fail)
                }
            }
        }
    }

    /**
     * 鼠标滚轮翻页
     */
    private fun mouseWheelPage(direction: PageDirection) {
        if (menuLayoutIsVisible || !AppConfig.mouseWheelPage) {
            return
        }
        keyPageDebounce(direction, mouseWheel = true, longPress = false)
    }

    /**
     * 音量键翻页
     */
    private fun volumeKeyPage(direction: PageDirection, longPress: Boolean): Boolean {
        if (!AppConfig.volumeKeyPage) {
            return false
        }
        if (!AppConfig.volumeKeyPageOnPlay && BaseReadAloudService.isPlay()) {
            return false
        }
        handleKeyPage(direction, longPress)
        return true
    }

    private fun handleKeyPage(direction: PageDirection, longPress: Boolean) {
        if (AppConfig.keyPageOnLongPress || direction == PageDirection.NONE) {
            keyPage(direction)
        } else {
            keyPageDebounce(direction, longPress = longPress)
        }
    }

    private fun keyPageDebounce(
        direction: PageDirection,
        mouseWheel: Boolean = false,
        longPress: Boolean
    ) {
        if (longPress) {
            return
        }
        nextPageDebounce.apply {
            wait = if (mouseWheel) 200L else 600L
            leading = !mouseWheel
            trailing = mouseWheel
        }
        prevPageDebounce.apply {
            wait = if (mouseWheel) 200L else 600L
            leading = !mouseWheel
            trailing = mouseWheel
        }
        when (direction) {
            PageDirection.NEXT -> nextPageDebounce.invoke()
            PageDirection.PREV -> prevPageDebounce.invoke()
            else -> {}
        }
    }

    private fun keyPage(direction: PageDirection) {
        binding.readView.cancelSelect()
        binding.readView.pageDelegate?.isCancel = false
        binding.readView.pageDelegate?.keyTurnPage(direction)
    }

    override fun upMenuView() {
        handler.post {
            upMenu()
            binding.readMenu.upBookView()
        }
    }

    override fun loadChapterList(book: Book) {
        ReadBook.upMsg(getString(R.string.toc_updateing))
        viewModel.loadChapterList(book)
    }

    // 标记是否因隐藏Banner广告而触发的内容加载，避免死循环
    private var isLoadingContentForBannerHide = false
    
    /**
     * 内容加载完成
     */
    override fun contentLoadFinish() {
        if (intent.getBooleanExtra("readAloud", false)) {
            intent.removeExtra("readAloud")
            ReadBook.readAloud()
        }
        loadStates = true
        
        // 如果是因为隐藏Banner广告触发的内容加载，不再重复检查广告
        if (isLoadingContentForBannerHide) {
            isLoadingContentForBannerHide = false
            return
        }
        
        // 内容加载完成后，尝试加载Banner广告
        loadBannerAdIfNeeded()
    }

    /**
     * 更新内容
     */
    override fun upContent(
        relativePosition: Int,
        resetPageOffset: Boolean,
        success: (() -> Unit)?
    ) {
        lifecycleScope.launch {
            binding.readView.upContent(relativePosition, resetPageOffset)
            if (relativePosition == 0) {
                upSeekBarProgress()
            }
            loadStates = false
            success?.invoke()
        }
    }

    override suspend fun upContentAwait(
        relativePosition: Int,
        resetPageOffset: Boolean,
        success: (() -> Unit)?
    ) = withContext(Main.immediate) {
        binding.readView.upContent(relativePosition, resetPageOffset)
        if (relativePosition == 0) {
            upSeekBarProgress()
        }
        loadStates = false
    }

    override fun upPageAnim(upRecorder: Boolean) {
        lifecycleScope.launch {
            binding.readView.upPageAnim(upRecorder)
        }
    }

    override fun notifyBookChanged() {
        bookChanged = true
        if (!ReadBook.inBookshelf) {
            viewModel.removeFromBookshelf { super.finish() }
        }
    }

    override fun cancelSelect() {
        runOnUiThread {
            binding.readView.cancelSelect()
        }
    }

    /**
     * 页面改变
     */
    override fun pageChanged() {
        pageChanged = true
        binding.readView.onPageChange()
        handler.post {
            upSeekBarProgress()
        }
        executor.execute {
            startBackupJob()
        }
        // 检测章节变化，触发章节结束广告
        checkAndShowChapterEndAd()
    }

    /**
     * 更新进度条位置
     */
    private fun upSeekBarProgress() {
        val progress = when (AppConfig.progressBarBehavior) {
            "page" -> ReadBook.durPageIndex
            else /* chapter */ -> ReadBook.durChapterIndex
        }
        binding.readMenu.setSeekPage(progress)
    }

    /**
     * 显示菜单
     */
    override fun showMenuBar() {
        binding.readMenu.runMenuIn()
    }

    override val oldBook: Book?
        get() = ReadBook.book

    override fun changeTo(source: BookSource, book: Book, toc: List<BookChapter>) {
        if (!book.isAudio) {
            viewModel.changeTo(book, toc)
        } else {
            ReadAloud.stop(this)
            lifecycleScope.launch {
                withContext(IO) {
                    ReadBook.book?.migrateTo(book, toc)
                    book.removeType(BookType.updateError)
                    ReadBook.book?.delete()
                    appDb.bookDao.insert(book)
                }
                startActivityForBook(book)
                finish()
            }
        }
    }

    override fun replaceContent(content: String) {
        ReadBook.book?.let {
            viewModel.saveContent(it, content)
        }
    }

    override fun showActionMenu() {
        when {
            BaseReadAloudService.isRun -> showReadAloudDialog()
            isAutoPage -> showDialogFragment<AutoReadDialog>()
            isShowingSearchResult -> binding.searchMenu.runMenuIn()
            else -> binding.readMenu.runMenuIn()
        }
    }

    /**
     * 显示朗读菜单
     */
    override fun showReadAloudDialog() {
        showDialogFragment<ReadAloudDialog>()
    }

    /**
     * 自动翻页
     */
    override fun autoPage() {
        ReadAloud.stop(this)
        if (isAutoPage) {
            autoPageStop()
        } else {
            binding.readView.autoPager.start()
            binding.readMenu.setAutoPage(true)
            screenTimeOut = -1L
            screenOffTimerStart()
        }
    }

    override fun autoPageStop() {
        if (isAutoPage) {
            binding.readView.autoPager.stop()
            binding.readMenu.setAutoPage(false)
            dismissDialogFragment<AutoReadDialog>()
            upScreenTimeOut()
        }
    }

    override fun openSourceEditActivity() {
        ReadBook.bookSource?.let {
            sourceEditActivity.launch {
                putExtra("sourceUrl", it.bookSourceUrl)
            }
        }
    }

    override fun openBookInfoActivity() {
        ReadBook.book?.let {
            bookInfoActivity.launch {
                putExtra("name", it.name)
                putExtra("author", it.author)
            }
        }
    }

    /**
     * 替换
     */
    override fun openReplaceRule() {
        replaceActivity.launch(Intent(this, ReplaceRuleActivity::class.java))
    }

    /**
     * 打开目录
     */
    override fun openChapterList() {
        ReadBook.book?.let {
            tocActivity.launch(it.bookUrl)
        }
    }

    /**
     * 打开搜索界面
     */
    override fun openSearchActivity(searchWord: String?) {
        val book = ReadBook.book ?: return
        searchContentActivity.launch {
            putExtra("bookUrl", book.bookUrl)
            putExtra("searchWord", searchWord ?: viewModel.searchContentQuery)
            putExtra("searchResultIndex", viewModel.searchResultIndex)
            viewModel.searchResultList?.first()?.let {
                if (it.query == viewModel.searchContentQuery) {
                    IntentData.put("searchResultList", viewModel.searchResultList)
                }
            }
        }
    }

    /**
     * 禁用书源
     */
    override fun disableSource() {
        viewModel.disableSource()
    }

    /**
     * 显示阅读样式配置
     */
    override fun showReadStyle() {
        showDialogFragment<ReadStyleDialog>()
    }

    /**
     * 日夜模式切换，就地刷新阅读页面，避免Activity重建导致卡顿
     */
    override fun onDayNightChanged() {
        binding.readView.upBg()
        binding.readView.upStyle()
        binding.readView.upContent(resetPageOffset = false)
        binding.readMenu.reset()
        upBackgroundImage()
        setupSystemBar()
    }

    /**
     * 显示更多设置
     */
    override fun showMoreSetting() {
        showDialogFragment<MoreConfigDialog>()
    }

    override fun showSearchSetting() {
        showDialogFragment<MoreConfigDialog>()
    }

    /**
     * 更新状态栏,导航栏
     */
    override fun upSystemUiVisibility() {
        upSystemUiVisibility(isInMultiWindow, !menuLayoutIsVisible, bottomDialog > 0)
        upNavigationBarColor()
    }

    // 退出全文搜索
    override fun exitSearchMenu() {
        if (isShowingSearchResult) {
            isShowingSearchResult = false
            binding.searchMenu.invalidate()
            binding.searchMenu.invisible()
            ReadBook.clearSearchResult()
            binding.readView.cancelSelect(true)
        }
    }

    /* 恢复到 全文搜索/进度条跳转前的位置 */
    private fun restoreLastBookProcess() {
        if (confirmRestoreProcess == true) {
            ReadBook.restoreLastBookProgress()
        } else if (confirmRestoreProcess == null) {
            alert(R.string.draw) {
                setMessage(R.string.restore_last_book_process)
                yesButton {
                    confirmRestoreProcess = true
                    ReadBook.restoreLastBookProgress() //恢复启动全文搜索前的进度
                }
                noButton {
                    ReadBook.lastBookProgress = null
                    confirmRestoreProcess = false
                }
                onCancelled {
                    ReadBook.lastBookProgress = null
                    confirmRestoreProcess = false
                }
            }
        }
    }

    override fun showLogin() {
        ReadBook.bookSource?.let {
            startActivity<SourceLoginActivity> {
                putExtra("type", "bookSource")
                putExtra("key", it.bookSourceUrl)
            }
        }
    }

    override fun payAction() {
        val book = ReadBook.book ?: return
        if (book.isLocal) return
        val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, ReadBook.durChapterIndex)
        if (chapter == null) {
            toastOnUi("no chapter")
            return
        }
        alert(R.string.chapter_pay) {
            setMessage(chapter.title)
            yesButton {
                Coroutine.async(lifecycleScope) {
                    val source =
                        ReadBook.bookSource ?: throw NoStackTraceException("no book source")
                    val payAction = source.getContentRule().payAction
                    if (payAction.isNullOrBlank()) {
                        throw NoStackTraceException("no pay action")
                    }
                    val analyzeRule = AnalyzeRule(book, source)
                    analyzeRule.setCoroutineContext(coroutineContext)
                    analyzeRule.setBaseUrl(chapter.url)
                    analyzeRule.setChapter(chapter)
                    analyzeRule.evalJS(payAction).toString()
                }.onSuccess(IO) {
                    if (it.isAbsUrl()) {
                        startActivity<WebViewActivity> {
                            val bookSource = ReadBook.bookSource
                            putExtra("title", getString(R.string.chapter_pay))
                            putExtra("url", it)
                            putExtra("sourceOrigin", bookSource?.bookSourceUrl)
                            putExtra("sourceName", bookSource?.bookSourceName)
                            putExtra("sourceType", bookSource?.getSourceType())
                        }
                    } else if (it.isTrue()) {
                        //购买成功后刷新目录
                        ReadBook.book?.let {
                            ReadBook.curTextChapter = null
                            BookHelp.delContent(book, chapter)
                            loadChapterList(book)
                        }
                    }
                }.onError {
                    AppLog.put("执行购买操作出错\n${it.localizedMessage}", it, true)
                }
            }
            noButton()
        }
    }

    /**
     * 朗读按钮
     */
    override fun onClickReadAloud() {
        autoPageStop()
        when {
            !BaseReadAloudService.isRun -> {
                ReadAloud.upReadAloudClass()
                val scrollPageAnim = ReadBook.pageAnim() == 3
                if (scrollPageAnim) {
                    val pos = binding.readView.getReadAloudPos()
                    if (pos != null) {
                        val (index, line) = pos
                        if (ReadBook.durChapterIndex != index) {
                            ReadBook.openChapter(index, line.chapterPosition, false) {
                                ReadBook.readAloud(startPos = line.pagePosition)
                            }
                        } else {
                            ReadBook.durChapterPos = line.chapterPosition
                            ReadBook.readAloud(startPos = line.pagePosition)
                        }
                    } else {
                        ReadBook.readAloud()
                    }
                } else {
                    ReadBook.readAloud()
                }
            }

            BaseReadAloudService.pause -> {
                val scrollPageAnim = ReadBook.pageAnim() == 3
                if (scrollPageAnim && pageChanged) {
                    pageChanged = false
                    val pos = binding.readView.getReadAloudPos()
                    if (pos != null) {
                        val (index, line) = pos
                        if (ReadBook.durChapterIndex != index) {
                            ReadBook.openChapter(index, line.chapterPosition, false) {
                                ReadBook.readAloud(startPos = line.pagePosition)
                            }
                        } else {
                            ReadBook.durChapterPos = line.chapterPosition
                            ReadBook.readAloud(startPos = line.pagePosition)
                        }
                    } else {
                        ReadBook.readAloud()
                    }
                } else {
                    ReadAloud.resume(this)
                }
            }

            else -> ReadAloud.pause(this)
        }
    }

    override fun showHelp() {
        showHelp("readMenuHelp")
    }

    /**
     * 长按图片
     */
    @SuppressLint("RtlHardcoded")
    override fun onImageLongPress(x: Float, y: Float, src: String) {
        popupAction.setItems(
            listOf(
                SelectItem(getString(R.string.show), "show"),
                SelectItem(getString(R.string.refresh), "refresh"),
                SelectItem(getString(R.string.action_save), "save"),
                SelectItem(getString(R.string.menu), "menu"),
                SelectItem(getString(R.string.select_folder), "selectFolder")
            )
        )
        popupAction.onActionClick = {
            when (it) {
                "show" -> showDialogFragment(PhotoDialog(src))
                "refresh" -> viewModel.refreshImage(src)
                "save" -> {
                    val path = ACache.get().getAsString(AppConst.imagePathKey)
                    if (path.isNullOrEmpty()) {
                        selectImageDir.launch {
                            value = src
                        }
                    } else {
                        viewModel.saveImage(src, Uri.parse(path))
                    }
                }

                "menu" -> showActionMenu()
                "selectFolder" -> selectImageDir.launch()
            }
            popupAction.dismiss()
        }
        val navigationBarHeight =
            if (!ReadBookConfig.hideNavigationBar && navigationBarGravity == Gravity.BOTTOM)
                binding.navigationBar.height else 0
        popupAction.showAtLocation(
            binding.readView, Gravity.BOTTOM or Gravity.LEFT, x.toInt(),
            binding.root.height + navigationBarHeight - y.toInt()
        )
    }

    /**
     * colorSelectDialog
     */
    override fun onColorSelected(dialogId: Int, color: Int) = ReadBookConfig.durConfig.run {
        when (dialogId) {
            TEXT_COLOR -> {
                setCurTextColor(color)
                postEvent(EventBus.UP_CONFIG, arrayListOf(2, 6, 9, 11))
                if (AppConfig.readBarStyleFollowPage) {
                    postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
                }
            }

            BG_COLOR -> {
                setCurBg(0, "#${color.hexString}")
                postEvent(EventBus.UP_CONFIG, arrayListOf(1))
                if (AppConfig.readBarStyleFollowPage) {
                    postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
                }
            }

            TIP_COLOR -> {
                ReadTipConfig.tipColor = color
                postEvent(EventBus.TIP_COLOR, "")
                postEvent(EventBus.UP_CONFIG, arrayListOf(2))
            }

            TIP_DIVIDER_COLOR -> {
                ReadTipConfig.tipDividerColor = color
                postEvent(EventBus.TIP_COLOR, "")
                postEvent(EventBus.UP_CONFIG, arrayListOf(2))
            }
        }
    }

    /**
     * colorSelectDialog
     */
    override fun onDialogDismissed(dialogId: Int) = Unit

    override fun onTocRegexDialogResult(tocRegex: String) {
        ReadBook.book?.let {
            it.tocUrl = tocRegex
            loadChapterList(it)
        }
    }

    private fun sureSyncProgress(progress: BookProgress) {
        alert(R.string.get_book_progress) {
            setMessage(R.string.current_progress_exceeds_cloud)
            okButton {
                ReadBook.setProgress(progress)
            }
            noButton()
        }
    }

    /* 进度条跳转到指定章节 */
    override fun skipToChapter(index: Int) {
        ReadBook.saveCurrentBookProgress() //退出章节跳转恢复此时进度
        viewModel.openChapter(index)
    }

    /* 全文搜索跳转 */
    override fun navigateToSearch(searchResult: SearchResult, index: Int) {
        viewModel.searchResultIndex = index
        skipToSearch(searchResult)
    }

    override fun onMenuShow() {
        binding.readView.autoPager.pause()
    }

    override fun onMenuHide() {
        binding.readView.autoPager.resume()
    }

    override fun onLayoutPageCompleted(index: Int, page: TextPage) {
        upSeekBarThrottle.invoke()
        binding.readView.onLayoutPageCompleted(index, page)
    }

    /* 全文搜索跳转 */
    private fun skipToSearch(searchResult: SearchResult) {
        if (searchResult.chapterIndex != ReadBook.durChapterIndex) {
            viewModel.openChapter(searchResult.chapterIndex) {
                jumpToPosition(searchResult)
            }
        } else {
            jumpToPosition(searchResult)
        }
    }

    private fun jumpToPosition(searchResult: SearchResult) {
        val curTextChapter = ReadBook.curTextChapter ?: return
        binding.searchMenu.updateSearchInfo()
        val (pageIndex, lineIndex, charIndex, addLine, charIndex2) =
            viewModel.searchResultPositions(curTextChapter, searchResult)
        ReadBook.skipToPage(pageIndex) {
            isSelectingSearchResult = true
            binding.readView.curPage.selectStartMoveIndex(0, lineIndex, charIndex)
            when (addLine) {
                0 -> binding.readView.curPage.selectEndMoveIndex(
                    0,
                    lineIndex,
                    charIndex + viewModel.searchContentQuery.length - 1
                )

                1 -> binding.readView.curPage.selectEndMoveIndex(
                    0, lineIndex + 1, charIndex2
                )
                //consider change page, jump to scroll position
                -1 -> binding.readView.curPage.selectEndMoveIndex(1, 0, charIndex2)
            }
            binding.readView.isTextSelected = true
            isSelectingSearchResult = false
        }
    }

    override fun addBookmark() {
        val book = ReadBook.book
        val page = ReadBook.curTextChapter?.getPage(ReadBook.durPageIndex)
        if (book != null && page != null) {
            val bookmark = book.createBookMark().apply {
                chapterIndex = ReadBook.durChapterIndex
                chapterPos = ReadBook.durChapterPos
                chapterName = page.title
                bookText = page.text.trim()
            }
            showDialogFragment(BookmarkDialog(bookmark))
        }
    }

    override fun changeReplaceRuleState() {
        ReadBook.book?.let {
            it.setUseReplaceRule(!it.getUseReplaceRule())
            ReadBook.saveRead()
            menu?.findItem(R.id.menu_enable_replace)?.isChecked = it.getUseReplaceRule()
            viewModel.replaceRuleChanged()
        }
    }

    private fun startBackupJob() {
        backupJob?.cancel()
        backupJob = lifecycleScope.launch(IO) {
            delay(300000)
            ReadBook.book?.let {
                AppWebDav.uploadBookProgress(it)
                ensureActive()
                it.update()
                Backup.autoBack(this@ReadBookActivity)
            }
        }
    }

    override fun sureNewProgress(progress: BookProgress) {
        syncDialog?.dismiss()
        syncDialog = alert(R.string.get_book_progress) {
            setMessage(R.string.cloud_progress_exceeds_current)
            okButton {
                ReadBook.setProgress(progress)
            }
            noButton()
        }
    }

    override fun finish() {
        val book = ReadBook.book ?: return super.finish()

        if (ReadBook.inBookshelf) {
            return super.finish()
        }

        if (!AppConfig.showAddToShelfAlert) {
            viewModel.removeFromBookshelf { super.finish() }
        } else {
            alert(title = getString(R.string.add_to_bookshelf)) {
                setMessage(getString(R.string.check_add_bookshelf, book.name))
                okButton {
                    ReadBook.book?.removeType(BookType.notShelf)
                    ReadBook.book?.save()
                    ReadBook.inBookshelf = true
                    setResult(RESULT_OK)
                }
                noButton { viewModel.removeFromBookshelf { super.finish() } }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        tts?.clearTts()
        textActionMenu.dismiss()
        popupAction.dismiss()
        binding.readView.onDestroy()
        ReadBook.unregister(this)
        
        // 销毁Banner广告
        destroyBannerAd()
        
        if (!ReadBook.inBookshelf && !isChangingConfigurations) {
            viewModel.removeFromBookshelf(null)
        }
        // 真正退出时清除密码验证缓存，日夜模式切换时保留
        if (!isChangingConfigurations) {
            ReadBook.book?.bookUrl?.let { verifiedPasswordBooks.remove(it) }
        }
        if (!BuildConfig.DEBUG) {
            Backup.autoBack(this)
        }
    }

    override fun observeLiveBus() = binding.run {
        observeEvent<String>(EventBus.TIME_CHANGED) { readView.upTime() }
        observeEvent<Int>(EventBus.BATTERY_CHANGED) { readView.upBattery(it) }
        observeEvent<Boolean>(EventBus.MEDIA_BUTTON) {
            if (it) {
                onClickReadAloud()
            } else {
                ReadBook.readAloud(!BaseReadAloudService.pause)
            }
        }
        observeEvent<ArrayList<Int>>(EventBus.UP_CONFIG) {
            it.forEach { value ->
                when (value) {
                    0 -> upSystemUiVisibility()
                    1 -> readView.upBg()
                    2 -> readView.upStyle()
                    3 -> readView.upBgAlpha()
                    4 -> readView.upPageSlopSquare()
                    5 -> if (isInitFinish) ReadBook.loadContent(resetPageOffset = false)
                    6 -> readView.upContent(resetPageOffset = false)
                    8 -> ChapterProvider.upStyle()
                    9 -> readView.invalidateTextPage()
                    10 -> ChapterProvider.upLayout()
                    11 -> readView.submitRenderTask()
                }
            }
        }
        observeEvent<Int>(EventBus.ALOUD_STATE) {
            if (it == Status.STOP || it == Status.PAUSE) {
                ReadBook.curTextChapter?.let { textChapter ->
                    val page = textChapter.getPageByReadPos(ReadBook.durChapterPos)
                    if (page != null) {
                        page.removePageAloudSpan()
                        readView.upContent(resetPageOffset = false)
                    }
                }
            }
        }
        observeEventSticky<Int>(EventBus.TTS_PROGRESS) { chapterStart ->
            lifecycleScope.launch(IO) {
                if (BaseReadAloudService.isPlay()) {
                    ReadBook.curTextChapter?.let { textChapter ->
                        ReadBook.durChapterPos = chapterStart
                        val pageIndex = ReadBook.durPageIndex
                        val aloudSpanStart = chapterStart - textChapter.getReadLength(pageIndex)
                        textChapter.getPage(pageIndex)
                            ?.upPageAloudSpan(aloudSpanStart)
                        upContent()
                    }
                }
            }
        }
        observeEvent<Boolean>(PreferKey.keepLight) {
            upScreenTimeOut()
        }
        observeEvent<Boolean>(PreferKey.textSelectAble) {
            readView.curPage.upSelectAble(it)
        }
        observeEvent<String>(PreferKey.showBrightnessView) {
            readMenu.upBrightnessState()
        }
        observeEvent<List<SearchResult>>(EventBus.SEARCH_RESULT) {
            viewModel.searchResultList = it
        }
        observeEvent<Boolean>(EventBus.UPDATE_READ_ACTION_BAR) {
            readMenu.reset()
        }
        observeEvent<Boolean>(EventBus.UP_SEEK_BAR) {
            readMenu.upSeekBar()
        }
    }

    private fun upScreenTimeOut() {
        val keepLightPrefer = getPrefString(PreferKey.keepLight)?.toInt() ?: 0
        screenTimeOut = keepLightPrefer * 1000L
        screenOffTimerStart()
    }

    /**
     * 重置黑屏时间
     */
    override fun screenOffTimerStart() {
        handler.post {
            if (screenTimeOut < 0) {
                keepScreenOn(true)
                return@post
            }
            val t = screenTimeOut - sysScreenOffTime
            if (t > 0) {
                keepScreenOn(true)
                handler.removeCallbacks(screenOffRunnable)
                handler.postDelayed(screenOffRunnable, screenTimeOut)
            } else {
                keepScreenOn(false)
            }
        }
    }

    /**
     * 检测并显示章节结束广告
     * 
     * 当用户翻页导致章节变化时，检查是否需要显示章节结束广告。
     * 
     * 触发条件：
     * 1. 章节索引发生变化（从一章翻到另一章）
     * 2. 用户不是 VIP
     * 3. 章节结束广告已启用
     * 4. 当前没有正在显示的章节结束广告
     * 5. 满足章节间隔配置条件
     */
    private fun checkAndShowChapterEndAd() {
        try {
            val currentChapterIndex = ReadBook.durChapterIndex
            
            // 检查章节是否发生变化
            if (lastChapterIndex != -1 && lastChapterIndex != currentChapterIndex) {
                AppLog.put("章节变化检测: $lastChapterIndex -> $currentChapterIndex")
                
                // 章节变化时检查Banner广告是否需要重新加载（用户关闭后的再次展示）
                checkBannerAdOnChapterChange()
                
                // 避免重复显示广告
                if (isShowingChapterEndAd) {
                    AppLog.put("章节结束广告正在显示中，跳过")
                    lastChapterIndex = currentChapterIndex
                    return
                }
                
                // 异步检查是否应该显示广告
                lifecycleScope.launch {
                    try {
                        val shouldShow = AdManager.shouldShowAd(AdType.CHAPTER_END)
                        
                        if (shouldShow) {
                            // 检查章节间隔配置
                            val config = AdManager.getConfig()
                            val interval = config?.chapterEndInterval ?: 1
                            chapterEndAdShowCount++
                            
                            if (chapterEndAdShowCount >= interval) {
                                AppLog.put("准备显示章节结束广告，已跳过${chapterEndAdShowCount - 1}章，间隔配置: $interval")
                                chapterEndAdShowCount = 0  // 重置计数
                                showChapterEndAd()
                            } else {
                                AppLog.put("章节结束广告间隔未到，当前计数: $chapterEndAdShowCount，间隔配置: $interval")
                            }
                        } else {
                            AppLog.put("不满足章节结束广告显示条件")
                        }
                    } catch (e: Exception) {
                        AppLog.put("检查章节结束广告条件失败: ${e.message}", e)
                    }
                }
            }
            
            // 更新上一个章节索引
            lastChapterIndex = currentChapterIndex
        } catch (e: Exception) {
            AppLog.put("检测章节结束广告失败: ${e.message}", e)
        }
    }
    
    /**
     * 章节变化时检查Banner广告是否需要重新加载
     * 
     * 如果用户之前关闭了Banner广告，在阅读足够章节后需要重新展示
     */
    private fun checkBannerAdOnChapterChange() {
        try {
            // 如果Banner广告已加载，不需要检查
            if (isBannerAdLoaded) {
                return
            }
            
            // 如果用户没有关闭过广告，不需要检查
            if (bannerAdClosedAtChapter < 0) {
                return
            }
            
            val config = AdManager.getConfig()
            // 最少需要阅读1章才能再次展示
            val minChapters = maxOf(config?.bannerStartChapter ?: 1, 1)
            val chaptersReadSinceClose = ReadBook.durChapterIndex - bannerAdClosedAtChapter
            
            // 检查是否达到再次展示条件
            if (chaptersReadSinceClose >= minChapters) {
                AppLog.put("Banner广告达到再次展示条件，已阅读: $chaptersReadSinceClose 章，需要: $minChapters 章")
                // 重置关闭状态并尝试加载广告
                bannerAdClosedAtChapter = -1
                loadBannerAdIfNeeded()
            }
        } catch (e: Exception) {
            AppLog.put("检查Banner广告章节条件失败: ${e.message}", e)
        }
    }
    
    /**
     * 显示章节结束广告
     * 
     * 加载并展示插屏广告，广告关闭后继续正常阅读流程。
     */
    private fun showChapterEndAd() {
        try {
            isShowingChapterEndAd = true
            AppLog.put("准备启动章节结束广告全屏页面")
            
            // 使用 ActivityResult 启动章节广告全屏页面
            val intent = android.content.Intent(this, ChapterEndAdActivity::class.java)
            chapterEndAdActivity.launch(intent)
            
        } catch (e: Exception) {
            AppLog.put("显示章节结束广告失败: ${e.message}", e)
            isShowingChapterEndAd = false
        }
    }
    
    /**
     * 预先设置 Banner 广告容器高度
     * 
     * 在页面初始化时调用，确保 ChapterProvider 使用正确的高度进行排版。
     * 这样可以避免首次进入时广告覆盖内容的问题。
     * 
     * 逻辑：
     * 1. 先同步检查缓存的 VIP 状态，如果缓存显示是 VIP 则不显示容器
     * 2. 如果缓存显示非 VIP 或无缓存，先显示容器（避免闪烁）
     * 3. 异步刷新 VIP 状态，如果确认是 VIP 再隐藏容器
     */
    private fun presetBannerAdContainerHeight() {
        try {
            // 先同步检查配置
            val config = AdManager.getConfig()
            val bannerEnabled = config?.bannerEnabled ?: false
            
            if (!bannerEnabled) {
                ensureBannerContainerHidden()
                return
            }
            
            // 同步检查缓存的 VIP 状态（不发起网络请求）
            val cachedMemberInfo = io.legado.app.help.VipManager.getCachedMemberInfo()
            val isCachedVip = cachedMemberInfo?.isValid() ?: false
            val hasRewardVip = io.legado.app.help.VipManager.hasRewardVipBenefit()
            val hasLocalAdVip = io.legado.app.help.vip.OfflineVipManager.isAdVipValid()
            
            if (isCachedVip || hasRewardVip || hasLocalAdVip) {
                AppLog.put("VIP 用户（缓存/广告奖励），不显示 Banner 广告，隐藏容器")
                ensureBannerContainerHidden()
                return
            }
            
            // 非 VIP 用户：无论有无网络，都预设容器高度
            // 这样 ChapterProvider 从一开始就用正确的高度排版
            // 广告加载成功后只需填充内容，不需要改变高度，避免重排闪烁
            val density = resources.displayMetrics.density
            val bannerHeight = (60 * density).toInt()
            
            val container = binding.bannerAdContainer
            val layoutParams = container.layoutParams
            layoutParams.height = bannerHeight
            container.layoutParams = layoutParams
            container.visible(true)
            
            // 添加占位视图，背景跟随阅读主题，避免黑色空白
            addBannerPlaceholder(container)
            
            AppLog.put("预设 Banner 广告容器高度: $bannerHeight")
            
            // 异步刷新 VIP 状态确认
            lifecycleScope.launch {
                try {
                    val shouldShow = AdManager.shouldShowAd(AdType.BANNER)
                    if (!shouldShow && !isBannerAdLoaded) {
                        AppLog.put("VIP 用户（刷新确认），隐藏 Banner 广告占位框")
                        hideBannerAdContainer()
                    }
                } catch (e: Exception) {
                    AppLog.put("检查 Banner 广告条件失败: ${e.message}", e)
                }
            }
        } catch (e: Exception) {
            AppLog.put("预设 Banner 广告容器高度失败: ${e.message}", e)
        }
    }
    
    /**
     * 确保Banner容器隐藏（同步方法，不触发页面重新加载）
     */
    private fun ensureBannerContainerHidden() {
        try {
            val container = binding.bannerAdContainer
            container.removeAllViews()
            val layoutParams = container.layoutParams
            layoutParams.height = 0
            container.layoutParams = layoutParams
            container.visibility = android.view.View.GONE
        } catch (e: Exception) {
            AppLog.put("确保Banner容器隐藏失败: ${e.message}", e)
        }
    }
    
    /**
     * 为Banner容器添加占位视图
     * 背景色跟随阅读主题，显示"广告加载中..."提示文字
     */
    private fun addBannerPlaceholder(container: android.widget.FrameLayout) {
        try {
            container.removeAllViews()
            val placeholder = TextView(this).apply {
                text = "广告加载中..."
                textSize = 12f
                // 使用阅读主题的背景色和文字色
                val bgColor = io.legado.app.help.config.ReadBookConfig.bgMeanColor
                val txtColor = io.legado.app.help.config.ReadBookConfig.textColor
                setBackgroundColor(bgColor)
                setTextColor(android.graphics.Color.argb(
                    80,
                    android.graphics.Color.red(txtColor),
                    android.graphics.Color.green(txtColor),
                    android.graphics.Color.blue(txtColor)
                ))
                gravity = android.view.Gravity.CENTER
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            container.addView(placeholder)
        } catch (e: Exception) {
            AppLog.put("添加Banner占位视图失败: ${e.message}", e)
        }
    }
    
    /**
     * 加载Banner广告（如果需要）
     * 
     * 检查是否应该显示Banner广告，如果满足条件则加载并显示。
     * 
     * 触发条件：
     * 1. 用户不是 VIP
     * 2. Banner广告已启用
     * 3. Banner广告尚未加载
     * 4. 满足起始章节配置条件
     */
    // 标记是否正在加载Banner广告，避免重复请求
    private var isBannerAdLoading = false
    
    private fun loadBannerAdIfNeeded() {
        try {
            // 避免重复加载
            if (isBannerAdLoaded) {
                return
            }
            
            // 避免重复请求
            if (isBannerAdLoading) {
                return
            }
            
            // 无网络时不尝试加载广告，容器保持预设高度占位
            if (!NetworkUtils.isAvailable()) {
                AppLog.put("Banner广告：网络不可用，跳过加载，保持容器占位")
                return
            }
            
            // 如果用户在当前章节关闭过广告，本章内不再加载
            if (bannerAdClosedAtChapter == ReadBook.durChapterIndex) {
                AppLog.put("Banner广告在当前章节已被关闭，本章不再加载")
                return
            }
            
            isBannerAdLoading = true
            
            // 异步检查是否应该显示广告
            lifecycleScope.launch {
                try {
                    val shouldShow = AdManager.shouldShowAd(AdType.BANNER)
                    
                    if (shouldShow) {
                        // 检查起始章节配置
                        val config = AdManager.getConfig()
                        val startChapter = config?.bannerStartChapter ?: 0
                        val currentChapter = ReadBook.durChapterIndex + 1  // 转为实际章节数（从1开始）
                        
                        // 检查是否满足起始章节条件
                        if (currentChapter < startChapter) {
                            AppLog.put("Banner广告起始章节未到，当前章节: $currentChapter，起始章节配置: $startChapter")
                            hideBannerAdContainer()
                            isBannerAdLoading = false
                            return@launch
                        }
                        
                        // 检查用户是否关闭过广告，如果关闭过需要判断是否达到再次展示条件
                        if (bannerAdClosedAtChapter >= 0) {
                            // 用户关闭过广告，需要阅读 bannerStartChapter 章后再次展示（最少1章）
                            val minChapters = maxOf(startChapter, 1)
                            val chaptersReadSinceClose = ReadBook.durChapterIndex - bannerAdClosedAtChapter
                            if (chaptersReadSinceClose < minChapters) {
                                AppLog.put("Banner广告关闭后未达到再次展示条件，已阅读: $chaptersReadSinceClose 章，需要: $minChapters 章")
                                hideBannerAdContainer()
                                isBannerAdLoading = false
                                return@launch
                            } else {
                                // 达到再次展示条件，重置关闭状态
                                AppLog.put("Banner广告达到再次展示条件，重置关闭状态")
                                bannerAdClosedAtChapter = -1
                            }
                        }
                        
                        AppLog.put("准备加载Banner广告，当前章节: $currentChapter，起始章节配置: $startChapter")
                        showBannerAd()
                    } else {
                        AppLog.put("不满足Banner广告显示条件")
                        // 确保容器隐藏，使用全屏阅读
                        hideBannerAdContainer()
                        isBannerAdLoading = false
                    }
                } catch (e: Exception) {
                    AppLog.put("检查Banner广告条件失败: ${e.message}", e)
                    hideBannerAdContainer()
                    isBannerAdLoading = false
                }
            }
        } catch (e: Exception) {
            AppLog.put("加载Banner广告失败: ${e.message}", e)
            hideBannerAdContainer()
            isBannerAdLoading = false
        }
    }
    
    /**
     * 显示Banner广告
     * 
     * 加载并展示Banner广告到底部容器中。
     * 优先使用预加载的广告，如果没有则实时加载。
     * 广告加载失败时隐藏容器，使用全屏阅读。
     * 
     * 布局结构：
     * - 右上角工具栏：免广告按钮 + 关闭按钮
     * - 广告内容区域
     */
    private fun showBannerAd() {
        try {
            val container = binding.bannerAdContainer
            
            // 计算Banner高度（固定60dp，与穿山甲推荐一致）
            val density = resources.displayMetrics.density
            val bannerHeight = (60 * density).toInt()
            
            // 确保容器高度已设置（presetBannerAdContainerHeight 应该已经设置过）
            val currentHeight = container.layoutParams.height
            if (currentHeight != bannerHeight || container.visibility != View.VISIBLE) {
                val layoutParams = container.layoutParams
                layoutParams.height = bannerHeight
                container.layoutParams = layoutParams
                container.visible(true)
                binding.llReadContent.requestLayout()
            }
            
            // 创建带工具栏的Banner广告布局
            val bannerLayout = layoutInflater.inflate(R.layout.layout_banner_ad_container, container, false)
            val adContentContainer = bannerLayout.findViewById<FrameLayout>(R.id.fl_ad_content)
            val llAdToolbar = bannerLayout.findViewById<View>(R.id.ll_ad_toolbar)
            val tvNoAd = bannerLayout.findViewById<TextView>(R.id.tv_no_ad)
            val ivClose = bannerLayout.findViewById<ImageView>(R.id.iv_close)
            
            // 免广告按钮 - 跳转VIP购买页
            tvNoAd.setOnClickListener {
                AppLog.put("Banner广告：用户点击免广告按钮")
                try {
                    io.legado.app.ui.vip.VipPurchaseActivity.start(this)
                } catch (e: Exception) {
                    AppLog.put("跳转VIP页面失败: ${e.message}")
                }
            }
            
            // 关闭按钮 - 关闭广告，记录关闭时的章节
            ivClose.setOnClickListener {
                AppLog.put("Banner广告：用户点击关闭按钮")
                closeBannerAd()
            }
            
            // 创建广告回调
            val adCallback = object : SimpleAdCallback() {
                override fun onAdLoaded() {
                    AppLog.put("Banner广告加载成功")
                    isBannerAdLoaded = true
                    isBannerAdLoading = false
                    // 容器高度已预设，只需填充广告内容，不会触发重排
                    runOnUiThread {
                        container.removeAllViews()
                        container.addView(bannerLayout)
                        llAdToolbar.bringToFront()
                    }
                }
                
                override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                    AppLog.put("Banner广告加载失败: $errorMsg")
                    isBannerAdLoaded = false
                    isBannerAdLoading = false
                    // 加载失败，容器保持占位（高度不变），不触发重排
                    // 避免隐藏容器导致页面重排闪烁
                }
                
                override fun onAdShow() {
                    AppLog.put("Banner广告展示成功")
                }
                
                override fun onAdShowFailed(errorCode: Int, errorMsg: String) {
                    AppLog.put("Banner广告展示失败: $errorMsg")
                    isBannerAdLoaded = false
                    isBannerAdLoading = false
                }
                
                override fun onAdClicked() {
                    AppLog.put("Banner广告被点击")
                }
            }
            
            // 优先使用预加载的广告
            if (BannerAdPreloader.showPreloadedAd(adContentContainer, adCallback)) {
                AppLog.put("使用预加载的Banner广告")
                return
            }
            
            // 没有预加载的广告，实时加载
            AppLog.put("没有预加载广告，实时加载Banner广告")
            AdManager.showBannerAd(adContentContainer, adCallback)
        } catch (e: Exception) {
            AppLog.put("显示Banner广告失败: ${e.message}", e)
            isBannerAdLoaded = false
            isBannerAdLoading = false
        }
    }
    
    /**
     * 隐藏Banner广告容器
     * 
     * 隐藏Banner容器并恢复阅读视图为全屏。
     */
    private fun hideBannerAdContainer() {
        try {
            runOnUiThread {
                val container = binding.bannerAdContainer
                
                // 检查容器是否已经隐藏，避免重复操作
                if (container.visibility == android.view.View.GONE && container.layoutParams.height == 0) {
                    isBannerAdLoading = false
                    return@runOnUiThread
                }
                
                // 先移除所有子视图（广告内容）
                container.removeAllViews()
                
                // 设置容器高度为0并隐藏
                val layoutParams = container.layoutParams
                layoutParams.height = 0
                container.layoutParams = layoutParams
                container.visibility = android.view.View.GONE
                
                // 强制父布局重新测量
                binding.llReadContent.requestLayout()
                
                // 标记这次内容加载是因为隐藏Banner，避免死循环
                // （contentLoadFinish → loadBannerAdIfNeeded → 可能又触发hideBanner）
                isLoadingContentForBannerHide = true
                
                // 不需要手动调用 ChapterProvider.upViewSize 和 loadContent
                // banner 容器隐藏后，ContentTextView 高度变化会自动触发：
                // ContentTextView.onSizeChanged → ChapterProvider.upViewSize(正确的尺寸)
                // → notifyViewSizeChange → upLayout + postEvent(UP_CONFIG, [5])
                // → ReadBook.loadContent(resetPageOffset = false)
                // 之前手动用 ReadView 的高度调用 upViewSize 会传入错误的尺寸
                // （ReadView 高度包含 header/footer，比 ContentTextView 大），
                // 导致文字排版超出可见区域，底部文字被页脚遮挡
                
                AppLog.put("Banner广告容器已隐藏，恢复全屏阅读")
            }
        } catch (e: Exception) {
            AppLog.put("隐藏Banner广告容器失败: ${e.message}", e)
        }
        
        // 重置加载状态
        isBannerAdLoading = false
    }
    
    /**
     * 销毁Banner广告
     * 
     * 清理Banner广告资源。
     */
    private fun destroyBannerAd() {
        try {
            if (isBannerAdLoaded) {
                hideBannerAdContainer()
                isBannerAdLoaded = false
                AppLog.put("Banner广告已销毁")
            }
        } catch (e: Exception) {
            AppLog.put("销毁Banner广告失败: ${e.message}", e)
        }
    }
    
    /**
     * 关闭Banner广告
     * 
     * 用户主动关闭广告，记录关闭时的章节索引。
     * 下次展示需要阅读 bannerStartChapter 章后才会再次显示（最少1章）。
     */
    private fun closeBannerAd() {
        try {
            // 记录关闭时的章节索引
            bannerAdClosedAtChapter = ReadBook.durChapterIndex
            val config = AdManager.getConfig()
            // 最少需要阅读1章才能再次展示
            val minChapters = maxOf(config?.bannerStartChapter ?: 1, 1)
            
            AppLog.put("用户关闭Banner广告，当前章节索引: $bannerAdClosedAtChapter，需阅读 $minChapters 章后再次展示")
            
            // 隐藏广告容器
            hideBannerAdContainer()
            isBannerAdLoaded = false
            isBannerAdLoading = false
            
            // 清除预加载的广告缓存
            BannerAdPreloader.clearPreloadedAd()
            
        } catch (e: Exception) {
            AppLog.put("关闭Banner广告失败: ${e.message}", e)
        }
    }
    
    /**
     * Banner广告点击回调（已移除VIP奖励逻辑）
     * 
     * 之前用户点击Banner广告会授予VIP权益，现在已移除该逻辑。
     * VIP权益仅通过视频激励广告获取。
     */
    private fun startReadingTimer() {
        try {
            // 初始化计时器（如果尚未初始化）
            ReadingTimer.init(this)
            
            // 从广告配置中获取提醒阈值和延长时间
            val config = AdManager.getConfig()
            if (config != null) {
                ReadingTimer.setReminderThreshold(config.reminderThreshold)
                ReadingTimer.setExtensionTime(config.rewardExtension)
            }
            
            // 启动计时器
            ReadingTimer.start()
            
            AppLog.put("阅读计时器已启动")
        } catch (e: Exception) {
            AppLog.put("启动阅读计时器失败: ${e.message}", e)
        }
    }
    
    /**
     * 暂停阅读计时器
     * 
     * 在用户离开阅读页面时暂停计时器，保存当前累计时间。
     */
    private fun pauseReadingTimer() {
        try {
            ReadingTimer.pause()
            AppLog.put("阅读计时器已暂停")
        } catch (e: Exception) {
            AppLog.put("暂停阅读计时器失败: ${e.message}", e)
        }
    }
    
    /**
     * 开始检查阅读提醒
     * 
     * 启动定时任务，定期检查是否应该显示阅读提醒对话框。
     * 检查间隔为30秒。
     */
    private fun startReminderCheck() {
        try {
            // 取消之前的检查任务
            stopReminderCheck()
            
            // 启动新的检查任务
            reminderCheckJob = lifecycleScope.launch {
                while (isActive) {
                    // 每30秒检查一次
                    delay(30 * 1000L)
                    
                    // 检查是否应该显示提醒
                    checkAndShowReadingReminder()
                }
            }
            
            AppLog.put("阅读提醒检查已启动")
        } catch (e: Exception) {
            AppLog.put("启动阅读提醒检查失败: ${e.message}", e)
        }
    }
    
    /**
     * 停止检查阅读提醒
     * 
     * 取消定时检查任务。
     */
    private fun stopReminderCheck() {
        try {
            reminderCheckJob?.cancel()
            reminderCheckJob = null
            AppLog.put("阅读提醒检查已停止")
        } catch (e: Exception) {
            AppLog.put("停止阅读提醒检查失败: ${e.message}", e)
        }
    }
    
    /**
     * 检查并显示阅读提醒
     * 
     * 检查是否满足显示阅读提醒的条件，如果满足则显示提醒对话框。
     * 
     * 显示条件：
     * 1. 用户不是 VIP
     * 2. 阅读提醒广告已启用
     * 3. 达到阅读提醒阈值
     * 4. 当前没有正在显示的提醒对话框
     */
    private fun checkAndShowReadingReminder() {
        try {
            // 如果已经在显示提醒对话框，跳过
            if (isShowingReminderDialog) {
                return
            }
            
            // 检查是否应该显示提醒
            if (!ReadingTimer.shouldShowReminder()) {
                return
            }
            
            // 异步检查是否应该显示广告
            lifecycleScope.launch {
                try {
                    val shouldShow = AdManager.shouldShowAd(AdType.REMINDER)
                    
                    if (shouldShow) {
                        AppLog.put("准备显示阅读提醒对话框")
                        showReadingReminderDialog()
                    } else {
                        AppLog.put("不满足阅读提醒广告显示条件")
                    }
                } catch (e: Exception) {
                    AppLog.put("检查阅读提醒广告条件失败: ${e.message}", e)
                }
            }
        } catch (e: Exception) {
            AppLog.put("检查阅读提醒失败: ${e.message}", e)
        }
    }
    
    /**
     * 显示阅读提醒对话框
     * 
     * 显示阅读提醒对话框，提供"观看广告"和"关闭"两个选项。
     */
    private fun showReadingReminderDialog() {
        try {
            isShowingReminderDialog = true
            
            val readingTime = ReadingTimer.getCurrentTotalTime()
            
            ReadingReminderDialog.show(
                supportFragmentManager,
                readingTime,
                object : ReadingReminderDialog.Callback {
                    override fun onClose() {
                        AppLog.put("用户关闭阅读提醒对话框")
                        isShowingReminderDialog = false
                        // 重置累计时间，开始新的计时周期
                        ReadingTimer.resetAccumulatedTime()
                    }
                    
                    override fun onWatchAd() {
                        AppLog.put("用户选择观看广告")
                        // 加载并播放激励视频
                        loadAndShowRewardAd()
                    }
                }
            )
        } catch (e: Exception) {
            AppLog.put("显示阅读提醒对话框失败: ${e.message}", e)
            isShowingReminderDialog = false
        }
    }
    
    /**
     * 加载并显示插屏广告
     * 
     * 加载插屏广告，播放完成后重置阅读计时。
     */
    private fun loadAndShowRewardAd() {
        try {
            AdManager.showReminderAd(this, object : SimpleAdCallback() {
                override fun onAdLoaded() {
                    AppLog.put("插屏广告加载成功")
                }
                
                override fun onAdLoadFailed(errorCode: Int, errorMsg: String) {
                    AppLog.put("插屏广告加载失败: $errorMsg")
                    toastOnUi("广告加载失败: $errorMsg")
                    isShowingReminderDialog = false
                    // 通知对话框广告加载失败
                    val dialog = supportFragmentManager.findFragmentByTag(ReadingReminderDialog.TAG) as? ReadingReminderDialog
                    dialog?.onAdLoadFailed(errorMsg)
                }
                
                override fun onAdShow() {
                    AppLog.put("插屏广告展示成功")
                    // 插屏广告展示时即重置计时
                    ReadingTimer.extendReminderTime()
                }
                
                override fun onAdShowFailed(errorCode: Int, errorMsg: String) {
                    AppLog.put("插屏广告展示失败: $errorMsg")
                    toastOnUi("广告展示失败: $errorMsg")
                    isShowingReminderDialog = false
                }
                
                override fun onAdClosed() {
                    AppLog.put("插屏广告已关闭")
                    isShowingReminderDialog = false
                    // 通知对话框广告已完成
                    val dialog = supportFragmentManager.findFragmentByTag(ReadingReminderDialog.TAG) as? ReadingReminderDialog
                    dialog?.onAdCompleted()
                }
                
                override fun onAdClicked() {
                    AppLog.put("插屏广告被点击")
                }
            })
        } catch (e: Exception) {
            AppLog.put("加载插屏广告失败: ${e.message}", e)
            toastOnUi("广告加载失败")
            isShowingReminderDialog = false
        }
    }

    companion object {
        const val RESULT_DELETED = 100
        // 缓存已验证密码的书籍URL，避免日夜模式切换时重复验证
        private val verifiedPasswordBooks = mutableSetOf<String>()
    }

}
