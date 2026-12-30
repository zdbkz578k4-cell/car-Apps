package app.darb.car.library

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import app.darb.car.library.signs.Covers
import app.darb.car.library.signs.SignProvider
import net.prototux.aare.R

/** The library's rows, tiles and tracks as media3 has them, which any car screen or player understands. */
@OptIn(UnstableApi::class)
internal class MediaItems(private val context: Context) {
    fun root(): MediaItem = MediaItem.Builder().setMediaId(Library.ROOT).setMediaMetadata(
        MediaMetadata.Builder().setTitle(context.getString(R.string.app_name)).setIsBrowsable(true).setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED).setExtras(style(tiles = false)).build(),
    ).build()

    fun tab(entry: Entry): MediaItem = item(entry).let { item ->
        val icon = when (Section.byId(entry.id)) {
            Section.QURAN -> R.drawable.ic_darb_quran
            Section.PODCAST -> R.drawable.ic_darb_podcast
            Section.ADAB -> R.drawable.ic_darb_adab
            else -> R.drawable.ic_darb_radio
        }
        val uri = Uri.Builder().scheme(ContentResolver.SCHEME_ANDROID_RESOURCE).authority(context.packageName)
            .appendPath(context.resources.getResourceTypeName(icon)).appendPath(context.resources.getResourceEntryName(icon)).build()
        item.buildUpon().setMediaMetadata(item.mediaMetadata.buildUpon().setArtworkUri(uri).build()).build()
    }

    fun item(entry: Entry): MediaItem {
        val extras = if (entry.plays) Bundle() else style(entry.opensTiles)
        entry.heading?.let { extras.putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, it) }
        if (entry.plays && Section.ofMediaId(entry.id) != Section.RADIO) {
            extras.putInt(MediaConstants.EXTRAS_KEY_COMPLETION_STATUS, when (entry.heard) {
                null -> MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_NOT_PLAYED
                1f -> MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_FULLY_PLAYED
                else -> MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_PARTIALLY_PLAYED
            })
            entry.heard?.let { extras.putDouble(MediaConstants.EXTRAS_KEY_COMPLETION_PERCENTAGE, it.toDouble()) }
        }
        val metadata = MediaMetadata.Builder().setTitle(entry.title).setSubtitle(entry.subtitle).setArtist(entry.subtitle)
            .setArtworkUri(uri(entry.art)).setIsPlayable(entry.plays).setIsBrowsable(!entry.plays)
            .setMediaType(type(entry.id, entry.plays)).setExtras(extras)
        return MediaItem.Builder().setMediaId(entry.id).setMediaMetadata(metadata.build()).build()
    }

    /** What the player plays: with its address, and what's told of it while it does. */
    fun item(track: Track): MediaItem {
        val metadata = MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album)
            .setArtworkUri(uri(track.art)).setIsPlayable(true).setIsBrowsable(false).setMediaType(type(track.id, plays = true))
        if (track.durationMs > 0) metadata.setDurationMs(track.durationMs)
        return MediaItem.Builder().setMediaId(track.id).setUri(track.url)
            // Addresses change from one reading of a feed to the next; the recording is the same.
            .setCustomCacheKey(track.id)
            .setMediaMetadata(metadata.build()).build()
    }

    private fun uri(art: Art?): Uri? = art?.let { pictureOf(context, it) }

    /** How the lists under an item are shown: what opens as tiles or rows, what plays always as rows. */
    private fun style(tiles: Boolean) = Bundle().apply {
        putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
            if (tiles) MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM else MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
        putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
    }

    private fun type(id: String, plays: Boolean): Int = when (Section.ofMediaId(id)) {
        Section.QURAN -> if (plays) MediaMetadata.MEDIA_TYPE_AUDIO_BOOK_CHAPTER else MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
        Section.PODCAST -> if (plays) MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE else MediaMetadata.MEDIA_TYPE_PODCAST
        Section.ADAB -> if (plays) MediaMetadata.MEDIA_TYPE_AUDIO_BOOK_CHAPTER else MediaMetadata.MEDIA_TYPE_AUDIO_BOOK
        Section.RADIO -> if (plays) MediaMetadata.MEDIA_TYPE_RADIO_STATION else MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS
        null -> MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
    }

    companion object {
        /** The address of [art]'s picture, for whoever may read it (see [SignProvider]). */
        fun pictureOf(context: Context, art: Art): Uri = when (art) {
            is Art.Web -> Covers.uri(context, art)
            is Art.Photo -> SignProvider.uri(art)
            is Art.Plate -> SignProvider.uri(art)
        }

        /** What was asked for in words: "play the Cave on Darb". */
        fun spoken(item: MediaItem): String? = item.requestMetadata.searchQuery
            ?: item.requestMetadata.extras?.let { it.getString(MediaStore.EXTRA_MEDIA_TITLE) ?: it.getString(MediaStore.EXTRA_MEDIA_ARTIST) }
    }
}
