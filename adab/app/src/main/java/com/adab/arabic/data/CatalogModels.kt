package com.adab.arabic.data

import kotlinx.serialization.Serializable

@Serializable
data class AdabCatalog(
    val schemaVersion: String = "2.0",
    val appName: String = "أدب",
    val packageId: String = "com.adab.arabic",
    val generatedAt: String = "",
    val carPlayCompatible: Boolean = true,
    val androidAutoCompatible: Boolean = true,
    val audios: List<AudioItem> = emptyList(),
    val books: List<BookItem> = emptyList()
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

data class IndexedCatalog(
    val raw: AdabCatalog,
    val audioById: Map<String, AudioItem>,
    val adabAudios: List<AudioItem>,
    val historyAudios: List<AudioItem>,
    val adabAudioBySeries: Map<String, List<AudioItem>>,
    val historyAudioBySeries: Map<String, List<AudioItem>>,
    val podcastSeries: List<Pair<String, List<AudioItem>>>,
    val heritageSeries: List<Pair<String, List<AudioItem>>>,
    val historySeries: List<Pair<String, List<AudioItem>>>,
    val adabBooks: List<BookItem>,
    val historyBooks: List<BookItem>,
    val adabBookBySeries: Map<String, List<BookItem>>,
    val historyBookBySeries: Map<String, List<BookItem>>,
    /** مفاتيح بحث موحّدة مسبقًا (العنوان + السلسلة + المؤلف) لتجنّب تطبيعها مع كل حرف يُكتب. */
    val audioSearchKey: Map<String, String> = emptyMap(),
    val bookSearchKey: Map<String, String> = emptyMap()
)
