package app.darb.car.update

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import androidx.core.content.pm.PackageInfoCompat
import app.darb.car.DarbPrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import net.prototux.aare.BuildConfig
import net.prototux.aare.DiagLog
import net.prototux.aare.R
import net.prototux.aare.service.ProjectionService
import net.prototux.aare.ui.MainActivity
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Darb's own updates, over the air. Every version is published beside its source, and darb/update.json there says
 * which is the newest and where it lies. This looks it up, offers it on the first page of the phone's app, downloads it
 * when the owner says so, makes sure that it's whole and signed with the key of the installed one, and hands it to
 * Android's installer.
 *
 * None of it while a car is connected: an update ends the app for a moment, and the car's screen with it.
 */
internal class Updates(
    private val context: Context,
    private val feed: String = FEED,
    private val installed: Long = BuildConfig.VERSION_CODE.toLong(),
    private val light: Boolean = BuildConfig.LIGHT,
    /** Builds from a workbench are signed with a key of their own: nothing that's published would go over them. */
    private val byItself: Boolean = !BuildConfig.DEBUG,
    private val driving: () -> Boolean = { ProjectionService.state.value.connected },
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val prefs = DarbPrefs.of(context)
    private val packages get() = context.packageManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var looking: Job? = null
    private var work: Job? = null
    @Volatile private var line: HttpURLConnection? = null
    /** What Android was handed last. Anything, while that isn't known: the app may have been ended since. */
    @Volatile private var handed = ANYTHING

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Newest)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** The app is in front of its owner: shows what's known, and goes on with an update that only lacked the phone's permission. */
    fun opened() {
        val wanted = now() - prefs.updateWanted in 0 until WANTED_FOR
        if (prefs.updateWanted != 0L) prefs.updateWanted = 0
        refresh(tell = false)
        if (wanted) update()
    }

    /**
     * Shows what's known and, if it's time, asks for the newest version. Returns at once. [tell]: with a notification
     * for a version that's new, as nobody is looking at the app.
     */
    fun refresh(tell: Boolean) {
        if (!byItself || !prefs.updates) return
        show()
        // Every few hours is enough, and a drive is no time for it. A clock that was set back starts anew.
        if (driving() || now() - prefs.updateAsked in 0 until EVERY) return
        look { if (tell) tell() }
    }

    /** Whether it looks for newer versions by itself. */
    @Synchronized fun follow(on: Boolean) {
        prefs.updates = on
        if (on) refresh(tell = false) else if (_state.value is UpdateState.Ready) _state.value = UpdateState.Newest
    }

    /** Asks for the newest version now, and shows it even if it was put off: [done] gets it, or null if there was no answer. */
    fun lookNow(done: (Release?) -> Unit) = look { release ->
        if (release != null) { prefs.updateLater = 0; show() }
        done(release)
    }

    @Synchronized private fun look(done: (Release?) -> Unit) {
        val before = looking
        looking = scope.launch {
            before?.join()
            val found = runCatching(::ask).onFailure { DiagLog.add("update: no word of the newest version: $it") }.getOrNull()
            show()
            done(found)
        }
    }

    private fun ask(): Release {
        // The minute keeps an answer from before a release out of the way.
        val call = open("$feed?t=${now() / 60_000}")
        try {
            val code = call.responseCode
            prefs.updateAsked = now()
            if (code != HttpURLConnection.HTTP_OK) throw IOException("HTTP $code")
            val text = call.inputStream.bufferedReader().use { it.readText() }
            return Release.read(text, light)?.also { prefs.updateFound = text } ?: throw IOException("nothing for this build in it")
        } finally {
            call.disconnect()
        }
    }

    /** The newest version there's word of, if it's newer than this one. */
    private fun known(): Release? = prefs.updateFound?.let { Release.read(it, light) }?.takeIf { it.code > installed }

    /** Offers what's known, unless an update is on its way or the owner put this one off. */
    @Synchronized private fun show() {
        val was = _state.value
        if (was !is UpdateState.Newest && was !is UpdateState.Ready) return
        val release = known()?.takeIf { it.code != prefs.updateLater || now() - prefs.updateLaterAt !in 0 until LATER }
        // Of what stood in its way, the car may have gone since, and the permission been given.
        val trouble = (was as? UpdateState.Ready)?.takeIf { it.release == release }?.trouble
            ?.takeIf { (it != Trouble.DRIVING || driving()) && (it != Trouble.PERMISSION || !allowed()) }
        _state.value = if (release == null) UpdateState.Newest else UpdateState.Ready(release, trouble)
    }

    /** Not now: the version comes back in a few days, or a newer one as soon as it's there. */
    @Synchronized fun later() {
        val release = (_state.value as? UpdateState.Ready)?.release ?: return
        prefs.updateLater = release.code
        prefs.updateLaterAt = now()
        _state.value = UpdateState.Newest
    }

    /** Whether the owner lets Darb install: a switch in the phone's settings, on the page [permission] opens. */
    fun allowed(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packages.canRequestPackageInstalls()

    /** The page with that switch. The update goes on by itself when the owner comes back from it (see [opened]). */
    @RequiresApi(Build.VERSION_CODES.O)
    fun permission(): Intent {
        prefs.updateWanted = now()
        return Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
    }

    /** Downloads the version that's offered, and installs it. */
    @Synchronized fun update() {
        val release = (_state.value as? UpdateState.Ready)?.release ?: return
        when {
            driving() -> _state.value = UpdateState.Ready(release, Trouble.DRIVING)
            !allowed() -> _state.value = UpdateState.Ready(release, Trouble.PERMISSION)
            else -> {
                val before = work
                _state.value = UpdateState.Downloading(release, null)
                work = scope.launch {
                    // One that was stopped may still be writing.
                    before?.join()
                    try {
                        val file = download(release)
                        step(UpdateState.Installing(release))
                        inspect(file, release)
                        install(file, release)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        DiagLog.add("update: ${release.name} isn't installed: $e")
                        step(UpdateState.Ready(release, (e as? Halt)?.trouble ?: if (e is IOException) Trouble.NETWORK else Trouble.REFUSED))
                    }
                }
            }
        }
    }

    /** Stops the download. What there is of it stays for the next try. */
    @Synchronized fun cancel() {
        val release = (_state.value as? UpdateState.Downloading)?.release ?: return
        work?.cancel()
        // It may be waiting for a network that's gone. Not from here: the screen's thread mustn't touch the network.
        val stopped = line
        scope.launch { stopped?.disconnect() }
        _state.value = UpdateState.Ready(release)
    }

    /** The update that's running has come to [state]; one that was stopped has no say any more. */
    private suspend fun step(state: UpdateState) {
        val job = currentCoroutineContext()
        synchronized(this) { job.ensureActive(); _state.value = state }
    }

    /** The file of [release], going on from where an earlier try ended. */
    private suspend fun download(release: Release): File {
        val folder = folder(context).apply { mkdirs() }
        val file = File(folder, "darb-${release.code}.apk")
        folder.listFiles()?.forEach { if (it != file) it.delete() }
        if (file.length() > 0 && sha256(file) == release.sha256) return file
        var there = file.length()
        val call = open(release.url).also { line = it }
        // As it is: packed for the way, its size wouldn't be known.
        call.setRequestProperty("Accept-Encoding", "identity")
        if (there > 0) call.setRequestProperty("Range", "bytes=$there-")
        try {
            when (val code = call.responseCode) {
                HttpURLConnection.HTTP_PARTIAL -> Unit
                HttpURLConnection.HTTP_OK -> there = 0
                // What there is of it isn't its beginning.
                RANGE_NOT_SATISFIABLE -> { file.delete(); return download(release) }
                else -> throw IOException("HTTP $code")
            }
            val size = call.contentLengthLong.let { if (it < 0) null else there + it }
            // Room for the rest of it, and for Android's own copy.
            if (size != null && folder.usableSpace < size - there + size) throw Halt(Trouble.ROOM)
            FileOutputStream(file, there > 0).use { out ->
                val piece = ByteArray(PIECE)
                val from = call.inputStream
                while (true) {
                    if (driving()) throw Halt(Trouble.DRIVING)
                    step(UpdateState.Downloading(release, size?.let { (there * 100 / it).toInt() }))
                    val n = from.read(piece)
                    if (n < 0) break
                    out.write(piece, 0, n)
                    there += n
                }
            }
            if (size != null && there < size) throw EOFException("$there of $size bytes")
        } finally {
            call.disconnect()
        }
        return file
    }

    /** Stops the update unless [file] is [release], whole and signed with this app's key. Android looks at all of that again. */
    private fun inspect(file: File, release: Release) {
        val trouble = if (sha256(file) != release.sha256) Trouble.DAMAGED else {
            val info = packages.getPackageArchiveInfo(file.path, SIGNERS)
            val ours = signers(packages.getPackageInfo(context.packageName, SIGNERS))
            when {
                info == null -> Trouble.DAMAGED
                info.packageName != context.packageName || PackageInfoCompat.getLongVersionCode(info) != release.code -> Trouble.STRANGER
                ours.isEmpty() || !signers(info).containsAll(ours) -> Trouble.STRANGER
                else -> return
            }
        }
        file.delete()
        throw Halt(trouble)
    }

    /** The keys of [info], and those from before a change of keys. */
    @Suppress("DEPRECATION")
    private fun signers(info: PackageInfo): Set<Signature> {
        val newer = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) null
            else info.signingInfo?.let { if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory }
        return (newer ?: info.signatures).orEmpty().toSet()
    }

    /** Hands [file] to Android, which has its say in [answered]. */
    private fun install(file: File, release: Release) {
        if (driving()) throw Halt(Trouble.DRIVING)
        val installer = packages.packageInstaller
        // One that never came to its end only takes up room; what Android says of it now is no news.
        handed = NOTHING
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        try {
            val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(file.length())
                // From Android 12 on, an app that may install may renew itself without another question.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            })
            handed = id
            installer.openSession(id).use { session ->
                session.openWrite("darb.apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out, PIECE) }
                    session.fsync(out)
                }
                prefs.updateInstalling = release.code
                // Android writes its answer into it.
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                session.commit(PendingIntent.getBroadcast(context, id, Intent(context, UpdateReceiver::class.java), flags).intentSender)
            }
        } catch (e: IOException) {
            // Its files are on the phone: what fails here is the room for them.
            throw Halt(Trouble.ROOM, e)
        }
        DiagLog.add("update: handed ${release.name} to Android")
    }

    /** Android's word on what it was handed as [session]: [status] is one of [PackageInstaller]'s, [question] the page on which the owner agrees. */
    @Synchronized fun answered(session: Int, status: Int, question: Intent?, message: String?) {
        if (handed != ANYTHING && handed != session) return
        DiagLog.add("update: Android's answer is $status ${message.orEmpty()}".trim())
        // The app may have been ended while its owner thought about it.
        val release = _state.value.release ?: known() ?: return
        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION && status != PackageInstaller.STATUS_SUCCESS) prefs.updateInstalling = 0
        _state.value = when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> question?.let { UpdateState.Asking(release, it) } ?: UpdateState.Ready(release, Trouble.REFUSED)
            // The app is about to be ended.
            PackageInstaller.STATUS_SUCCESS -> UpdateState.Newest
            // The owner said no.
            PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateState.Ready(release)
            PackageInstaller.STATUS_FAILURE_STORAGE -> UpdateState.Ready(release, Trouble.ROOM)
            else -> UpdateState.Ready(release, Trouble.REFUSED)
        }
    }

    /** The new version's first moment: says so if it came this way, and clears away what it came in. */
    fun replaced() {
        folder(context).deleteRecursively()
        val renewed = prefs.updateInstalling == installed
        prefs.updateInstalling = 0
        if (!renewed) { notifications?.cancel(NOTIFICATION_ID); return }
        val now = prefs.updateFound?.let { Release.read(it, light) }?.takeIf { it.code == installed }
        notify(context.getString(R.string.darb_update_done, now?.name ?: BuildConfig.VERSION_NAME), now?.notes.orEmpty())
    }

    /** Tells of the version that's offered: of each one once. */
    private fun tell() {
        val release = (_state.value as? UpdateState.Ready)?.release ?: return
        if (release.code == prefs.updateTold) return
        prefs.updateTold = release.code
        notify(context.getString(R.string.darb_update_title, release.name), context.getString(R.string.darb_update_open))
    }

    private val notifications get() = context.getSystemService(NotificationManager::class.java)

    private fun notify(title: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            notifications?.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.darb_update_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(context, NOTIFICATION_ID, Intent(context, MainActivity::class.java).setAction(ACTION_SHOW),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = ProjectionService.notificationBuilder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true)
        runCatching { notifications?.notify(NOTIFICATION_ID, notification.build()) }.onFailure { DiagLog.add("update: no notification: $it") }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 20_000
        useCaches = false
        setRequestProperty("User-Agent", "Duroob")
    }

    /** Ends an update for a reason its owner is told. */
    private class Halt(val trouble: Trouble, cause: Throwable? = null) : IOException("$trouble", cause)

    companion object {
        private const val FEED = "https://raw.githubusercontent.com/zdbkz578k4-cell/car-Apps/main/darb/update.json"
        /** Every version, for a browser. */
        const val PAGE = "https://github.com/zdbkz578k4-cell/car-Apps/releases"
        /** Opens the app at its first page, where the new version is. */
        const val ACTION_SHOW = "app.darb.car.action.UPDATE"
        private const val HOUR = 3_600_000L
        private const val EVERY = 6 * HOUR
        private const val LATER = 72 * HOUR
        /** How long the way to the phone's settings and back may take. */
        private const val WANTED_FOR = HOUR / 4
        private const val PIECE = 64 * 1024
        private const val RANGE_NOT_SATISFIABLE = 416
        // Android numbers what it's handed from 1.
        private const val NOTHING = 0
        private const val ANYTHING = -1
        private const val CHANNEL = "updates"
        // AARE uses 1 to 6.
        internal const val NOTIFICATION_ID = 7

        /** Android 9, 10 and 13 read a file's keys only when they're asked in the old way. */
        @Suppress("DEPRECATION") @SuppressLint("InlinedApi")
        private val SIGNERS = PackageManager.GET_SIGNATURES or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else 0)

        internal fun folder(context: Context) = File(context.cacheDir, "updates")

        internal fun sha256(file: File): String {
            val sum = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { from ->
                val piece = ByteArray(PIECE)
                while (true) { val n = from.read(piece); if (n < 0) break; sum.update(piece, 0, n) }
            }
            return sum.digest().joinToString("") { "%02x".format(it) }
        }

        @SuppressLint("StaticFieldLeak") // the application's
        @Volatile @VisibleForTesting internal var one: Updates? = null
        fun of(context: Context): Updates = one ?: synchronized(this) { one ?: Updates(context.applicationContext).also { one = it } }

        /** Whether the notification was tapped, until the first page is open. */
        val wanted = MutableStateFlow(false)
    }
}
