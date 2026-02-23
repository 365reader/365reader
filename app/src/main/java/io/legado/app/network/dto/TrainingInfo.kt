package io.legado.app.network.dto

import com.google.gson.annotations.SerializedName

/**
 * 培训信息数据类
 * 对应后端 AppTrainingVO
 */
data class TrainingInfo(
    @SerializedName("id")
    val id: Long? = null,
    
    @SerializedName("title")
    val title: String? = null,
    
    @SerializedName("content")
    val content: String? = null,
    
    @SerializedName("videoUrl")
    val videoUrl: String? = null,
    
    @SerializedName("description")
    val description: String? = null,
    
    @SerializedName("type")
    val type: Int? = null,  // 1常见疑问 2视频教程
    
    @SerializedName("sortOrder")
    val sortOrder: Int? = null,
    
    @SerializedName("status")
    val status: Int? = null,  // 1启用 0禁用
    
    @SerializedName("createTime")
    val createTime: String? = null,
    
    @SerializedName("updateTime")
    val updateTime: String? = null
) {
    companion object {
        const val TYPE_FAQ = 1       // 常见疑问
        const val TYPE_VIDEO = 2     // 视频教程
        const val TYPE_BOOK_GUIDE = 3 // 书籍添加说明
    }
    
    fun isFaq(): Boolean = type == TYPE_FAQ
    fun isVideo(): Boolean = type == TYPE_VIDEO
    fun isBookGuide(): Boolean = type == TYPE_BOOK_GUIDE
}
