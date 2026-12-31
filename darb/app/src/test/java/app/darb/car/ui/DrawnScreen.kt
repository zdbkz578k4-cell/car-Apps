package app.darb.car.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import net.prototux.aare.ui.car.CarActions
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import java.lang.reflect.Proxy
import java.time.Duration

/**
 * A screen of the app drawn by its own code, [width] x [height] pixels, to read off what stands on it.
 * To be closed: a screen that leaves work undone keeps the next test's from ever changing.
 */
internal class DrawnScreen<A : ComponentActivity>(private val screen: ActivityController<A>, private val width: Int, private val height: Int) : AutoCloseable {
    val activity: A get() = screen.get()

    /** What stands on it now. */
    fun nodes(): List<SemanticsNode> {
        picture()
        return all(root(activity.window.decorView)!!.semanticsOwner.unmergedRootSemanticsNode)
    }

    /** What it looks like now. */
    fun picture(): Bitmap {
        val window = activity.window.decorView
        window.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        window.layout(0, 0, width, height)
        // Nothing has its place before it's drawn; drawn twice, what the first time set off is done too.
        val drawn = List(2) {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { window.draw(Canvas(it)); settle() }
        }.last()
        check(Recomposer.runningRecomposers.value.isNotEmpty()) { "an error stopped the screen: it's in the test's output" }
        return drawn
    }

    /** Presses [node] with a finger, in its middle. */
    fun press(node: SemanticsNode) = press(node.boundsInRoot.center)

    fun press(at: Offset) {
        val view = root(activity.window.decorView) as View
        val now = SystemClock.uptimeMillis()
        for ((after, what) in listOf(0L to MotionEvent.ACTION_DOWN, 60L to MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now + after, what, at.x, at.y, 0)
            view.dispatchTouchEvent(event)
            event.recycle()
        }
        settle()
    }

    /** Puts a finger down at [from] and moves it [by], once it has lain there if it's [held] first. */
    fun drag(from: Offset, by: Offset, held: Boolean = false) {
        val view = root(activity.window.decorView) as View
        val down = SystemClock.uptimeMillis()
        fun touch(what: Int, at: Offset) = MotionEvent.obtain(down, SystemClock.uptimeMillis(), what, at.x, at.y, 0).run { view.dispatchTouchEvent(this); recycle() }
        touch(MotionEvent.ACTION_DOWN, from)
        // A finger that lies still is timed by the clock on the wall.
        if (held) repeat(14) { Thread.sleep(50); shadowOf(Looper.getMainLooper()).idle() }
        for (step in 1..10) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16)); touch(MotionEvent.ACTION_MOVE, from + by * (step / 10f)) }
        touch(MotionEvent.ACTION_UP, from + by)
        settle()
    }

    fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    override fun close() {
        screen.pause().stop().destroy()
        settle()
    }

    private fun root(view: View): ViewRootForTest? = view as? ViewRootForTest
        ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { root(group.getChildAt(it)) } }

    private fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)

    companion object {
        /** The car's screen at its smallest, with [content] on it. */
        fun car(content: @Composable () -> Unit): DrawnScreen<ComponentActivity> =
            DrawnScreen(Robolectric.buildActivity(ComponentActivity::class.java).setup(), 800, 480).also { it.activity.setContent(content = content) }

        /** Buttons that do nothing. */
        val noActions = actions { _, _ -> }

        /** Buttons that only tell what was asked for, and of what. */
        fun actions(asked: (String, Any?) -> Unit) = Proxy.newProxyInstance(DrawnScreen::class.java.classLoader, arrayOf(CarActions::class.java)) { me, method, with ->
            when (method.name) {
                // The screen compares them each time it's drawn anew.
                "equals" -> me === with[0]
                "hashCode" -> System.identityHashCode(me)
                else -> { asked(method.name, with?.firstOrNull()); null }
            }
        } as CarActions
    }
}

/** What's written here. */
internal val SemanticsNode.words: String? get() = config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }

/** What this is called, for a picture or a button. */
internal val SemanticsNode.called: String? get() = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString("")

/** How the words here are laid out. */
internal val SemanticsNode.layout: TextLayoutResult?
    get() = mutableListOf<TextLayoutResult>().also { config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) }.singleOrNull()
