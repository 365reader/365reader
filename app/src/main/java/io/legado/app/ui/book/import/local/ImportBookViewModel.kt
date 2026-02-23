package io.legado.app.ui.book.import.local

import android.app.Application
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.constant.AppPattern.archiveFileRegex
import io.legado.app.constant.AppPattern.bookFileRegex
import io.legado.app.constant.PreferKey
import io.legado.app.model.localBook.LocalBook
import io.legado.app.utils.AlphanumComparator
import io.legado.app.utils.FileDoc
import io.legado.app.utils.delete
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.list
import io.legado.app.utils.mapParallel
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.withContext
import java.util.Collections

class ImportBookViewModel(application: Application) : BaseViewModel(application) {
    var rootDoc: FileDoc? = null
    val subDocs = arrayListOf<FileDoc>()
    var sort = context.getPrefInt(PreferKey.localBookImportSort)
    var dataCallback: DataCallback? = null
    var dataFlowStart: (() -> Unit)? = null
    var filterKey: String? = null
    val dataFlow = callbackFlow<List<ImportBook>> {

        val list = Collections.synchronizedList(ArrayList<ImportBook>())

        dataCallback = object : DataCallback {

            override fun setItems(fileDocs: List<FileDoc>) {
                list.clear()
                fileDocs.mapTo(list) {
                    ImportBook(it)
                }
                trySend(list)
            }

            override fun addItems(fileDocs: List<FileDoc>) {
                fileDocs.mapTo(list) {
                    ImportBook(it)
                }
                trySend(list)
            }

            override fun clear() {
                list.clear()
                trySend(emptyList())
            }

            override fun upAdapter() {
                trySend(list)
            }
        }

        withContext(Main) {
            dataFlowStart?.invoke()
        }

        awaitClose {
            dataCallback = null
        }

    }.map { docList ->
        val docList = docList.toList()
        val filterKey = filterKey
        val skipFilter = filterKey.isNullOrBlank()
        val comparator = when (sort) {
            2 -> compareBy<ImportBook>({ !it.isDir }, { -it.lastModified })
            1 -> compareBy({ !it.isDir }, { -it.size })
            else -> compareBy { !it.isDir }
        } then compareBy(AlphanumComparator) { it.name }
        docList.asSequence().filter {
            skipFilter || it.name.contains(filterKey)
        }.sortedWith(comparator).toList()
    }.flowOn(IO)

    fun addToBookshelf(bookList: HashSet<ImportBook>, finally: () -> Unit) {
        execute {
            val fileUris = bookList.map {
                it.file.uri
            }
            LocalBook.importFiles(fileUris)
        }.onError {
            context.toastOnUi("添加书架失败，请尝试重新选择文件夹")
            AppLog.put("添加书架失败\n${it.localizedMessage}", it)
        }.onSuccess {
            context.toastOnUi("添加书架成功")
        }.onFinally {
            finally.invoke()
        }
    }

    fun deleteDoc(bookList: HashSet<ImportBook>, finally: () -> Unit) {
        execute {
            bookList.forEach {
                it.file.delete()
            }
        }.onFinally {
            finally.invoke()
        }
    }

    fun loadDoc(fileDoc: FileDoc) {
        execute {
            val docList = fileDoc.list { item ->
                when {
                    item.name.startsWith(".") -> false
                    item.isDir -> true
                    else -> item.name.matches(bookFileRegex) || item.name.matches(archiveFileRegex)
                }
            }
            dataCallback?.setItems(docList!!)
        }.onError {
            context.toastOnUi("获取文件列表出错\n${it.localizedMessage}")
        }
    }

    suspend fun scanDoc(fileDoc: FileDoc) {
        dataCallback?.clear()
        val channel = Channel<FileDoc>(UNLIMITED)
        var n = 1
        channel.trySend(fileDoc)
        val list = arrayListOf<FileDoc>()
        channel.consumeAsFlow()
            .mapParallel(16) { fileDoc ->
                fileDoc.list()!!
            }.onEach { fileDocs ->
                n--
                list.clear()
                fileDocs.forEach {
                    if (it.isDir) {
                        n++
                        channel.trySend(it)
                    } else if (it.name.matches(bookFileRegex)
                        || it.name.matches(archiveFileRegex)
                    ) {
                        list.add(it)
                    }
                }
                dataCallback?.addItems(list)
            }.takeWhile {
                n > 0
            }.catch {
                context.toastOnUi("扫描文件夹出错\n${it.localizedMessage}")
            }.collect()
    }

