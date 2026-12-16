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
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.Executors
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream

/**
 * App-private Debian ARM64 userspace manager.
 * PRoot is a userspace compatibility layer, not a hardware VM or ISO bootloader.
 */
object LinuxRuntime {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    private fun root(context: Context) = File(context.filesDir, "linux/debian")
    private fun proot(context: Context) = File(context.filesDir, "linux/bin/proot")

    private fun ensureBundledProot(context: Context): String? {
        val target = proot(context)
        if (target.isFile && target.canExecute()) return null
        return try {
            target.parentFile?.mkdirs()
            context.assets.open("proot").use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
            check(target.setExecutable(true, true) || target.canExecute()) { "Cannot mark bundled PRoot executable" }
            null
        } catch (t: Throwable) {
            "Bundled PRoot unavailable: ${t.message}"
        }
    }

    fun status(context: Context): String {
        val fs = root(context)
        val binary = proot(context)
        val bundleError = ensureBundledProot(context)
        return buildString {
            append("Debian rootfs: ")
            append(if (File(fs, "etc/os-release").isFile) "IMPORTED" else "NOT INSTALLED")
            append("\nPRoot executable: ")
            append(if (binary.isFile && binary.canExecute()) "READY" else "MISSING")
            append("\nExecution model: ARM64 userspace on Android kernel (no ISO boot)")
        }
    }

    fun installProot(context: Context, uri: Uri, callback: (String) -> Unit) {
        worker.execute {
            try {
                val dir = File(context.filesDir, "linux/bin")
                if (!dir.exists() && !dir.mkdirs()) error("Cannot create runtime directory")
                val target = proot(context)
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
            val staging = File(context.filesDir, "linux/debian-staging")
            try {
                if (staging.exists()) staging.deleteRecursively()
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
                                    val link = Paths.get(entry.linkName)
                                    Files.createSymbolicLink(destination.toPath(), link)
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
                    "Archive is not a Debian/Linux root filesystem (etc/os-release missing)"
                }
                val target = root(context)
                if (target.exists()) check(target.deleteRecursively()) { "Cannot replace old rootfs" }
                check(staging.renameTo(target)) { "Cannot finalize rootfs installation" }
                main.post { callback("Debian ARM64 rootfs imported successfully.\n" + status(context)) }
            } catch (t: Throwable) {
                staging.deleteRecursively()
                main.post { callback("Rootfs import failed: ${t.message}") }
            }
        }
    }

    fun runSmokeTest(context: Context, callback: (String) -> Unit) {
        worker.execute {
            try {
                val bundleError = ensureBundledProot(context)
                require(bundleError == null) { bundleError ?: "PRoot unavailable" }
                val binary = proot(context)
                val fs = root(context)
                require(binary.isFile && binary.canExecute()) { "PRoot binary is missing. Import an Android ARM64 PRoot executable first." }
                require(File(fs, "etc/os-release").isFile) { "Debian rootfs is missing. Import a Debian ARM64 .tar.xz archive first." }
                val command = listOf(
                    binary.absolutePath, "-0", "-r", fs.absolutePath,
                    "-b", "/dev", "-b", "/proc", "-b", "/sys",
                    "-w", "/root", "/bin/sh", "-lc",
                    "cat /etc/os-release; echo; uname -m; echo 'HOMELVM_PROOT_OK'"
                )
                val process = ProcessBuilder(command).redirectErrorStream(true).start()
                val output = process.inputStream.bufferedReader().use { it.readText() }
                val exit = process.waitFor()
                main.post {
                    callback(if (exit == 0) "Debian PRoot smoke test: SUCCESS\n$output"
                    else "Debian PRoot exited with code $exit\n$output")
                }
            } catch (t: Throwable) {
                main.post { callback("Debian runtime not started: ${t.message}") }
            }
        }
    }
}
