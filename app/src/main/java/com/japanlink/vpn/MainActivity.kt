package com.japanlink.vpn

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.graphics.Typeface
import com.wireguard.android.backend.Backend
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.android.config.Config
import java.io.ByteArrayInputStream

/** JapanLink 0.4.0. WireGuard tunnel activation is implemented through the official
 * embeddable WireGuard Android tunnel library. WARP remains an explicitly marked stub. */
class MainActivity : Activity() {
    private enum class Mode { WIREGUARD, WARP }
    private var selectedMode = Mode.WIREGUARD
    private var profileText: String? = null
    private lateinit var configStore: SecureConfigStore
    private lateinit var backend: GoBackend
    private lateinit var status: TextView
    private lateinit var profileLabel: TextView
    private lateinit var modeLabel: TextView
    private lateinit var connectButton: Button
    private var tunnelUp = false

    private val tunnel = object : Tunnel {
        override fun getName(): String = "JapanLink"
        override fun onStateChange(newState: Tunnel.State) {
            runOnUiThread {
                tunnelUp = newState == Tunnel.State.UP
                status.text = if (tunnelUp) "WireGuard 已连接（出口需实际验证）" else "尚未连接"
                connectButton.text = if (tunnelUp) "断开" else "连接"
            }
        }
    }

