package io.legado.app.ui.about

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.databinding.DialogUpdateBinding
import io.legado.app.help.config.LocalConfig
import io.legado.app.help.update.AppUpdate
import io.legado.app.lib.theme.primaryColor
import io.legado.app.utils.setLayout
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.noties.markwon.Markwon
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.glide.GlideImagesPlugin

class UpdateDialog() : BaseDialogFragment(R.layout.dialog_update) {

    constructor(updateInfo: AppUpdate.UpdateInfo) : this() {
        arguments = Bundle().apply {
            putString("newVersion", updateInfo.tagName)
            putString("updateBody", updateInfo.updateLog)
            putString("url", updateInfo.downloadUrl)
            putString("name", updateInfo.fileName)
            putBoolean("forceUpdate", updateInfo.forceUpdate)
            putBoolean("enableBrowserDownload", updateInfo.enableBrowserDownload)
            putBoolean("enableMarketDownload", updateInfo.enableMarketDownload)
        }
    }

    val binding by viewBinding(DialogUpdateBinding::bind)

    private val isForceUpdate: Boolean
        get() = arguments?.getBoolean("forceUpdate", false) ?: false

    override fun onStart() {
        super.onStart()
        setLayout(0.85f, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        if (isForceUpdate) {
            isCancelable = false
            dialog?.setCanceledOnTouchOutside(false)
        }
    }

    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        // 设置头部背景色
        binding.llHeader.background.setTint(primaryColor)

        // 标题
        val title = if (isForceUpdate) {
            "发现新版本 ${arguments?.getString("newVersion")}"
        } else {
            "发现新版本 ${arguments?.getString("newVersion")}"
        }
        binding.tvTitle.text = title
        binding.tvSubtitle.text = if (isForceUpdate) "此版本为重要更新，必须更新" else "发现新版本，建议更新"

        // 更新日志
        val updateBody = arguments?.getString("updateBody")
        if (updateBody == null) {
            toastOnUi("没有数据")
            if (!isForceUpdate) dismiss()
            return
        }
        binding.textView.post {
            val formattedBody = updateBody.replace("\n", "  \n")
            Markwon.builder(requireContext())
                .usePlugin(GlideImagesPlugin.create(requireContext()))
                .usePlugin(HtmlPlugin.create())
                .usePlugin(TablePlugin.create(requireContext()))
                .build()
                .setMarkdown(binding.textView, formattedBody)
        }

        // 按钮配置
        val enableBrowser = arguments?.getBoolean("enableBrowserDownload", true) ?: true
        val enableMarket = arguments?.getBoolean("enableMarketDownload", false) ?: false

        // 暂不更新按钮
        if (isForceUpdate) {
            binding.btnCancel.visibility = View.GONE
        } else {
            binding.btnCancel.setOnClickListener {
                // 记录跳过的版本，自动检查时不再弹窗
                val newVersion = arguments?.getString("newVersion")
                if (newVersion != null) {
                    LocalConfig.skippedUpdateVersion = newVersion
                }
                dismiss()
            }
        }

        // 浏览器下载按钮
        if (enableBrowser) {
            binding.btnBrowser.visibility = View.VISIBLE
            binding.btnBrowser.setOnClickListener {
                val url = arguments?.getString("url")
                if (url != null) {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (e: Exception) {
                        toastOnUi("无法打开浏览器")
                    }
                }
            }
        }

        // 应用市场按钮
        if (enableMarket) {
            binding.btnMarket.visibility = View.VISIBLE
            binding.btnMarket.setOnClickListener {
                openAppMarket()
            }
        }

        // 两个按钮都显示时，显示间距
        if (enableBrowser && enableMarket) {
            binding.btnSpacer.visibility = View.VISIBLE
        }

        // 按钮颜色跟随主题
        binding.btnBrowser.background.setTint(primaryColor)
    }

    private fun openAppMarket() {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${requireContext().packageName}"))
            startActivity(intent)
        } catch (e: Exception) {
            toastOnUi("未找到应用市场")
        }
    }

}
