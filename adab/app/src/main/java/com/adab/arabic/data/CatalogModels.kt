package com.adab.arabic.data

import kotlinx.serialization.Serializable

@Serializable
data class AdabCatalog(
    val schemaVersion: String = "1.0",
    val appName: String = "أدب",
    val packageId: String = "com.adab.arabic",
    val generatedAt: String = "",
    val carPlayCompatible: Boolean = true,
    val androidAutoCompatible: Boolean = true,
    val videos: List<VideoItem> = emptyList(),
    val audios: List<AudioItem> = emptyList(),
    val books: List<BookItem> = emptyList(),
    val externalShows: List<ExternalShowItem> = emptyList()
)

@Serializable
data class VideoItem(
    val id: String,
    val seriesId: String,
    val seriesTitle: String,
    val author: String,
    val title: String,
    val url: String,
    val format: String = "mp4",
    val durationSec: Int = 0,
    val sizeBytes: Long = 0L,
    val resolution: String = ""
)

@Serializable
data class AudioItem(
    val id: String,
    val seriesId: String,
    val seriesTitle: String,
    val author: String,
    val title: String,
    val url: String,
    val format: String = "mp3",
    val durationSec: Int = 0,
    val sizeBytes: Long = 0L,
    val category: String = "adab"
)

@Serializable
data class BookItem(
    val id: String,
    val seriesId: String,
    val seriesTitle: String,
    val author: String,
    val title: String,
    val url: String,
    val sizeBytes: Long = 0L,
    val category: String = "adab"
)

@Serializable
data class ExternalShowItem(
    val seriesId: String,
    val title: String,
    val hosts: String = "",
    val hasOpenRss: Boolean = false,
    val note: String = "",
    val links: List<String> = emptyList(),
    val category: String = "adab"
)
