package io.legado.app.ui.book.manage

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.databinding.ActivityExportBooklistBinding
import io.legado.app.help.book.isLocal
import io.legado.app.lib.theme.primaryColor
import io.legado.app.ui.widget.SelectActionBar
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.setEdgeEffectColor
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 导出书单页面
 * 支持多选书籍导出到本地JSON文件
 */
class ExportBooklistActivity :
    VMBaseActivity<ActivityExportBooklistBinding, ExportBooklistViewModel>(),
    SelectActionBar.CallBack,
    ExportBooklistAdapter.CallBack {

    override val binding by viewBinding(ActivityExportBooklistBinding::inflate)
    override val viewModel by viewModels<ExportBooklistViewModel>()
    override val groupList: ArrayList<BookGroup> = arrayListOf()
    
    private val adapter by lazy { ExportBooklistAdapter(this, this) }
    
    /**
     * 直接使用系统文件夹选择器
     */
    private val selectExportFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            if (it.isContentScheme()) {
                val modeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                contentResolver.takePersistableUriPermission(it, modeFlags)
            }
            exportToFolder(it)
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initRecyclerView()
        initSelectActionBar()
        initGroupData()
        initBookData()
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.export_booklist, menu)
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_export -> exportSelectedBooks()
        }
        return super.onCompatOptionsItemSelected(item)
    }

    private fun initRecyclerView() {
        binding.recyclerView.setEdgeEffectColor(primaryColor)
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
    }

    private fun initSelectActionBar() {
        binding.selectActionBar.setMainActionText(R.string.export)
        binding.selectActionBar.setCallBack(this)
    }

    private fun initGroupData() {
        lifecycleScope.launch {
            appDb.bookGroupDao.flowAll().catch {
                AppLog.put("获取分组数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).conflate().collect {
                groupList.clear()
                groupList.addAll(it)
            }
        }
    }

    private fun initBookData() {
        lifecycleScope.launch {
            appDb.bookDao.flowAll().map { books ->
                // 只显示本地书籍
                books.filter { it.isLocal }
            }.catch {
                AppLog.put("获取书籍列表失败\n${it.localizedMessage}", it)
            }.flowOn(IO).conflate().collect { books ->
                adapter.setItems(books)
            }
        }
    }

    override fun selectAll(selectAll: Boolean) {
        adapter.selectAll(selectAll)
    }

    override fun revertSelection() {
        adapter.revertSelection()
    }

    override fun onClickSelectBarMainAction() {
        exportSelectedBooks()
    }

    override fun upSelectCount() {
        binding.selectActionBar.upCountView(adapter.selection.size, adapter.itemCount)
    }

    /**
     * 导出选中的书籍 - 直接打开系统文件夹选择器
     */
    private fun exportSelectedBooks() {
        val selectedBooks = adapter.selection
        if (selectedBooks.isEmpty()) {
            toastOnUi("请先选择要导出的书籍")
            return
        }
        // 直接启动系统文件夹选择器
        selectExportFolder.launch(null)
    }

    /**
     * 导出到选中的文件夹
     */
    private fun exportToFolder(folderUri: Uri) {
        val selectedBooks = adapter.selection
        if (selectedBooks.isEmpty()) {
            toastOnUi("请先选择要导出的书籍")
            return
        }
        
        // 生成带时间戳的文件名
        val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
        val timestamp = dateFormat.format(Date())
        val fileName = "booklist_$timestamp.zip"
        
        viewModel.exportBooklistToFolder(selectedBooks, folderUri, fileName) {
            toastOnUi(R.string.export_success)
            finish()
        }
    }
}
