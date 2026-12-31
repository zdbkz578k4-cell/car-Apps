package app.darb.car.update

import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.os.Build
import android.provider.Settings
import app.darb.car.DarbPrefs
import net.prototux.aare.R
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowPackageInstaller
import org.robolectric.util.ReflectionHelpers
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Darb's updates over the air, from the word of a new version to Android's installer, with a server of the tests' own. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = Application::class, shadows = [UpdatesTest.Installer::class, UpdatesTest.Session::class])
class UpdatesTest {
    private val context: Application = RuntimeEnvironment.getApplication()
    private val prefs = DarbPrefs.of(context)
    private val shelf = Shelf()
    private val ours = Signature("0a0b0c")
    private var driving = false
    private var now = 1_800_000_000_000L
    private val updates = Updates(context)
    private val apk get() = File(Updates.folder(context), "darb-301.apk")

    private fun Updates(context: Application, installed: Long = 300, light: Boolean = false) =
        Updates(context, "${shelf.url}/update.json", installed, light, byItself = true, driving = { driving }, now = { now })

    @Before fun start() {
        handed = null; params = null; written = ByteArrayOutputStream()
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        shadowOf(context.packageManager).getInternalMutablePackageInfo(context.packageName).sign(ours)
        published()
        shadowOf(context.packageManager).setPackageArchiveInfo(apk.path, file())
    }

    @After fun end() = shelf.close()

    private fun PackageInfo.sign(vararg keys: Signature) {
        @Suppress("DEPRECATION")
        signatures = arrayOf(*keys)
        if (Build.VERSION.SDK_INT >= 28) signingInfo = Shadow.newInstanceOf(SigningInfo::class.java).also { shadowOf(it).setSignatures(arrayOf(*keys)) }
    }

