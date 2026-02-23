package io.legado.app.ui.book.manage

import android.app.Application
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.data.entities.Book
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.book.getLocalUri
import io.legado.app.help.book.isLocal
import io.legado.app.utils.GSON
import io.legado.app.utils.inputStream
import io.legado.app.utils.toastOnUi
import splitties.init.appCtx
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExportBooklistViewModel(application: Application) : BaseViewModel(application) {

    /**
     * 导出书单到指定文件夹
     * 将本地书籍文件和书籍信息JSON打包成ZIP文件
     */
    fun exportBooklistToFolder(books: List<Book>, folderUri: Uri, fileName: String, success: () -> Unit) {
        execute {
            if (books.isEmpty()) {
                throw NoStackTraceException("请选择要导出的书籍")
            }
            
            // 筛选本地书籍
            val localBooks = books.filter { it.isLocal }
            if (localBooks.isEmpty()) {
                throw NoStackTraceException("没有可导出的本地书籍")
            }
            
            // 在选中的文件夹中创建ZIP文件
            val documentFile = DocumentFile.fromTreeUri(context, folderUri)
            val zipFile = documentFile?.createFile("application/zip", fileName)
                ?: throw NoStackTraceException("创建文件失败")
            
            // 创建ZIP输出流
            context.contentResolver.openOutputStream(zipFile.uri)?.use { outputStream ->
                ZipOutputStream(BufferedOutputStream(outputStream)).use { zipOut ->
                    // 1. 添加书籍信息JSON文件
                    val bookInfoList = localBooks.map { book ->
                        mapOf(
                            "name" to book.name,
                            "author" to book.author,
                            "originName" to book.originName,  // 原始文件名
                            "intro" to book.getDisplayIntro(),
                            "coverUrl" to book.getDisplayCover(),
                            "kind" to book.kind,
                            "wordCount" to book.wordCount,
                            "latestChapterTitle" to book.latestChapterTitle
                        )
                    }
                    val jsonContent = GSON.toJson(bookInfoList)
                    zipOut.putNextEntry(ZipEntry("booklist.json"))
                    zipOut.write(jsonContent.toByteArray(Charsets.UTF_8))
                    zipOut.closeEntry()
                    
                    // 2. 添加每本书的文件
                    localBooks.forEach { book ->
                        try {
                            val bookUri = book.getLocalUri()
                            bookUri.inputStream(appCtx).getOrNull()?.use { inputStream ->
                                // 使用原始文件名作为ZIP内的文件名
                                zipOut.putNextEntry(ZipEntry("books/${book.originName}"))
                                inputStream.copyTo(zipOut)
                                zipOut.closeEntry()
                            }
                        } catch (e: Exception) {
                            AppLog.put("导出书籍文件失败: ${book.name} - ${e.localizedMessage}", e)
                        }
                    }
                }
            } ?: throw NoStackTraceException("无法写入文件")
        }.onSuccess {
            success()
        }.onError {
            context.toastOnUi("导出书单出错\n${it.localizedMessage}")
        }
    }
}
