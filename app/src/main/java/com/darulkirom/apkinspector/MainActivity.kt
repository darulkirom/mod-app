package com.darulkirom.apkinspector

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var chooseButton: Button
    private lateinit var statusText: TextView
    private lateinit var resultText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }

        val title = TextView(this).apply {
            text = getString(R.string.app_name)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            gravity = Gravity.CENTER_VERTICAL
        }
        content.addView(title, matchWidth())

        chooseButton = Button(this).apply {
            text = "Pilih file APK"
            setOnClickListener { openApkPicker() }
        }
        content.addView(
            chooseButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        )

        statusText = TextView(this).apply {
            text = "Pilih APK untuk melihat informasinya."
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        }
        content.addView(
            statusText,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        )

        resultText = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextIsSelectable(true)
        }
        val scrollView = ScrollView(this).apply {
            addView(resultText)
        }
        content.addView(
            scrollView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(16) }
        )

        setContentView(content)
    }

    private fun openApkPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/vnd.android.package-archive"
        }
        startActivityForResult(intent, REQUEST_OPEN_APK)
    }

    @Deprecated("Uses the platform document picker without an AndroidX dependency.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_OPEN_APK || resultCode != RESULT_OK) return

        val uri = data?.data
        if (uri == null) {
            statusText.text = "Tidak bisa membaca file yang dipilih."
            return
        }

        chooseButton.isEnabled = false
        statusText.text = "Memeriksa APK..."
        resultText.text = ""

        worker.execute {
            var temporaryApk: File? = null
            try {
                val apkFile = File.createTempFile("apk-inspector-", ".apk", cacheDir)
                temporaryApk = apkFile
                val input = contentResolver.openInputStream(uri)
                    ?: throw IllegalArgumentException("File tidak dapat dibuka.")
                input.use { source ->
                    apkFile.outputStream().use { destination ->
                        source.copyTo(destination)
                    }
                }

                val report = inspectApk(apkFile)
                mainHandler.post {
                    statusText.text = "Pemeriksaan selesai."
                    resultText.text = report
                    chooseButton.isEnabled = true
                }
            } catch (error: Exception) {
                mainHandler.post {
                    statusText.text = "Gagal memeriksa APK."
                    resultText.text = error.message ?: error.javaClass.simpleName
                    chooseButton.isEnabled = true
                }
            } finally {
                temporaryApk?.delete()
            }
        }
    }

    private fun inspectApk(apkFile: File): String {
        val signatureFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val flags = PackageManager.GET_PERMISSIONS or signatureFlag

        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
        } ?: throw IllegalArgumentException("File ini bukan APK yang dapat dibaca.")

        val appInfo = packageInfo.applicationInfo
            ?: throw IllegalArgumentException("Informasi aplikasi tidak tersedia.")
        appInfo.sourceDir = apkFile.absolutePath
        appInfo.publicSourceDir = apkFile.absolutePath

        val appName = packageManager.getApplicationLabel(appInfo).toString()
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
        val permissions = packageInfo.requestedPermissions.orEmpty().sorted()
        val fingerprints = certificateFingerprints(packageInfo)

        return buildString {
            appendLine("Nama aplikasi: $appName")
            appendLine("Package: ${packageInfo.packageName}")
            appendLine("Versi: ${packageInfo.versionName ?: "tidak tersedia"} ($versionCode)")
            appendLine()
            appendLine("Permission (${permissions.size}):")
            if (permissions.isEmpty()) {
                appendLine("Tidak ada permission yang diminta.")
            } else {
                permissions.forEach { appendLine("- $it") }
            }
            appendLine()
            appendLine("Sertifikat penandatangan:")
            if (fingerprints.isEmpty()) {
                appendLine("Tidak ditemukan.")
            } else {
                fingerprints.forEachIndexed { index, fingerprint ->
                    appendLine("Penandatangan ${index + 1} SHA-256:")
                    appendLine(fingerprint)
                }
            }
        }
    }

    private fun certificateFingerprints(packageInfo: PackageInfo): List<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.signingInfo?.apkContentsSigners?.toList().orEmpty()
        } else {
            @Suppress("DEPRECATION")
            packageInfo.signatures?.toList().orEmpty()
        }

        return signatures.map { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString(":") { byte -> "%02X".format(byte) }
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun matchWidth() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_OPEN_APK = 1001
    }
}
