package app.darb.car.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.StringRes
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import net.prototux.aare.R
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarNotice
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.NoticeOverlay
import net.prototux.aare.ui.theme.CarTheme
import net.prototux.aare.ui.theme.CarThemes
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.reflect.Proxy

/** A notice on the car's screen is read at a glance or not at all: none of Darb's own is cut short on 800 x 480. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w800dp-h480dp-land-mdpi", application = android.app.Application::class)
class NoticesFitTest {
    private val c: Context = RuntimeEnvironment.getApplication()
    private val icon = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)

    @Test fun `every notice fits in Arabic`() = assertEquals(emptyList<String>(), notices("أورجانيك مابس", "واتساب", "بوابة البيت", "محمد").flatMap(::cut))

    @Test
    @Config(qualifiers = "en-w800dp-h480dp-land-mdpi")
    fun `and in English`() = assertEquals(emptyList<String>(), notices("Organic Maps", "WhatsApp", "House gate", "Mohammed").flatMap(::cut))

    private class Notice(val title: String, val text: String, val icon: Bitmap? = null)

    private fun notices(app: String, chat: String, action: String, person: String): List<Notice> {
        fun s(@StringRes id: Int, vararg args: Any) = c.getString(id, *args)
        val number = "0501234567"
        return listOf(
            Notice(s(R.string.audio_settings_title), s(R.string.audio_notice_allow_capture)),
            Notice(s(R.string.audio_settings_title), s(R.string.audio_notice_setup_hint)),
            Notice(s(R.string.darb_no_maps_title), s(R.string.darb_no_maps_text)),
            Notice(s(R.string.notif_navigation_title), s(R.string.notif_navigation_no_app_text)),
            Notice(s(R.string.notif_navigation_title), s(R.string.notif_navigation_not_opened_text)),
            Notice(s(R.string.notif_assistant_title), s(R.string.notif_assistant_choose_text)),
            Notice(s(R.string.notif_assistant_title), s(R.string.notif_assistant_open_aare_once, "ChatGPT")),
            Notice(s(R.string.notif_assistant_title), s(R.string.notif_assistant_cant_open, "ChatGPT")),
            Notice(s(R.string.notif_parked_only_title), s(R.string.notif_parked_only_text)),
            Notice(s(R.string.notif_not_calling_title), s(R.string.notif_not_calling_text, app)),
            Notice(s(R.string.notif_calling_title, number), s(R.string.notif_asked_by, app)),
            Notice(s(R.string.notif_call_confirm_title, number), s(R.string.notif_asked_by, app)),
            Notice(app, s(R.string.notif_no_nav_app)),
            Notice(app, s(R.string.notif_cant_open)),
            Notice(action, s(R.string.home_action_done)),
            Notice(s(R.string.home_arrival_title), s(R.string.home_confirm_question, action)),
            Notice(s(R.string.voip_mic_title, chat), s(R.string.voip_mic_car_text), icon),
            Notice(s(R.string.voip_call_failed_title, chat), s(R.string.voip_call_failed_text), icon),
            Notice(s(R.string.phone_notice_calling_title), "$person · $chat", icon),
            Notice(person, s(R.string.msg_reply_sent)),
            Notice(person, s(R.string.msg_reply_rejected, chat)),
        )
    }

    /** The texts of [notice] that the car's screen would cut short. */
    private fun cut(notice: Notice): List<String> {
        val state = CarUiState().apply { theme = CarThemes.byId("darb"); notices += CarNotice("n", notice.title, notice.text, notice.icon) }
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val actions = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(CarActions::class.java)) { _, _, _ -> null } as CarActions
        activity.get().setContent { CarTheme(night = true, theme = state.theme) { NoticeOverlay(state, actions, Modifier) } }
        val window = activity.get().window.decorView
        window.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY))
        window.layout(0, 0, 800, 480)
        window.draw(Canvas(Bitmap.createBitmap(800, 480, Bitmap.Config.ARGB_8888)))
        shadowOf(Looper.getMainLooper()).idle()
        val texts = texts(root(window)!!.semanticsOwner.rootSemanticsNode)
        assertEquals("both are on the screen", listOf(notice.title, notice.text), texts.map { it.layoutInput.text.text })
        return texts.filter { r -> r.didOverflowHeight || (0 until r.lineCount).any(r::isLineEllipsized) }.map { it.layoutInput.text.text }
            .also { activity.pause().stop().destroy() }
    }

    private fun root(view: View): ViewRootForTest? = view as? ViewRootForTest
        ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { root(group.getChildAt(it)) } }

    private fun texts(node: SemanticsNode): List<TextLayoutResult> {
        val out = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(out)
        return out + node.children.flatMap(::texts)
    }
}