    /**
     * 整机扫描 - 扫描设备上所有常见存储位置
     */
    suspend fun scanDevice() {
        dataCallback?.clear()
        val channel = Channel<FileDoc>(UNLIMITED)
        var n = 0
        
        // 获取所有常见存储路径
        val storagePaths = getDeviceStoragePaths()
        storagePaths.forEach { path ->
            val file = java.io.File(path)
            if (file.exists() && file.isDirectory && file.canRead()) {
                n++
                channel.trySend(FileDoc.fromFile(file))
            }
        }
        
        if (n == 0) {
            context.toastOnUi("没有找到可扫描的存储位置")
            return
        }
        
        val list = arrayListOf<FileDoc>()
        channel.consumeAsFlow()
            .mapParallel(16) { fileDoc ->
                try {
                    fileDoc.list() ?: emptyList()
                } catch (e: Exception) {
                    emptyList()
                }
            }.onEach { fileDocs ->
                n--
                list.clear()
                fileDocs.forEach {
                    // 跳过隐藏文件夹和系统文件夹
                    if (it.name.startsWith(".") || isSystemFolder(it.name)) {
                        return@forEach
                    }
                    if (it.isDir) {
                        n++
                        channel.trySend(it)
                    } else if (it.name.matches(bookFileRegex)
                        || it.name.matches(archiveFileRegex)
                    ) {
                        list.add(it)
                    }
                }
                dataCallback?.addItems(list)
            }.takeWhile {
                n > 0
            }.catch {
                // 忽略单个文件夹的错误，继续扫描
            }.collect()
    }

    /**
     * 获取设备存储路径
     */
    private fun getDeviceStoragePaths(): List<String> {
        val paths = mutableListOf<String>()
        
        // 内部存储
        android.os.Environment.getExternalStorageDirectory()?.let {
            paths.add(it.absolutePath)
        }
        
        // 常见的存储路径
        val commonPaths = listOf(
            "/storage/emulated/0",
            "/sdcard",
            "/storage/sdcard0",
            "/storage/sdcard1",
            "/mnt/sdcard",
            "/mnt/extSdCard"
        )
        
        commonPaths.forEach { path ->
            if (!paths.contains(path)) {
                val file = java.io.File(path)
                if (file.exists() && file.isDirectory && file.canRead()) {
                    paths.add(path)
                }
            }
        }
        
        // 尝试获取外置SD卡路径
        try {
            val externalDirs = context.getExternalFilesDirs(null)
            externalDirs.forEach { dir ->
                dir?.let {
                    // 获取根存储路径
                    var parent = it.parentFile
                    while (parent != null && parent.parentFile != null && parent.parentFile?.name != "storage") {
                        parent = parent.parentFile
                    }
                    parent?.let { root ->
                        if (!paths.contains(root.absolutePath)) {
                            paths.add(root.absolutePath)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // 忽略错误
        }
        
        return paths.distinct()
    }

    /**
     * 判断是否为系统文件夹（跳过这些文件夹以提高扫描速度）
     */
    private fun isSystemFolder(name: String): Boolean {
        val systemFolders = setOf(
            "Android", "LOST.DIR", "data", "obb",
            "cache", "temp", "tmp", ".thumbnails",
            "DCIM", "Pictures", "Movies", "Music",
            "Ringtones", "Alarms", "Notifications",
            "Podcasts", "system", "proc", "sys"
        )
        return systemFolders.contains(name)
    }

    fun updateCallBackFlow(filterKey: String?) {
        this.filterKey = filterKey
        dataCallback?.upAdapter()
    }

    interface DataCallback {

        fun setItems(fileDocs: List<FileDoc>)

        fun addItems(fileDocs: List<FileDoc>)

        fun clear()

        fun upAdapter()

    }

}