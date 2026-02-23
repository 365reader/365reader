package io.legado.app.debug

import android.content.Context
import android.os.Environment
import io.legado.app.data.appDb
import io.legado.app.utils.LogUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * 数据库导出工具（仅用于调试）
 */
object DatabaseExporter {
    
    /**
     * 导出数据库到外部存储
     */
    fun exportDatabase(context: Context): String? {
        return try {
            // 关闭数据库连接
            appDb.close()
            
            // 获取数据库文件路径
            val dbFile = context.getDatabasePath("legado.db")
            
            // 创建导出目录
            val exportDir = File(context.getExternalFilesDir(null), "database_export")
            if (!exportDir.exists()) {
                exportDir.mkdirs()
            }
            
            // 导出文件路径
            val exportFile = File(exportDir, "legado_exported.db")
            
            // 复制数据库文件
            FileInputStream(dbFile).use { input ->
                FileOutputStream(exportFile).use { output ->
                    input.copyTo(output)
                }
            }
            
            val exportPath = exportFile.absolutePath
            LogUtils.d("DatabaseExporter", "数据库已导出到: $exportPath")
            exportPath
            
        } catch (e: Exception) {
            LogUtils.e("DatabaseExporter", "导出数据库失败: ${e.message}")
            null
        }
    }
    
    /**
     * 获取数据库信息
     */
    fun getDatabaseInfo(context: Context): String {
        val dbFile = context.getDatabasePath("legado.db")
        return """
            数据库路径: ${dbFile.absolutePath}
            文件大小: ${if (dbFile.exists()) "${dbFile.length()} bytes" else "文件不存在"}
            是否可读: ${dbFile.canRead()}
            最后修改: ${if (dbFile.exists()) java.util.Date(dbFile.lastModified()) else "N/A"}
        """.trimIndent()
    }
}