package app.darb.car.library.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo

/**
 * How long to go on trying: on the road the network comes and goes, so a lost connection is tried
 * again for as long as it takes; what a site says it doesn't have is given up at once.
 */
@OptIn(UnstableApi::class)
internal object Patience : DefaultLoadErrorHandlingPolicy() {
    private const val SITE_IN_TROUBLE_TRIES = 6

    override fun getMinimumLoadableRetryCount(dataType: Int): Int = Int.MAX_VALUE

    override fun getRetryDelayMsFor(info: LoadErrorInfo): Long {
        val answer = answer(info.exception) ?: return super.getRetryDelayMsFor(info)
        return if (gone(answer) || info.errorCount >= SITE_IN_TROUBLE_TRIES) C.TIME_UNSET else super.getRetryDelayMsFor(info)
    }

    /** The site answered, but not with the sound: its answer's number. */
    fun answer(error: Throwable): Int? = generateSequence(error) { it.cause }.filterIsInstance<InvalidResponseCodeException>().firstOrNull()?.responseCode

    /** The site has no such recording, or won't give it. */
    fun gone(answer: Int): Boolean = answer in 400..499 && answer != 408 && answer != 429
}
