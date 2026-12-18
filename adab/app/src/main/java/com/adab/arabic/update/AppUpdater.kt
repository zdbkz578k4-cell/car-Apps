package com.adab.arabic.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.adab.arabic.data.CatalogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** التحديث الهوائي: يتحقق من وجود إصدار أحدث، وينزّله ويتأكد من سلامته قبل تثبيته. */
@Serializable
data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val notes: String = ""
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class Installing(val info: UpdateInfo) : UpdateState
    data class Failed(val info: UpdateInfo?, val message: String) : UpdateState
}

object AppUpdater {
    const val UPDATE_URL = "https://raw.githubusercontent.com/zdbkz578k4-cell/car-Apps/main/adab/update.json"

    private const val SIGNING_CERT_SHA256 = "7aeeb51a5dbe9cd680891c3d594f23aeb3f3abba5b8f18d77f45a8232b431e85"

    private const val PREFS = "adab_update"
    private const val ACTION_STATUS = "com.adab.arabic.UPDATE_STATUS"

    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state

    fun installedVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }

    /** يُستدعى من خيط خلفي. force=false يتجاهل الإصدار الذي اختار المستخدم «لاحقًا» له. */
    fun check(context: Context, force: Boolean = false) {
        if (_state.value is UpdateState.Downloading || _state.value is UpdateState.Installing) return
        val info = try { fetch() } catch (e: Exception) { if (force) _state.value = UpdateState.Failed(null, "تعذّر التحقق من التحديثات"); return }
        val skipped = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("skipped", 0)
        _state.value = when {
            info.versionCode <= installedVersionCode(context) -> UpdateState.Idle
            !force && info.versionCode == skipped -> UpdateState.Idle
            else -> UpdateState.Available(info)
        }
    }

    fun later(context: Context) {
        val s = _state.value
        val info = (s as? UpdateState.Available)?.info ?: (s as? UpdateState.Failed)?.info
        if (info != null) context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("skipped", info.versionCode).apply()
        _state.value = UpdateState.Idle
    }

    private fun fetch(): UpdateInfo {
        val conn = (URL(UPDATE_URL + "?t=" + System.currentTimeMillis() / 60_000).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000; readTimeout = 15_000; useCaches = false
            setRequestProperty("User-Agent", "Adab-Android")
        }
        try {
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            return json.decodeFromString(UpdateInfo.serializer(), conn.inputStream.bufferedReader().readText())
        } finally { conn.disconnect() }
    }

    /** يعيد true إذا كان يلزم إذن «تثبيت التطبيقات غير المعروفة» أولًا (فُتحت شاشة الإعداد). */
    fun needsInstallPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return true
        }
        return false
    }

    /** يُستدعى من خيط خلفي: تنزيل ثم تحقق ثم تثبيت. */
    suspend fun downloadAndInstall(context: Context, info: UpdateInfo) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { if (!it.name.startsWith("adab-${info.versionCode}")) it.delete() }
        val apk = File(dir, "adab-${info.versionCode}.apk")
        try {
            if (!apk.exists() || !sha256(apk).equals(info.sha256, true)) {
                apk.delete()
                _state.value = UpdateState.Downloading(info, 0f)
                CatalogRepository.downloadFileAtomically(info.apkUrl, apk, CatalogRepository.DownloadKind.APK) { dl, total ->
                    if (total > 0L) _state.value = UpdateState.Downloading(info, (dl.toFloat() / total).coerceIn(0f, 1f))
                }
            }
            if (!sha256(apk).equals(info.sha256, true)) { apk.delete(); fail(info, "الملف المنزَّل تالف، أعد المحاولة"); return }
            if (!signedByAdab(context, apk)) { apk.delete(); fail(info, "تعذّر التحقق من سلامة التحديث، فأُلغي التثبيت"); return }
            _state.value = UpdateState.Installing(info)
            install(context, apk)
        } catch (e: kotlinx.coroutines.CancellationException) {
            _state.value = UpdateState.Available(info)
            throw e
        } catch (e: Exception) {
            fail(info, "تعذّر تنزيل التحديث، تحقق من الاتصال")
        }
    }

    private fun fail(info: UpdateInfo, msg: String) { _state.value = UpdateState.Failed(info, msg) }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun signedByAdab(context: Context, apk: File): Boolean {
        val pm = context.packageManager
        val certs: List<ByteArray> = if (Build.VERSION.SDK_INT >= 28) {
            val pi: PackageInfo = pm.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNING_CERTIFICATES) ?: return false
            if (pi.packageName != context.packageName) return false
            val si = pi.signingInfo ?: return false
            (if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory).map { it.toByteArray() }
        } else {
            val pi: PackageInfo = pm.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNATURES) ?: return false
            if (pi.packageName != context.packageName) return false
            pi.signatures?.map { it.toByteArray() } ?: return false
        }
        val md = MessageDigest.getInstance("SHA-256")
        return certs.any { c -> md.digest(c).joinToString("") { "%02x".format(it) } == SIGNING_CERT_SHA256 }
    }

    private fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("adab.apk", 0, apk.length()).use { out -> apk.inputStream().use { it.copyTo(out) }; session.fsync(out) }
            val intent = Intent(context, UpdateStatusReceiver::class.java).setAction(ACTION_STATUS)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
        }
    }

    internal fun onStatus(context: Context, intent: Intent) {
        val info = (_state.value as? UpdateState.Installing)?.info
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let(context::startActivity)
            }
            PackageInstaller.STATUS_SUCCESS -> _state.value = UpdateState.Idle
            PackageInstaller.STATUS_FAILURE_ABORTED -> _state.value = info?.let { UpdateState.Available(it) } ?: UpdateState.Idle
            else -> _state.value = UpdateState.Failed(info, "لم يكتمل التثبيت")
        }
    }
}

class UpdateStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = AppUpdater.onStatus(context, intent)
}
