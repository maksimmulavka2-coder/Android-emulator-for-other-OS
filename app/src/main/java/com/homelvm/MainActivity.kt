package com.homelvm

import android.app.Activity
import android.app.ActivityManager\nimport android.app.AlertDialog
import android.content.Intent
import android.database.Cursor
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.Button\nimport android.widget.EditText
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
    private var guestMemoryMb = 768
    private var deviceProfileInfo: TextView? = null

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
        page.addView(text("VIRTUAL COMPUTER LAB  •  VIVO ARM64 PROFILE", 12f, accent, true))
        page.addView(section("DEVICE PROFILE"))
        val deviceCard = card()
        deviceProfileInfo = text(readDeviceProfile(), 13f, muted)
        deviceCard.addView(deviceProfileInfo)
        page.addView(deviceCard)
        page.addView(text("Your portable ARM64 Linux workspace.", 14f, muted))

        page.addView(section("01  •  INSTALLATION IMAGE"))
        val isoCard = card()
        isoInfo = text("No ISO image selected", 14f, muted)
        isoCard.addView(isoInfo)
        isoCard.addView(button("SELECT ISO FILE") { openIsoPicker() })
        page.addView(isoCard)

        page.addView(section("02  •  VIRTUAL MACHINE"))
        val config = card()
        config.addView(text("QEMU engine", 17f, Color.WHITE, true))
        config.addView(text(
            "QEMU system emulation is a separate mode for bootable guest images. The current bridge opens QubeVM when it is installed; HOMELVM does not yet embed or launch QEMU itself.",
            13f, muted
        ))
        config.addView(button("OPEN QEMU ENGINE") { openQubeVmEngine() })
        config.addView(text("Guest architecture", 13f, muted))
        config.addView(text("ARM64 (aarch64)", 18f, Color.WHITE, true))
        config.addView(text("Guest memory (profile only)", 13f, muted))
        memoryInfo = text(initialLinuxMemoryMb().toString() + " MB", 17f, Color.WHITE, true)
        config.addView(memoryInfo)
        val memory = SeekBar(this).apply {
            max = 1280
            progress = if (initialLinuxMemoryMb() <= 768) 512 else 768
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
        config.addView(text("CPU execution", 13f, muted))
        cpuInfo = text("Native ARM64 • host scheduler", 15f, Color.WHITE, true)
        config.addView(cpuInfo)
        config.addView(text("Linux userspace shares the phone CPU directly. PRoot mode does not create fake virtual cores.", 12f, muted))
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
            "Vulkan host detection is diagnostic only; it does not mean Linux desktop or guest 3D acceleration is active. OpenGL ES and software rendering remain compatibility paths.",
            12f, muted
        ))
        page.addView(gpu)

        page.addView(section("04  •  DEBIAN ARM64 RUNTIME"))
        val linux = card()
        linux.addView(text("PRoot userspace • Debian ARM64", 17f, Color.WHITE, true))
        linux.addView(text("Import a Debian ARM64 rootfs archive (.tar.xz) and an Android ARM64 PRoot executable. This runs Linux userspace on the Android kernel; it does not boot an ISO or install a separate Linux kernel.", 13f, muted))
        val linuxStatus = text(LinuxRuntime.status(this), 12f, muted)
        linux.addView(linuxStatus)
        linux.addView(button("IMPORT DEBIAN ARM64 ROOTFS (.TAR.XZ)") {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/x-xz"
            }
            startActivityForResult(pick, REQUEST_ROOTFS)
        })
        linux.addView(button("IMPORT ANDROID ARM64 PROOT BINARY") {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            startActivityForResult(pick, REQUEST_PROOT)
        })
        linux.addView(button("CHECK PRoot RUNTIME") {
            linuxStatus.text = LinuxRuntime.status(this)
        })
        linux.addView(button("OPEN DEBIAN TERMINAL") { openLinuxTerminal() })\n        linux.addView(button("RUN LINUX SMOKE TEST") {
            LinuxRuntime.runSmokeTest(this) { output ->
                runOnUiThread { linuxStatus.text = output }
            }
        })
        page.addView(linux)

        page.addView(section("05  •  HOMECOREX11 DESKTOP"))
        val engine = card()
        engine.addView(text("HomeCoreX11 • Embedded X server", 17f, accent, true))
        engine.addView(text(
            "Target: Vivo Y03-class ARM64 hardware with MediaTek Helio G85 and Mali-G52 MC2. HomeCore will manage the private Linux userspace; HomeCoreX11 will host the X11 display and input bridge inside this app. The X server and host adapter are not bundled in this build yet.",
            13f, muted
        ))
        engine.addView(text(
            "Initial profile: lightweight X11 terminal and window manager, conservative memory use, and 2D rendering first. Mali acceleration will be tested separately after the display path works.",
            12f, muted
        ))
        val start = button("HOMECOREX11 — NOT READY YET") {
            Toast.makeText(this, "HomeCoreX11 is not installed in this build yet.", Toast.LENGTH_LONG).show()
        }
        start.isEnabled = false
        start.alpha = 0.55f
        engine.addView(start)
        page.addView(engine)

        page.addView(section("06  •  HOMELCPU DIAGNOSTICS"))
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
            "HOMELVM • HomeCoreX11 integration is in progress. Linux userspace and X11 must pass device tests before desktop launch is enabled.",
            11f, muted
        ))
        setContentView(scroll)
    }

    private fun openLinuxTerminal() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
        }
        val output = TextView(this).apply {
            text = "HOMELVM PRoot terminal\\nType Linux commands below.\\n"
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val scroll = ScrollView(this).apply {
            addView(output)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(260)
            )
            setBackgroundColor(Color.rgb(8, 12, 20))
        }
        panel.addView(scroll)
        val input = EditText(this).apply {
            hint = "e.g. apt update"
            singleLine = true
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
        }
        val run = button("RUN COMMAND") {
            val command = input.text.toString().trim()
            if (command.isNotEmpty()) {
                input.setText("")
                output.append("\\n$ $command\\n")
                LinuxRuntime.runCommand(this, command) { result ->
                    output.append(result + "\\n")
                    scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                }
            }
        }
        panel.addView(input)
        panel.addView(run)
        val dialog = AlertDialog.Builder(this)
            .setTitle("Debian ARM64 • PRoot")
            .setView(panel)
            .setNegativeButton("CLOSE", null)
            .create()
        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        LinuxRuntime.runCommand(this, "printf 'Debian shell ready\\n'; id; pwd") { result ->
            output.append(result + "\\n")
        }
    }

    private fun initialLinuxMemoryMb(): Int {
        val info = ActivityManager.MemoryInfo()
        (getSystemService(ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
        return if (info.totalMem <= 4831838208L) 768 else 1024
    }

    private fun readDeviceProfile(): String {
        val memory = ActivityManager.MemoryInfo()
        (getSystemService(ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(memory)
        val totalGb = memory.totalMem / 1073741824.0
        val model = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        val hardware = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        val cores = Runtime.getRuntime().availableProcessors()
        val recommended = if (totalGb <= 4.5) "768 MB" else "1024 MB"
        return """Device: $model
SoC: $hardware
Architecture: $abi
CPU threads visible to Android: $cores
Installed RAM: %.1f GB
Recommended Linux memory: $recommended
Target graphics: Mali-G52-class / Android system driver""".format(totalGb)
    }

    private fun openQubeVmEngine() {
        val packageName = "com.qubevm.main"
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            try {
                startActivity(launch)
                Toast.makeText(this, "QubeVM opened. Select your ISO inside its VM manager.", Toast.LENGTH_LONG).show()
            } catch (t: Throwable) {
                Toast.makeText(this, "Cannot open QubeVM: ${t.message}", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "QubeVM is not installed yet. Opening its official releases page.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/rhn-1k/QubeVM/releases")))
        }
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
        if (requestCode == REQUEST_PROOT && resultCode == RESULT_OK) {
            val prootUri = data?.data ?: return
            LinuxRuntime.installProot(this, prootUri) { message ->
                runOnUiThread { Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
            }
            return
        }
        if (requestCode == REQUEST_ROOTFS && resultCode == RESULT_OK) {
            val rootfsUri = data?.data ?: return
            Toast.makeText(this, "Importing Debian rootfs…", Toast.LENGTH_LONG).show()
            LinuxRuntime.installRootfs(this, rootfsUri) { message ->
                runOnUiThread { Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
            }
            return
        }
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
        return """Selected image:
$name
$sizeText

The file permission is saved when supported."""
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
        private const val REQUEST_ROOTFS = 4202
        private const val REQUEST_PROOT = 4203
    }
}
