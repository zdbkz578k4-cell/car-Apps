package net.prototux.aare.ui.car

/** The position extrapolated from the last sample while playing, as the full-screen player does. */
internal fun mediaProgress(positionMs: Long, durationMs: Long, playing: Boolean, updatedAtMs: Long, nowMs: Long, speed: Float = 1f): Float {
    if (durationMs <= 0) return 0f
    return (placeNow(positionMs, playing, updatedAtMs, nowMs, speed).toFloat() / durationMs).coerceIn(0f, 1f)
}

/** Darb: where what plays is at [nowMs]: on from where it was at [updatedAtMs], at its own pace ([speed]: an episode may be heard at 1.5). */
internal fun placeNow(positionMs: Long, playing: Boolean, updatedAtMs: Long, nowMs: Long, speed: Float): Long =
    if (playing) positionMs + ((nowMs - updatedAtMs).coerceAtLeast(0) * speed.toDouble()).toLong() else positionMs
