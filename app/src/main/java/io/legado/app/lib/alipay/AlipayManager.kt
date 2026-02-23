package io.legado.app.lib.alipay

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import io.legado.app.utils.LogUtils

/**
 * 支付宝支付管理器
 * 单例模式，管理支付宝支付相关功能
 */
class AlipayManager private constructor(private val activity: Activity) {
    
    companion object {
        private const val TAG = "AlipayManager"
        private const val ALIPAY_PACKAGE_NAME = "com.eg.android.AlipayGphone"
        
        @Volatile
        private var instance: AlipayManager? = null
        
        /**
         * 获取AlipayManager实例
         */
        fun getInstance(activity: Activity): AlipayManager {
            return instance ?: synchronized(this) {
                instance ?: AlipayManager(activity).also { instance = it }
            }
        }
    }
    
    /**
     * 检查支付宝是否可用
     * 注意：支付宝SDK支持网页支付，即使未安装支付宝App也可以使用
     */
    fun isAlipayAvailable(): AlipayAvailability {
        return try {
            val packageManager = activity.packageManager
            val packageInfo = packageManager.getPackageInfo(ALIPAY_PACKAGE_NAME, 0)
            
            // 支付宝已安装
            LogUtils.d(TAG, "支付宝已安装，版本: ${packageInfo.versionName}")
            AlipayAvailability.AVAILABLE
        } catch (e: PackageManager.NameNotFoundException) {
            // 支付宝未安装，但仍可使用网页支付
            LogUtils.d(TAG, "支付宝未安装，将使用网页支付")
            AlipayAvailability.NOT_INSTALLED
        } catch (e: Exception) {
            LogUtils.e(TAG, "检查支付宝可用性失败: ${e.message}")
            AlipayAvailability.NOT_INSTALLED
        }
    }
    
    /**
     * 发起支付宝支付
     * @param orderInfo 支付宝订单信息字符串（从服务器获取）
     * @return AlipayResult 支付结果
     */
    suspend fun pay(orderInfo: String): AlipayResult {
        val helper = AlipayHelper(activity)
        return helper.pay(orderInfo)
    }
}
