package io.legado.app.ui.main.bookshelf

import android.app.Application
import androidx.lifecycle.MutableLiveData
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.config.AppConfig
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.model.localBook.LocalBook
import io.legado.app.model.webBook.WebBook
import io.legado.app.utils.GSON
import io.legado.app.utils.NetworkUtils
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

class BookshelfViewModel(application: Application) : BaseViewModel(application) {
    val addBookProgressLiveData = MutableLiveData(-1)
    var addBookJob: Coroutine<*>? = null

    fun addBookByUrl(bookUrls: String) {
        var successCount = 0
        addBookJob = execute {
            val hasBookUrlPattern: List<BookSourcePart> by lazy {
                appDb.bookSourceDao.hasBookUrlPattern
            }
            val urls = bookUrls.split("\n")
            for (url in urls) {
                val bookUrl = url.trim()
                if (bookUrl.isEmpty()) continue
                if (appDb.bookDao.getBook(bookUrl) != null) {
                    successCount++
                    continue
                }
                val baseUrl = NetworkUtils.getBaseUrl(bookUrl) ?: continue
                var source = appDb.bookSourceDao.getBookSourceAddBook(baseUrl)
                if (source == null) {
                    for (bookSource in hasBookUrlPattern) {
                        try {
                            val bs = bookSource.getBookSource()!!
                            if (bookUrl.matches(bs.bookUrlPattern!!.toRegex())) {
                                source = bs
                                break
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
                val bookSource = source ?: continue
                val book = Book(
                    bookUrl = bookUrl,
                    origin = bookSource.bookSourceUrl,
                    originName = bookSource.bookSourceName
                )
                kotlin.runCatching {
                    WebBook.getBookInfoAwait(bookSource, book)
                }.onSuccess {
                    val dbBook = appDb.bookDao.getBook(it.name, it.author)
                    if (dbBook != null) {
                        val toc = WebBook.getChapterListAwait(bookSource, it).getOrThrow()
                        dbBook.migrateTo(it, toc)
                        appDb.bookDao.insert(it)
                        appDb.bookChapterDao.insert(*toc.toTypedArray())
                    } else {
                        it.order = appDb.bookDao.minOrder - 1
                        it.save()
                    }
                    successCount++
                    addBookProgressLiveData.postValue(successCount)
                }
            }
        }.onSuccess {
            if (successCount > 0) {
                context.toastOnUi(R.string.success)
            } else {
                context.toastOnUi("添加网址失败")
            }
        }.onError {
            AppLog.put("添加网址出错\n${it.localizedMessage}", it, true)
        }.onFinally {
            addBookProgressLiveData.postValue(-1)
        }
    }

    /**
     * 从ZIP文件导入书单
     * ZIP文件包含书籍文件和booklist.json
     */
    fun importBooklistFromZip(inputStream: java.io.InputStream, groupId: Long) {
        execute {
            var successCount = 0
            var skipCount = 0
            
            // 创建临时目录
            val tempDir = File(context.cacheDir, "import_booklist_${System.currentTimeMillis()}")
            tempDir.mkdirs()
            
            try {
                // 解压ZIP文件
                ZipInputStream(inputStream).use { zipIn ->
                    var entry = zipIn.nextEntry
                    while (entry != null) {
                        val file = File(tempDir, entry.name)
                        if (entry.isDirectory) {
                            file.mkdirs()
                        } else {
                            file.parentFile?.mkdirs()
                            FileOutputStream(file).use { out ->
                                zipIn.copyTo(out)
                            }
                        }
                        zipIn.closeEntry()
                        entry = zipIn.nextEntry
                    }
                }
                
                // 读取booklist.json获取书籍信息
                val jsonFile = File(tempDir, "booklist.json")
                if (!jsonFile.exists()) {
                    throw NoStackTraceException("无效的书单文件，缺少booklist.json")
                }
                
                val bookInfoList = GSON.fromJsonArray<Map<String, String?>>(jsonFile.readText())
                    .getOrThrow()
                
                // 导入每本书
                val booksDir = File(tempDir, "books")
                bookInfoList.forEach { bookInfo ->
                    val originName = bookInfo["originName"] ?: return@forEach
                    val name = bookInfo["name"] ?: ""
                    val author = bookInfo["author"] ?: ""
                    
                    // 检查是否已存在
                    if (appDb.bookDao.has(name, author)) {
                        skipCount++
                        return@forEach
                    }
                    
                    // 查找对应的书籍文件
                    val bookFile = File(booksDir, originName)
                    if (!bookFile.exists()) {
                        AppLog.put("书籍文件不存在: $originName")
                        return@forEach
                    }
                    
                    try {
                        // 保存书籍文件并导入
                        val savedUri = LocalBook.saveBookFile(
                            bookFile.inputStream(),
                            originName
                        )
                        val book = LocalBook.importFile(savedUri)
                        
                        // 设置分组
                        if (groupId > 0) {
                            book.group = groupId
                            book.save()
                        }
                        
                        successCount++
                    } catch (e: Exception) {
                        AppLog.put("导入书籍失败: $name - ${e.localizedMessage}", e)
                    }
                }
                
                Pair(successCount, skipCount)
            } finally {
                // 清理临时目录
                tempDir.deleteRecursively()
            }
        }.onSuccess { (success, skip) ->
            val message = buildString {
                append("导入完成")
                if (success > 0) append("，成功 $success 本")
                if (skip > 0) append("，跳过 $skip 本(已存在)")
            }
            context.toastOnUi(message)
        }.onError {
            it.printOnDebug()
            context.toastOnUi("导入失败: ${it.localizedMessage}")
        }
    }

}
