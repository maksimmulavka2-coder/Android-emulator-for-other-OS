package com.homelvm

import android.app.Activity
import android.content.Intent
import android.database.Cursor
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private var selectedIso: Uri? = null
    private var isoInfo: TextView? = null
    private var memoryInfo: TextView? = null
    private var cpuInfo: TextView? = null
    private var cpuOutput: TextView? = null
    private var gpuOutput: TextView? = null
    private var nativeReady = false
    private var guestMemoryMb = 1024
    private var guestCores = 2

    private external fun nativeRunCpuTest(): String
    private external fun nativeGetVulkanInfo(): String

    private val bg = Color.rgb(10, 15, 26)
    private val panel = Color.rgb(20, 29, 44)
    private val accent = Color.rgb(92, 205, 174)
    private val muted = Color.rgb(160, 174, 194)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            System.loadLibrary("homelcpu")
            nativeReady = true
        } catch (_: Throwable) {
            nativeReady = false
        }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            addView(page)
        }

        page.addView(text("HOMELVM", 30f, Color.WHITE, true))
        page.addView(text("VIRTUAL COMPUTER LAB  •  0.2.1 GPU ALPHA", 12f, accent, true))
        page.addView(text("Your portable ARM64 virtual machine workspace.", 14f, muted))

        page.addView(section("01  •  INSTALLATION IMAGE"))
        val isoCard = card()
        isoInfo = text("No ISO image selected", 14f, muted)
        isoCard.addView(isoInfo)
        isoCard.addView(button("SELECT ISO FILE") { openIsoPicker() })
        page.addView(isoCard)

        page.addView(section("02  •  VIRTUAL MACHINE"))
        val config = card()
        config.addView(text("Guest architecture", 13f, muted))
        config.addView(text("ARM64 (aarch64)", 18f, Color.WHITE, true))
        config.addView(text("Guest memory", 13f, muted))
        memoryInfo = text("1024 MB", 17f, Color.WHITE, true)
        config.addView(memoryInfo)
        val memory = SeekBar(this).apply {
            max = 1280
            progress = 768
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    guestMemoryMb = 256 + (value / 128) * 128
                    memoryInfo?.text = "$guestMemoryMb MB"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        config.addView(memory)
        config.addView(text("Virtual CPU cores", 13f, muted))
        cpuInfo = text("2 cores", 17f, Color.WHITE, true)
        config.addView(cpuInfo)
        config.addView(button("CHANGE CPU COUNT") {
            guestCores = if (guestCores >= 4) 1 else guestCores + 1
            cpuInfo?.text = "$guestCores cores"
        })
        page.addView(config)


        page.addView(section("03  •  GPU & GRAPHICS BACKEND"))
        val gpu = card()
        gpu.addView(text("Android system GPU driver", 17f, Color.WHITE, true))
        gpu.addView(text(
            "HOMELVM uses the Vulkan driver supplied by Android. It does not replace or patch the phone's protected Mali kernel driver.",
            13f, muted
        ))
        gpuOutput = text("Vulkan capabilities have not been queried yet.", 13f, muted)
        gpu.addView(gpuOutput)
        gpu.addView(button("SCAN VULKAN DEVICE") { scanVulkan() })
        gpu.addView(text(
            "Planned guest acceleration: virtio-gpu + Venus (Vulkan), if host memory sharing and required extensions are supported. OpenGL ES and software rendering remain compatibility fallbacks.",
            12f, muted
        ))
        page.addView(gpu)

        page.addView(section("04  •  HOMECOREX11 DESKTOP"))
        val engine = card()
        engine.addView(text("HomeCoreX11 • Embedded X server", 17f, accent, true))
        engine.addView(text(
            "Standalone target: HomeCore starts a private ARM64 Linux userspace; HomeCoreX11 provides the X11 server and renders its desktop inside this app. Termux and the separate Termux:X11 app will not be required. The embedded X server and Linux runtime are not bundled in this build yet.",
            13f, muted
        ))
        engine.addView(text(
            "First target: a lightweight Linux desktop with touch, keyboard, scaling and clean start/stop. QEMU bootable ISO support is a separate later mode. Host Vulkan detection does not mean Linux desktop GPU acceleration is active.",
            12f, muted
        ))
        val start = button("START HOMECOREX11 — ENGINE IN DEVELOPMENT") {
            Toast.makeText(this, "HomeCoreX11 is being integrated; Linux desktop is not available in this build yet.", Toast.LENGTH_LONG).show()
        }
        start.isEnabled = false
        start.alpha = 0.55f
        engine.addView(start)
        page.addView(engine)

        page.addView(section("05  •  HOMELCPU DIAGNOSTICS"))
        val diagnostics = card()
        diagnostics.addView(text(
            if (nativeReady) "Native CPU library: LOADED" else "Native CPU library: UNAVAILABLE",
            14f, if (nativeReady) accent else Color.RED, true
        ))
        cpuOutput = text("Run the educational CPU self-test.", 13f, muted)
        diagnostics.addView(cpuOutput)
        diagnostics.addView(button("RUN CPU SELF-TEST") {
            if (!nativeReady) {
                cpuOutput?.text = "Native CPU library could not be loaded."
            } else {
                try {
                    cpuOutput?.text = nativeRunCpuTest()
                } catch (e: Throwable) {
                    cpuOutput?.text = "Test error: ${e.javaClass.simpleName}: ${e.message}"
                }
            }
        })
        page.addView(diagnostics)

        page.addView(text(
            "HOMELVM • HomeCoreX11 development build. The X11 engine and Linux userspace still need to be integrated and tested on-device.",
            11f, muted
        ))
        setContentView(scroll)
    }

    private fun scanVulkan() {
        if (!nativeReady) {
            gpuOutput?.text = "Native library unavailable; Vulkan scan cannot run."
            return
        }
        gpuOutput?.text = try {
            nativeGetVulkanInfo()
        } catch (e: Throwable) {
            "Vulkan scan failed: ${e.javaClass.simpleName}: ${e.message}"
        }
    }

    private fun openIsoPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_TITLE, "Choose a boot image")
        }
        startActivityForResult(intent, REQUEST_ISO)
    }

    @Deprecated("Uses the platform document picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_ISO || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            contentResolver.takePersistableUriPermission(uri, flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Some document providers grant a temporary read permission only.
        }
        selectedIso = uri
        isoInfo?.text = describeDocument(uri)
        isoInfo?.setTextColor(accent)
    }

    private fun describeDocument(uri: Uri): String {
        var name = uri.lastPathSegment ?: "Selected image"
        var size: Long? = null
        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        } catch (_: Exception) {
        } finally {
            cursor?.close()
        }
        val sizeText = size?.let { String.format("%.1f MB", it / 1048576.0) } ?: "size unavailable"
        return "Selected image:\n$name\n$sizeText\n\nThe file permission is saved when supported."
    }

    private fun section(value: String): TextView =
        text(value, 12f, accent, true).apply { setPadding(0, dp(24), 0, dp(10)) }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        setBackgroundColor(panel)
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(0, dp(5), 0, dp(7))
        }

    private fun button(value: String, action: () -> Unit): Button =
        Button(this).apply {
            text = value
            isAllCaps = false
            setTextColor(Color.WHITE)
            setOnClickListener { action() }
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQUEST_ISO = 4201
    }
}
