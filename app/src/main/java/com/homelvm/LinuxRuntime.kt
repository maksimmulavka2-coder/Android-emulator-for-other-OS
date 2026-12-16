package com.homelvm

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.Paths
import java.util.concurrent.Executors
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream

/**
 * Rootless Debian ARM64 runtime. PRoot runs Linux userspace on Android's
 * existing kernel; it is not a virtual machine and does not boot an ISO.
 */
object LinuxRuntime {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    private fun linuxDir(context: Context) = File(context.filesDir, "linux")
    private fun root(context: Context) = File(linuxDir(context), "debian")
    private fun packageDir(context: Context) = File(linuxDir(context), "proot")
    private fun proot(context: Context) = File(packageDir(context), "proot")

    private fun copyAssetTree(context: Context, assetPath: String, target: File) {
        val children = context.assets.list(assetPath) ?: emptyArray()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
            target.setExecutable(target.name == "proot" || target.name.startsWith("loader"), true)
            return
        }
        if (!target.exists()) target.mkdirs()
        for (child in children) copyAssetTree(context, "$assetPath/$child", File(target, child))
    }

    private fun ensureProot(context: Context): File {
        val binary = proot(context)
        if (!binary.isFile || binary.length() == 0L) {
            val bundled = context.assets.list("proot") ?: emptyArray()
            require(bundled.isNotEmpty()) {
                "This APK has no bundled PRoot. Rebuild from the latest GitHub Actions workflow."
            }
            packageDir(context).deleteRecursively()
            copyAssetTree(context, "proot", packageDir(context))
        }
        check(binary.isFile && binary.length() > 0L) { "Bundled PRoot executable is missing" }
        check(binary.setExecutable(true, true) || binary.canExecute()) { "Cannot make PRoot executable" }
        return binary
    }

    fun status(context: Context): String {
        val binaryReady = runCatching { ensureProot(context).canExecute() }.getOrDefault(false)
        val installed = File(root(context), "etc/os-release").isFile
        return buildString {
            append("PRoot engine: ")
            append(if (binaryReady) "BUNDLED / READY" else "MISSING")
            append("\nDebian ARM64 rootfs: ")
            append(if (installed) "INSTALLED" else "NOT INSTALLED")
            append("\nExecution: ARM64 userspace on Android kernel")
            if (!installed) append("\nNext: import a Debian ARM64 rootfs .tar.xz archive")
        }
    }

    fun installProot(context: Context, uri: Uri, callback: (String) -> Unit) {
        worker.execute {
            try {
                val target = proot(context)
                target.parentFile?.mkdirs()
                context.contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Cannot open selected PRoot file" }
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                }
                check(target.setExecutable(true, true) || target.canExecute()) {
                    "Could not mark PRoot executable"
                }
                main.post { callback("PRoot binary imported.\n" + status(context)) }
            } catch (t: Throwable) {
                main.post { callback("PRoot import failed: ${t.message}") }
            }
        }
    }

    fun installRootfs(context: Context, uri: Uri, callback: (String) -> Unit) {
        worker.execute {
            val staging = File(linuxDir(context), "debian-staging")
            try {
                staging.deleteRecursively()
                check(staging.mkdirs()) { "Cannot create staging directory" }
                context.contentResolver.openInputStream(uri).use { raw ->
                    requireNotNull(raw) { "Cannot open selected rootfs archive" }
                    TarArchiveInputStream(XZCompressorInputStream(BufferedInputStream(raw))).use { tar ->
                        while (true) {
                            val entry = tar.nextTarEntry ?: break
                            val destination = File(staging, entry.name).canonicalFile
                            require(destination.toPath().startsWith(staging.canonicalFile.toPath())) {
                                "Archive contains an unsafe path"
                            }
                            when {
                                entry.isDirectory -> destination.mkdirs()
                                entry.isSymbolicLink -> {
                                    destination.parentFile?.mkdirs()
                                    Files.createSymbolicLink(destination.toPath(), Paths.get(entry.linkName))
                                }
                                entry.isLink -> {
                                    val linked = File(staging, entry.linkName).canonicalFile
                                    require(linked.toPath().startsWith(staging.canonicalFile.toPath())) {
                                        "Archive contains an unsafe hard link"
                                    }
                                    destination.parentFile?.mkdirs()
                                    Files.createLink(destination.toPath(), linked.toPath())
                                }
                                entry.isFile -> {
                                    destination.parentFile?.mkdirs()
                                    BufferedOutputStream(FileOutputStream(destination)).use { out ->
                                        val buffer = ByteArray(64 * 1024)
                                        var remaining = entry.size
                                        while (remaining > 0) {
                                            val count = tar.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                                            check(count > 0) { "Unexpected end of rootfs archive" }
                                            out.write(buffer, 0, count)
                                            remaining -= count
                                        }
                                    }
                                    destination.setExecutable((entry.mode and 0b001001001) != 0, false)
                                    destination.setReadable((entry.mode and 0b100100100) != 0, false)
                                    destination.setWritable((entry.mode and 0b010010010) != 0, false)
                                }
                            }
                        }
                    }
                }
                check(File(staging, "etc/os-release").isFile) {
                    "Archive is not a Linux root filesystem (etc/os-release missing)"
                }
                val target = root(context)
                target.deleteRecursively()
                check(staging.renameTo(target)) { "Cannot finalize rootfs installation" }
                main.post { callback("Debian rootfs installed.\n" + status(context)) }
            } catch (t: Throwable) {
                staging.deleteRecursively()
                main.post { callback("Rootfs installation failed: ${t.message}") }
            }
        }
    }

    @Volatile private var currentDirectory = "/root"

    fun runCommand(context: Context, commandText: String, callback: (String) -> Unit) {
        worker.execute {
            try {
                val binary = ensureProot(context)
                val fs = root(context)
                require(File(fs, "etc/os-release").isFile) {
                    "Debian rootfs is not installed. Import a Debian ARM64 .tar.xz archive first."
                }
                val loaderDir = File(packageDir(context), "loader")
                val script = commandText + "\\n__hc_exit=\\$?; printf '\\n__HOMELVM_PWD__%s\\n' "\\$PWD; exit \\$__hc_exit"
                val builder = ProcessBuilder(
                    binary.absolutePath, "-0", "--link2symlink", "-r", fs.absolutePath,
                    "-b", "/dev", "-b", "/proc", "-b", "/sys",
                    "-w", currentDirectory, "/bin/sh", "-lc", script
                ).redirectErrorStream(true)
                builder.environment()["PROOT_LOADER"] = File(loaderDir, "loader").absolutePath
                val process = builder.start()
                val output = process.inputStream.bufferedReader().use { it.readText() }
                val exit = process.waitFor()
                val marker = "__HOMELVM_PWD__"
                val markerAt = output.lastIndexOf(marker)
                val clean = if (markerAt >= 0) output.substring(0, markerAt).trimEnd() else output.trimEnd()
                if (markerAt >= 0) {
                    val nextLine = output.substring(markerAt + marker.length).lineSequence().firstOrNull()?.trim()
                    if (!nextLine.isNullOrBlank() && nextLine.startsWith("/")) currentDirectory = nextLine
                }
                main.post {
                    callback(if (clean.isBlank()) "(no output, exit $exit)" else clean)
                }
            } catch (t: Throwable) {
                main.post { callback("Command failed: ${t.javaClass.simpleName}: ${t.message}") }
            }
        }
    }

    fun runSmokeTest(context: Context, callback: (String) -> Unit) {
        worker.execute {
            try {
                val binary = ensureProot(context)
                val fs = root(context)
                require(File(fs, "etc/os-release").isFile) {
                    "Debian rootfs is not installed. Import the Debian ARM64 .tar.xz archive first."
                }
                val loaderDir = File(packageDir(context), "loader")
                val command = mutableListOf(
                    binary.absolutePath, "-0", "--link2symlink", "-r", fs.absolutePath,
                    "-b", "/dev", "-b", "/proc", "-b", "/sys",
                    "-w", "/root", "/bin/sh", "-lc",
                    "cat /etc/os-release; echo; uname -m; echo 'HOMELVM_PROOT_OK'"
                )
                val builder = ProcessBuilder(command).redirectErrorStream(true)
                builder.environment()["PROOT_LOADER"] = File(loaderDir, "loader").absolutePath
                val process = builder.start()
                val output = process.inputStream.bufferedReader().use { it.readText() }
                val exit = process.waitFor()
                main.post {
                    callback(if (exit == 0) "PRoot test: SUCCESS\n$output"
                    else "PRoot exited with code $exit\n$output")
                }
            } catch (t: Throwable) {
                main.post { callback("Linux runtime failed: ${t.javaClass.simpleName}: ${t.message}") }
            }
        }
    }
}