    /** What Android reads in the file of 0.3.1. */
    private fun file(name: String = context.packageName, code: Long = 301, key: Signature = ours) = PackageInfo().apply {
        packageName = name
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 28) longVersionCode = code else versionCode = code.toInt()
        sign(key)
    }

    private fun published(code: Long = 301, name: String = "0.3.1", sha256: String = sum(shelf.file)) {
        shelf.word = """{"versionCode":$code,"versionName":"$name","apkUrl":"${shelf.url}/darb.apk","sha256":"$sha256","size":${shelf.file.size},"notes":"• أسرع"}"""
    }

    private fun sum(bytes: ByteArray) = File.createTempFile("sum", null).let { it.writeBytes(bytes); Updates.sha256(it).also { _ -> it.delete() } }

    private fun until(what: String, done: () -> Boolean) {
        for (i in 1..1000) { if (done()) return; Thread.sleep(10) }
        throw AssertionError("$what: it's ${updates.state.value}, and was asked for ${shelf.asked}")
    }

    private inline fun <reified S : UpdateState> become(crossinline fits: (S) -> Boolean = { true }): S {
        until(S::class.java.simpleName) { (updates.state.value as? S)?.let(fits) == true }
        return updates.state.value as S
    }

    private fun offered() { updates.opened(); become<UpdateState.Ready>() }

    @Test fun `a newer version is offered, and no other`() {
        offered()
        assertEquals("0.3.1", updates.state.value.release?.name)
        for (code in listOf(300L, 299L)) {
            published(code)
            val asked = CountDownLatch(1)
            var found: Release? = null
            updates.lookNow { found = it; asked.countDown() }
            assertTrue(asked.await(10, TimeUnit.SECONDS))
            assertEquals(code, found?.code)
            assertEquals(UpdateState.Newest, updates.state.value)
        }
    }

    @Test fun `it's asked for every six hours, and never in the car`() {
        driving = true
        updates.opened()
        Thread.sleep(300)
        assertEquals(emptyList<String>(), shelf.asked)
        driving = false
        offered()
        now += 5 * HOUR
        updates.opened()
        Thread.sleep(300)
        assertEquals(1, shelf.asked.size)
        now += HOUR
        updates.opened()
        until("asked again") { shelf.asked.size == 2 }
    }

    @Test fun `switched off it asks for nothing, and shows nothing`() {
        offered()
        updates.follow(false)
        assertEquals(UpdateState.Newest, updates.state.value)
        now += 7 * HOUR
        updates.opened()
        updates.refresh(tell = true)
        Thread.sleep(300)
        assertEquals(1, shelf.asked.size)
        updates.follow(true)
        become<UpdateState.Ready>()
    }

    @Test fun `without an answer it says so when asked, and is quiet otherwise`() {
        shelf.word = null
        val asked = CountDownLatch(1)
        var found: Release? = Release(1, "", "", "", 0, "")
        updates.lookNow { found = it; asked.countDown() }
        assertTrue(asked.await(10, TimeUnit.SECONDS))
        assertNull(found)
        assertEquals(UpdateState.Newest, updates.state.value)
    }

    @Test fun `put off, a version comes back after three days, and a newer one at once`() {
        offered()
        updates.later()
        assertEquals(UpdateState.Newest, updates.state.value)
        now += HOUR
        updates.opened()
        assertEquals(UpdateState.Newest, updates.state.value)
        now += 72 * HOUR
        updates.opened()
        become<UpdateState.Ready>()
        updates.later()
        published(302, "0.3.2")
        now += 7 * HOUR
        updates.opened()
        become<UpdateState.Ready> { it.release.code == 302L }
    }

    @Test fun `it's downloaded, looked over, and handed to Android`() {
        offered()
        updates.update()
        until("handed over") { handed != null }
        become<UpdateState.Installing>()
        assertArrayEquals(shelf.file, written.toByteArray())
        assertEquals(context.packageName, ReflectionHelpers.getField(params, "appPackageName"))
        assertEquals(shelf.file.size.toLong(), ReflectionHelpers.getField(params, "sizeBytes"))
        // Without another question, where Android knows of that.
        if (Build.VERSION.SDK_INT >= 31) assertEquals(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED, ReflectionHelpers.getField(params, "requireUserAction"))
        assertEquals("it's known after the app was ended", 301L, prefs.updateInstalling)
    }

    @Test fun `the light build gets its own file`() {
        shelf.word = """{"versionCode":301,"versionName":"0.3.1","apkUrl":"${shelf.url}/whole.apk","sha256":"${"00".repeat(32)}",
            "light":{"apkUrl":"${shelf.url}/darb.apk","sha256":"${sum(shelf.file)}"}}"""
        val light = Updates(context, light = true)
        light.opened()
        until("offered") { light.state.value is UpdateState.Ready }
        light.update()
        until("handed over") { handed != null }
        assertEquals(listOf("/update.json", "/darb.apk"), shelf.asked)
    }

    @Test fun `a file that isn't the published one is thrown away`() {
        published(sha256 = "00".repeat(32))
        offered()
        updates.update()
        assertEquals(Trouble.DAMAGED, become<UpdateState.Ready> { it.trouble != null }.trouble)
        assertFalse(apk.exists())
        assertNull(handed)
    }

    @Test fun `so is one that Android can't read`() {
        shadowOf(context.packageManager).setPackageArchiveInfo(apk.path, null)
        offered()
        updates.update()
        assertEquals(Trouble.DAMAGED, become<UpdateState.Ready> { it.trouble != null }.trouble)
        assertNull(handed)
    }

    @Test fun `one of another key, another app or another number isn't installed`() {
        offered()
        for (stranger in listOf(file(key = Signature("0d0e0f")), file(name = "com.adab.arabic"), file(code = 299))) {
            shadowOf(context.packageManager).setPackageArchiveInfo(apk.path, stranger)
            updates.update()
            assertEquals(Trouble.STRANGER, become<UpdateState.Ready> { it.trouble != null }.trouble)
            assertFalse(apk.exists())
            assertNull(handed)
        }
    }

    @Test @Config(sdk = [36]) fun `one with a new key that the old one vouches for is`() {
        shadowOf(context.packageManager).setPackageArchiveInfo(apk.path, file().apply {
            signingInfo = Shadow.newInstanceOf(SigningInfo::class.java).also {
                shadowOf(it).setSignatures(arrayOf(Signature("0d0e0f")))
                shadowOf(it).setPastSigningCertificates(arrayOf(ours, Signature("0d0e0f")))
            }
        })
        offered()
        updates.update()
        until("handed over") { handed != null }
    }

    @Test fun `a download that was cut off goes on from there`() {
        shelf.cutAfter = 150_000
        offered()
        updates.update()
        assertEquals(Trouble.NETWORK, become<UpdateState.Ready> { it.trouble != null }.trouble)
        val there = apk.length()
        assertTrue("some of it is there: $there", there in 1..150_000)
        shelf.cutAfter = null
        updates.update()
        until("handed over") { handed != null }
        assertEquals("/darb.apk bytes=$there-", shelf.asked.last())
        assertArrayEquals(shelf.file, written.toByteArray())
    }

    @Test fun `it starts anew where parts aren't given, or what's there is no part`() {
        offered()
        apk.parentFile!!.mkdirs()
        apk.writeBytes(ByteArray(1000))
        shelf.parts = false
        updates.update()
        until("handed over") { handed != null }
        assertArrayEquals(shelf.file, written.toByteArray())

        // More than there is of it.
        updates.answered(session, PackageInstaller.STATUS_FAILURE_ABORTED, null, null)
        apk.writeBytes(ByteArray(shelf.file.size + 5))
        shelf.parts = true
        handed = null
        updates.update()
        until("handed over again") { handed != null }
        assertEquals(listOf("/darb.apk bytes=${shelf.file.size + 5}-", "/darb.apk"), shelf.asked.takeLast(2))
        assertArrayEquals(shelf.file, written.toByteArray())
    }

    @Test fun `what's whole isn't downloaded again`() {
        offered()
        updates.update()
        until("handed over") { handed != null }
        updates.answered(session, PackageInstaller.STATUS_FAILURE_ABORTED, null, null)
        handed = null
        val asked = shelf.asked.size
        updates.update()
        until("handed over again") { handed != null }
        assertEquals(asked, shelf.asked.size)
    }

    /** A download that has come to its middle, where the server keeps the rest back. */
    private fun halfWay(): Release {
        shelf.holdAfter = 200_000
        offered()
        updates.update()
        return become<UpdateState.Downloading> { (it.percent ?: 0) > 10 }.release
    }

    @Test fun `stopped, it's offered again at once, and has no say any more`() {
        val release = halfWay()
        updates.cancel()
        assertEquals(UpdateState.Ready(release), updates.state.value)
        shelf.holdAfter = null
        Thread.sleep(300)
        assertEquals(UpdateState.Ready(release), updates.state.value)
        assertNull(handed)
    }

    @Test fun `one that was stopped doesn't write into the next`() {
        offered()
        // It goes on from an earlier one: so it writes at the file's end, wherever that is by then.
        apk.parentFile!!.mkdirs()
        apk.writeBytes(shelf.file.copyOf(100_000))
        shelf.holdAfter = 100_000
        updates.update()
        become<UpdateState.Downloading> { (it.percent ?: 0) >= 50 }
        updates.cancel()
        updates.update()
        Thread.sleep(200)
        shelf.holdAfter = null
        until("handed over") { handed != null }
        assertArrayEquals(shelf.file, written.toByteArray())
    }

    @Test fun `a car that connects ends it`() {
        val release = halfWay()
        driving = true
        // Only a little more of it comes: it's the car that ends it, not the end of the file.
        shelf.holdAfter = 250_000
        assertEquals(Trouble.DRIVING, become<UpdateState.Ready> { it.trouble != null }.trouble)
        shelf.holdAfter = null
        // Nor does it begin in one.
        updates.update()
        assertEquals(Trouble.DRIVING, (updates.state.value as UpdateState.Ready).trouble)
        driving = false
        updates.opened()
        assertEquals("it's gone when the car is", UpdateState.Ready(release), updates.state.value)
        assertNull(handed)
    }

    @Test fun `nor is it installed in a car that connects at its end`() {
        val release = halfWay()
        updates.cancel()
        shelf.holdAfter = null
        // It's all there already.
        apk.writeBytes(shelf.file)
        var looks = 0
        val last = Updates(context, "${shelf.url}/update.json", 300, light = false, byItself = true, driving = { ++looks > 2 }, now = { now })
        last.opened()
        assertEquals(UpdateState.Ready(release), last.state.value)
        last.update()
        until("ended by the car") { (last.state.value as? UpdateState.Ready)?.trouble == Trouble.DRIVING }
        assertNull(handed)
    }

    @Test fun `it goes on by itself once the phone lets it install`() {
        shadowOf(context.packageManager).setCanRequestPackageInstalls(false)
        offered()
        updates.update()
        assertEquals(Trouble.PERMISSION, (updates.state.value as UpdateState.Ready).trouble)
        assertEquals(1, shelf.asked.size)

        val page = updates.permission()
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, page.action)
        assertEquals("package:${context.packageName}", page.dataString)
        // Back without having turned it on.
        updates.opened()
        assertEquals(Trouble.PERMISSION, (updates.state.value as UpdateState.Ready).trouble)

        updates.permission()
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        // Turning it on may end the app: what comes back is a new one.
        val again = Updates(context)
        again.opened()
        until("handed over") { handed != null }
    }

    @Test fun `but not when it was turned on long after`() {
        shadowOf(context.packageManager).setCanRequestPackageInstalls(false)
        offered()
        updates.permission()
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        now += HOUR
        updates.opened()
        Thread.sleep(200)
        assertNull((updates.state.value as UpdateState.Ready).trouble)
        assertNull(handed)
    }

    @Test fun `Android's answers are passed on`() {
        val question = Intent("android.content.pm.action.CONFIRM_INSTALL")
        fun handOver() { handed = null; updates.update(); until("handed over") { handed != null } }
        fun answered(status: Int, question: Intent? = null, message: String? = null) = updates.answered(session, status, question, message)
        offered()
        handOver()
        answered(PackageInstaller.STATUS_PENDING_USER_ACTION, question)
        assertSame(question, (updates.state.value as UpdateState.Asking).question)
        answered(PackageInstaller.STATUS_FAILURE_ABORTED, message = "User rejected permissions")
        assertEquals("the owner knows why", null, (updates.state.value as UpdateState.Ready).trouble)
        assertEquals(0L, prefs.updateInstalling)
        for ((status, trouble) in listOf(PackageInstaller.STATUS_FAILURE_STORAGE to Trouble.ROOM, PackageInstaller.STATUS_FAILURE_CONFLICT to Trouble.REFUSED, PackageInstaller.STATUS_FAILURE_BLOCKED to Trouble.REFUSED)) {
            handOver()
            answered(status)
            assertEquals(trouble, (updates.state.value as UpdateState.Ready).trouble)
        }
        handOver()
        answered(PackageInstaller.STATUS_SUCCESS)
        assertEquals(301L, prefs.updateInstalling)
        // The app was ended while the owner thought about it.
        val again = Updates(context)
        again.answered(session, PackageInstaller.STATUS_PENDING_USER_ACTION, question, null)
        assertSame(question, (again.state.value as UpdateState.Asking).question)
    }

    @Test fun `what's left of an earlier one is given up, and has no say in the next`() {
        offered()
        updates.update()
        until("handed over") { handed != null }
        val first = session
        assertEquals(listOf(first), context.packageManager.packageInstaller.mySessions.map { it.sessionId })
        // The app was ended before the owner agreed, and starts again.
        val again = Updates(context)
        handed = null
        again.opened()
        again.update()
        until("handed over again") { handed != null }
        assertEquals("only the new one is left", listOf(session), context.packageManager.packageInstaller.mySessions.map { it.sessionId })
        val state = again.state.value
        again.answered(first, PackageInstaller.STATUS_FAILURE_ABORTED, null, "Session was abandoned")
        assertSame(state, again.state.value)
        assertEquals(301L, prefs.updateInstalling)
        again.answered(session, PackageInstaller.STATUS_FAILURE_ABORTED, null, null)
        assertEquals(0L, prefs.updateInstalling)
    }

    @Test fun `the new version says that it's there, if it came this way`() {
        offered()
        updates.update()
        until("handed over") { handed != null }
        val new = Updates(context, installed = 301)
        new.replaced()
        val notice = shadowOf(context.getSystemService(NotificationManager::class.java)).getNotification(Updates.NOTIFICATION_ID)
        assertEquals(context.getString(R.string.darb_update_done, "0.3.1"), shadowOf(notice).contentTitle)
        assertEquals("• أسرع", shadowOf(notice).contentText)
        assertFalse(Updates.folder(context).exists())
        assertEquals(UpdateState.Newest, new.state.value)

        // The next one was installed by hand.
        Updates(context, installed = 302).replaced()
        assertEquals(0, shadowOf(context.getSystemService(NotificationManager::class.java)).size())
    }

    @Test fun `after a drive, a notification tells of each version once`() {
        val notices = shadowOf(context.getSystemService(NotificationManager::class.java))
        updates.refresh(tell = true)
        until("told") { notices.size() == 1 }
        val notice = notices.getNotification(Updates.NOTIFICATION_ID)
        assertEquals(context.getString(R.string.darb_update_title, "0.3.1"), shadowOf(notice).contentTitle)
        assertEquals(Updates.ACTION_SHOW, shadowOf(notice.contentIntent).savedIntent.action)
        context.getSystemService(NotificationManager::class.java).cancelAll()
        now += 7 * HOUR
        updates.refresh(tell = true)
        until("asked again") { shelf.asked.size == 2 }
        Thread.sleep(300)
        assertEquals(0, notices.size())
    }

    @Test fun `only the phone itself reaches the receiver`() {
        val new = Intent(Intent.ACTION_MY_PACKAGE_REPLACED).setPackage(context.packageName)
        val receiver = context.packageManager.queryBroadcastReceivers(new, 0).map { it.activityInfo }.single { it.name == UpdateReceiver::class.java.name }
        assertFalse(receiver.exported)
        updates.lookNow {}
        become<UpdateState.Ready>()
        Updates.one = updates
        try {
            val question = Intent("android.content.pm.action.CONFIRM_INSTALL")
            UpdateReceiver().onReceive(context, Intent(context, UpdateReceiver::class.java).putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_PENDING_USER_ACTION).putExtra(Intent.EXTRA_INTENT, question))
            assertEquals(question.action, (updates.state.value as UpdateState.Asking).question.action)
            prefs.updateInstalling = 300
            UpdateReceiver().onReceive(context, new)
            assertEquals(0L, prefs.updateInstalling)
        } finally {
            Updates.one = null
        }
    }

    /** Android's installer, with an eye on what it's asked for. */
    @Implements(PackageInstaller::class)
    class Installer : ShadowPackageInstaller() {
        @Implementation public override fun createSession(p: PackageInstaller.SessionParams): Int { params = p; return super.createSession(p).also { session = it } }
    }

    @Implements(PackageInstaller.Session::class)
    class Session : ShadowPackageInstaller.ShadowSession() {
        @Implementation public override fun openWrite(name: String, offset: Long, length: Long): OutputStream = ByteArrayOutputStream().also { written = it }
        @Implementation public override fun fsync(out: OutputStream) = Unit
        @Implementation public override fun commit(answer: IntentSender) { handed = answer }
        @Implementation public override fun close() = Unit
    }

    private companion object {
        const val HOUR = 3_600_000L
        @Volatile var params: PackageInstaller.SessionParams? = null
        @Volatile var session = 0
        @Volatile var written = ByteArrayOutputStream()
        @Volatile var handed: IntentSender? = null
    }
}