    private val orange = Color.rgb(198, 83, 10)
    private val ink = Color.rgb(35, 35, 35)
    private val muted = Color.rgb(115, 115, 115)
    private val cream = Color.rgb(247, 244, 239)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        backend = GoBackend(this)
        configStore = SecureConfigStore(this)
        profileText = configStore.load()
        window.statusBarColor = cream
        window.navigationBarColor = cream
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(24), dp(22), dp(18))
            setBackgroundColor(cream)
        }
        root.addView(text("◈  JapanLink", 26f, ink, true).apply { gravity = Gravity.CENTER }, matchWrap())
        root.addView(space(8))
        root.addView(text("安全连接 · 自选线路", 13f, muted, false).apply { gravity = Gravity.CENTER }, matchWrap())
        root.addView(space(20))
        root.addView(text("🇯🇵  日本线路", 20f, ink, true).apply { gravity = Gravity.CENTER }, matchWrap())
        root.addView(space(14))

        connectButton = Button(this).apply {
            text = "连接"
            textSize = 22f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(orange))
            setOnClickListener { toggleConnection() }
        }
        root.addView(connectButton, LinearLayout.LayoutParams(dp(154), dp(84)).apply { gravity = Gravity.CENTER })
        root.addView(space(12))
        status = text("尚未连接", 16f, muted, false).apply { gravity = Gravity.CENTER }
        root.addView(status, matchWrap())
        root.addView(space(18))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(Color.WHITE)
        }
        card.addView(text("选择连接方式", 16f, ink, true))
        card.addView(space(8))
        card.addView(Button(this).apply {
            text = "WireGuard · 导入配置"
            isAllCaps = false
            setOnClickListener { selectMode(Mode.WIREGUARD) }
        }, matchWrap())
        card.addView(Button(this).apply {
            text = "Cloudflare WARP · 尚未接入"
            isAllCaps = false
            setOnClickListener { selectMode(Mode.WARP) }
        }, matchWrap())
        modeLabel = text("当前模式：WireGuard", 13f, muted, false)
        card.addView(modeLabel)
        card.addView(space(10))
        card.addView(text("设备 ABI：${android.os.Build.SUPPORTED_ABIS.joinToString()}", 12f, muted, false))
        card.addView(text("公网 IP：连接后请通过可信 IP 查询服务验证", 13f, muted, false))
        card.addView(text("固定日本 IP：需要日本固定 IPv4 的 WireGuard 服务器", 13f, muted, false))
        root.addView(card, LinearLayout.LayoutParams(-1, -2))
        root.addView(space(14))

        profileLabel = text(if (profileText == null) "尚未导入配置文件" else "已载入本机加密保存的 WireGuard 配置", 13f, muted, false)
        root.addView(profileLabel, matchWrap())
        root.addView(Button(this).apply {
            text = "导入 WireGuard 配置（.conf）"
            isAllCaps = false
            setTextColor(orange)
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "text/*"
                }
                startActivityForResult(intent, 1001)
            }
        }, matchWrap())
        root.addView(Button(this).apply {
            text = "删除本机保存的配置"
            isAllCaps = false
            setOnClickListener {
                if (tunnelUp) Toast.makeText(this@MainActivity, "请先断开隧道。", Toast.LENGTH_SHORT).show()
                else {
                    configStore.clear(); profileText = null
                    profileLabel.text = "尚未导入配置文件"
                    Toast.makeText(this@MainActivity, "已删除本机配置。", Toast.LENGTH_SHORT).show()
                }
            }
        }, matchWrap())
        root.addView(space(8))
        root.addView(text("WARP 尚未实现。不要导入来源不明的免费节点；VPN 服务商可能看到你的流量元数据。", 12f, muted, false), matchWrap())
        setContentView(root)
    }

    private fun toggleConnection() {
        if (selectedMode == Mode.WARP) {
            Toast.makeText(this, "WARP 后端尚未接入；不会伪装成已连接。", Toast.LENGTH_LONG).show()
            return
        }
        if (tunnelUp) {
            Thread {
                try { backend.setState(tunnel, Tunnel.State.DOWN, null) }
                catch (e: Exception) { showError("断开失败：${e.message}") }
            }.start()
            return
        }
        val raw = profileText
        if (raw.isNullOrBlank()) {
            Toast.makeText(this, "请先导入你信任的 WireGuard 配置。", Toast.LENGTH_LONG).show()
            return
        }
        val consent = GoBackend.VpnService.prepare(this)
        if (consent != null) {
            startActivityForResult(consent, 2001)
        } else startWireGuard(raw)
    }

    private fun startWireGuard(raw: String) {
        status.text = "正在启动 WireGuard…"
        Thread {
            try {
                val config = Config.parse(ByteArrayInputStream(raw.toByteArray(Charsets.UTF_8)))
                backend.setState(tunnel, Tunnel.State.UP, config)
            } catch (e: Exception) {
                showError("连接失败：${e.message ?: e.javaClass.simpleName}")
            }
        }.start()
    }

    private fun showError(message: String) {
        runOnUiThread {
            status.text = "连接未建立"
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    private fun selectMode(mode: Mode) {
        if (tunnelUp && mode != selectedMode) {
            Toast.makeText(this, "请先断开当前隧道。", Toast.LENGTH_SHORT).show()
            return
        }
        selectedMode = mode
        modeLabel.text = if (mode == Mode.WIREGUARD) "当前模式：WireGuard" else "当前模式：Cloudflare WARP（未接入）"
        status.text = if (mode == Mode.WIREGUARD) "WireGuard 模式 · ${if (tunnelUp) "已连接" else "未连接"}" else "WARP 模式 · 尚未配置"
    }

    @Deprecated("Deprecated API retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 2001) {
            if (resultCode == Activity.RESULT_OK) profileText?.let { startWireGuard(it) }
            else Toast.makeText(this, "你取消了 VPN 权限授权。", Toast.LENGTH_SHORT).show()
            return
        }
        if (requestCode == 1001 && resultCode == Activity.RESULT_OK) {
            val uri: Uri = data?.data ?: return
            val content = try { contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } } catch (_: Exception) { null }
            val missing = validateWireGuardProfile(content)
            if (missing.isEmpty()) {
                try { configStore.save(content!!) } catch (e: Exception) { showError("加密保存失败：${e.message}"); return }
                profileText = content
                profileLabel.text = "已导入并加密保存 WireGuard 配置（Android Keystore）"
                Toast.makeText(this, "配置格式检查通过。请保护配置中的私钥。", Toast.LENGTH_LONG).show()
            } else {
                profileText = null
                configStore.clear()
                profileLabel.text = "配置不完整：${missing.joinToString(", ")}"
                Toast.makeText(this, "不是完整的标准 WireGuard 配置。", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun validateWireGuardProfile(content: String?): List<String> {
        if (content.isNullOrBlank()) return listOf("[Interface]", "PrivateKey", "Address", "[Peer]", "PublicKey", "Endpoint")
        val required = listOf("[Interface]", "PrivateKey", "Address", "[Peer]", "PublicKey", "Endpoint")
        return required.filter { token ->
            if (token.startsWith("[")) !content.contains(token, ignoreCase = true)
            else content.lineSequence().none { it.trim().startsWith("$token", ignoreCase = true) && it.contains("=") }
        }
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun space(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }
    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
