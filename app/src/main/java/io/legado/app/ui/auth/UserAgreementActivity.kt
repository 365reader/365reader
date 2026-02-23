package io.legado.app.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import io.legado.app.R
import io.legado.app.BuildConfig
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityUserAgreementBinding
import io.legado.app.utils.viewbindingdelegate.viewBinding

/**
 * 用户协议和隐私政策展示界面
 */
class UserAgreementActivity : BaseActivity<ActivityUserAgreementBinding>() {

    override val binding by viewBinding(ActivityUserAgreementBinding::inflate)

    companion object {
        const val TYPE_USER_AGREEMENT = "user_agreement"
        const val TYPE_PRIVACY_POLICY = "privacy_policy"
        const val TYPE_OPENSOURCE = "opensource"
        private const val EXTRA_TYPE = "agreement_type"

        fun start(context: Context, type: String) {
            val intent = Intent(context, UserAgreementActivity::class.java)
            intent.putExtra(EXTRA_TYPE, type)
            context.startActivity(intent)
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        val agreementType = intent.getStringExtra(EXTRA_TYPE) ?: TYPE_USER_AGREEMENT
        setupToolbar(agreementType)
        setupWebView(agreementType)
    }

    private fun setupToolbar(type: String) {
        binding.titleBar.setNavigationOnClickListener {
            finish()
        }
        
        binding.titleBar.title = when (type) {
            TYPE_USER_AGREEMENT -> getString(R.string.user_agreement)
            TYPE_PRIVACY_POLICY -> getString(R.string.privacy_policy)
            TYPE_OPENSOURCE -> "开源协议"
            else -> getString(R.string.user_agreement)
        }
    }

    private fun setupWebView(type: String) {
        binding.webView.apply {
            // 设置WebViewClient，确保链接在WebView内部打开而不是跳转到外部浏览器
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    return false // 返回false表示在WebView内部加载
                }
            }
            
            settings.apply {
                javaScriptEnabled = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                domStorageEnabled = true
            }
            
            // 加载协议内容
            when (type) {
                TYPE_OPENSOURCE -> {
                    // 开源协议从本地assets加载markdown，使用JS库渲染
                    try {
                        val md = context.assets.open("opensource_notice.md")
                            .bufferedReader().use { it.readText() }
                        // 转义JS特殊字符
                        val escapedMd = md
                            .replace("\\", "\\\\")
                            .replace("`", "\\`")
                            .replace("$", "\\$")
                        val html = """
                            <!DOCTYPE html>
                            <html><head>
                            <meta name="viewport" content="width=device-width,initial-scale=1">
                            <script src="https://cdn.jsdelivr.net/npm/marked/marked.min.js"></script>
                            <style>
                            body{font-family:sans-serif;padding:16px;line-height:1.6;color:#333;word-wrap:break-word}
                            h1{font-size:20px;border-bottom:1px solid #eee;padding-bottom:8px}
                            h2{font-size:17px;border-bottom:1px solid #eee;padding-bottom:6px}
                            h3{font-size:15px}
                            code{background:#f5f5f5;padding:2px 6px;border-radius:3px;font-size:13px}
                            pre{background:#f5f5f5;padding:12px;overflow-x:auto;border-radius:4px}
                            pre code{padding:0;background:none}
                            a{color:#3467E9;text-decoration:none}
                            table{border-collapse:collapse;width:100%}
                            th,td{border:1px solid #ddd;padding:8px;text-align:left}
                            th{background:#f5f5f5}
                            blockquote{border-left:4px solid #ddd;margin:0;padding:0 16px;color:#666}
                            ul,ol{padding-left:24px}
                            hr{border:none;border-top:1px solid #eee}
                            </style>
                            </head><body>
                            <div id="content"></div>
                            <script>
                            var md = `$escapedMd`;
                            document.getElementById('content').innerHTML = marked.parse(md);
                            </script>
                            </body></html>
                        """.trimIndent()
                        loadDataWithBaseURL("https://localhost", html, "text/html", "UTF-8", null)
                    } catch (e: Exception) {
                        loadData("<h3>加载失败</h3>", "text/html", "UTF-8")
                    }
                }
                else -> {
                    val url = when (type) {
                        TYPE_USER_AGREEMENT -> "${BuildConfig.SERVER_DOMAIN}/service.html"
                        TYPE_PRIVACY_POLICY -> "${BuildConfig.SERVER_DOMAIN}/privacy.html"
                        else -> "${BuildConfig.SERVER_DOMAIN}/service.html"
                    }
                    loadUrl(url)
                }
            }
        }
    }
}
