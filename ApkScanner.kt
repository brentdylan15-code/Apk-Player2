package com.apkplayer.app

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.util.zip.ZipFile

data class ApkResult(
    val file: File,
    val label: String,
    val pkg: String?,
    val minSdk: Int,
    val playable: Boolean,
    val reason: String
)

object ApkScanner {

    fun scan(ctx: Context, treeUri: Uri): List<ApkResult> {
        val dir = File(ctx.cacheDir, "scan")
        dir.deleteRecursively()
        dir.mkdirs()

        val root = DocumentFile.fromTreeUri(ctx, treeUri) ?: return emptyList()
        val results = mutableListOf<ApkResult>()

        for (doc in root.listFiles()) {
            val name = doc.name ?: continue
            if (!doc.isFile || !name.endsWith(".apk", ignoreCase = true)) continue
            val out = File(dir, name)
            try {
                ctx.contentResolver.openInputStream(doc.uri)?.use { input ->
                    out.outputStream().use { input.copyTo(it) }
                } ?: continue
                results += check(ctx, out)
            } catch (e: Exception) {
                results += ApkResult(out, name, null, 0, false, "Read error: ${e.message}")
            }
        }
        return results.sortedByDescending { it.playable }
    }

    fun check(ctx: Context, apk: File): ApkResult {
        val pm = ctx.packageManager
        val info = pm.getPackageArchiveInfo(apk.absolutePath, 0)
        val ai = info?.applicationInfo
            ?: return ApkResult(apk, apk.name, null, 0, false, "Corrupt or not an APK")

        ai.sourceDir = apk.absolutePath
        ai.publicSourceDir = apk.absolutePath
        val label = try { ai.loadLabel(pm).toString() } catch (e: Exception) { apk.name }
        val minSdk = ai.minSdkVersion

        if (minSdk > Build.VERSION.SDK_INT) {
            return ApkResult(apk, label, info.packageName, minSdk, false,
                "Needs API $minSdk, device is API ${Build.VERSION.SDK_INT}")
        }

        val abis = try {
            ZipFile(apk).use { z ->
                z.entries().asSequence()
                    .map { it.name }
                    .filter { it.startsWith("lib/") && it.count { c -> c == '/' } >= 2 }
                    .map { it.split("/")[1] }
                    .toSet()
            }
        } catch (e: Exception) {
            return ApkResult(apk, label, info.packageName, minSdk, false, "Unreadable archive")
        }
        if (abis.isNotEmpty() && Build.SUPPORTED_ABIS.none { it in abis }) {
            return ApkResult(apk, label, info.packageName, minSdk, false,
                "No compatible CPU ABI. APK has $abis, device has ${Build.SUPPORTED_ABIS.toList()}")
        }

        return ApkResult(apk, label, info.packageName, minSdk, true, "Playable")
    }
}
