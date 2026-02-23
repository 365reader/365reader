package io.legado.app.ui.main

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.fragment.app.DialogFragment
import io.legado.app.R
import io.legado.app.databinding.DialogPrivacyPolicyBinding
import io.legado.app.ui.auth.UserAgreementActivity
import io.legado.app.ui.widget.dialog.TextDialog
import io.legado.app.utils.showDialogFragment

/**
 * 服务协议和隐私政策对话框
 */
class PrivacyPolicyDialogFragment : DialogFragment() {

    private var _binding: DialogPrivacyPolicyBinding? = null
    private val binding get() = _binding!!

    private var onAgreeListener: (() -> Unit)? = null
    private var onRefuseListener: (() -> Unit)? = null

    companion object {
        const val TAG = "PrivacyPolicyDialogFragment"

        fun newInstance(): PrivacyPolicyDialogFragment {
            return PrivacyPolicyDialogFragment()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_FRAME, android.R.style.Theme_Translucent_NoTitleBar)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogPrivacyPolicyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupContent()
        setupButtons()
    }

    override fun onStart() {
        super.onStart()
        dialog?.apply {
            setCancelable(false)
            setCanceledOnTouchOutside(false)
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setLayout(
                    (resources.displayMetrics.widthPixels * 0.88).toInt(),
                    (resources.displayMetrics.heightPixels * 0.80).toInt()
                )
                setGravity(android.view.Gravity.CENTER)
            }
        }
        isCancelable = false
    }

    private fun setupContent() {
        // 设置协议说明文本（带可点击链接）
        val agreementText = "本软件非常重视保护您的个人权益和隐私信息。在您使用本软件之前，请您务必认真阅读，并充分理解《隐私政策》和《服务协议》的全部条款。"
        val spannableAgreement = SpannableString(agreementText)
        
        // 隐私政策链接
        val privacyStart = agreementText.indexOf("《隐私政策》")
        val privacyEnd = privacyStart + "《隐私政策》".length
        spannableAgreement.setSpan(object : ClickableSpan() {
            override fun onClick(widget: View) {
                context?.let {
                    UserAgreementActivity.start(it, UserAgreementActivity.TYPE_PRIVACY_POLICY)
                }
            }
            override fun updateDrawState(ds: TextPaint) {
                ds.color = resources.getColor(R.color.primary, null)
                ds.isUnderlineText = false
            }
        }, privacyStart, privacyEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        // 服务协议链接
        val serviceStart = agreementText.indexOf("《服务协议》")
        val serviceEnd = serviceStart + "《服务协议》".length
        spannableAgreement.setSpan(object : ClickableSpan() {
            override fun onClick(widget: View) {
                context?.let {
                    UserAgreementActivity.start(it, UserAgreementActivity.TYPE_USER_AGREEMENT)
                }
            }
            override fun updateDrawState(ds: TextPaint) {
                ds.color = resources.getColor(R.color.primary, null)
                ds.isUnderlineText = false
            }
        }, serviceStart, serviceEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

        binding.tvAgreementIntro.text = spannableAgreement
        binding.tvAgreementIntro.movementMethod = LinkMovementMethod.getInstance()
        binding.tvAgreementIntro.highlightColor = Color.TRANSPARENT

        // 设置同意说明
        binding.tvConsentInfo.text = "我们将通过上述协议向您说明我们如何收集、使用和保护您的相关信息。未经您的允许，我们不会获取您的任何权限信息。若您点了\"同意\"按钮，则代表您已经同意上述协议的全部内容。"

        // 设置权限说明
        binding.tvPermissionNotice.text = "同时为了保证软件的使用体验，我们需要告知您在使用过程中需要获取的手机主要权限："

        // 设置第三方SDK信息收集说明
        binding.tvSdkInfo.text = "第三方SDK信息收集说明："
        binding.tvSdkDesc.text = "本应用集成了以下第三方SDK：\n\n" +
            "1. 穿山甲广告SDK（北京巨量引擎网络技术有限公司）\n" +
            "   · 使用目的：提供广告展示服务\n" +
            "   · 收集信息类型：设备标识符（OAID）、设备型号、操作系统版本、网络状态信息\n" +
            "   · 隐私政策：https://www.csjplatform.com/privacy\n\n" +
            "2. APP支付客户端SDK（支付宝(杭州)信息技术有限公司）\n" +
            "   · 使用目的：支付功能\n" +
            "   · 收集信息类型：设备标识信息、网络信息、设备型号\n" +
            "   · 隐私政策：https://opendocs.alipay.com/open/54/01g6qm\n\n" +
            "3. 微信OpenSDK Android（深圳市腾讯计算机系统有限公司）\n" +
            "   · 使用目的：登录、分享、支付\n" +
            "   · 收集信息类型：网络信息、存储的个人文件\n" +
            "   · 隐私政策：https://support.weixin.qq.com/cgi-bin/mmsupportacctnodeweb-bin/pages/RYiYJkLOrQwu0nb8\n\n" +
            "4. QQ互联sdk Android版本（深圳市腾讯计算机系统有限公司）\n" +
            "   · 使用目的：登录、分享\n" +
            "   · 收集信息类型：存储的个人文件、手机状态和身份、网络信息\n" +
            "   · 隐私政策：https://wiki.connect.qq.com/qq互联sdk隐私保护声明\n\n" +
            "5. 抖音SDK安卓版（北京微播视界科技有限公司）\n" +
            "   · 使用目的：分享、登录\n" +
            "   · 收集信息类型：设备标识信息（OAID、AndroidID）、设备型号、网络信息\n" +
            "   · 隐私政策：https://developer.open-douyin.com/docs/resource/zh-CN/dop/operation-standard/service-protocol/douyinsdk_pingtaiyinsizhengce\n\n" +
            "上述SDK仅在您同意本隐私政策后才会进行初始化和信息采集。\n" +
            "完整SDK列表请查看隐私政策全文。"

        // 设置开源声明
        binding.tvOpensourceDesc.text = "本应用基于开源项目 Legado（开源阅读）二次开发，原始项目由 gedoor 开发并以 GNU General Public License v3.0 (GPL-3.0) 协议发布。本应用同样遵循 GPL-3.0 协议。"

        binding.tvOpensourceDetail.setOnClickListener {
            val mdText = requireContext().assets.open("opensource_notice.md").bufferedReader().use { it.readText() }
            parentFragmentManager.let { fm ->
                TextDialog("开源声明", mdText, TextDialog.Mode.MD).show(fm, "opensourceNotice")
            }
        }
    }

    private fun setupButtons() {
        binding.btnAgree.setOnClickListener {
            onAgreeListener?.invoke()
            dismiss()
        }

        binding.btnRefuse.setOnClickListener {
            onRefuseListener?.invoke()
            dismiss()
        }
    }

    fun setOnAgreeListener(listener: () -> Unit): PrivacyPolicyDialogFragment {
        onAgreeListener = listener
        return this
    }

    fun setOnRefuseListener(listener: () -> Unit): PrivacyPolicyDialogFragment {
        onRefuseListener = listener
        return this
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
