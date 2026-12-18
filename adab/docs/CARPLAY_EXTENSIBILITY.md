# Apple CarPlay Extensibility — Adab Catalog Schema v2.0

تستخدم نسخة أندرويد وتخطيط نسخة iOS / CarPlay المستقبلية ملف `catalog.json` موحّداً (`schemaVersion: "2.0"`):

- **الصوتيات (`audios`)**: روابط مباشرة بصيغتي `mp3` و`m4a` مصنّفة حسب `seriesId` و`category` (`adab` / `history`)، متوافقة مع `CPListTemplate` و`AVPlayer` في CarPlay.
- **الكتب (`books`)**: روابط PDF أصلية لقراءة الهاتف/iPad عبر `PDFKit`.
- **خلاصات البودكاست (`podcastFeeds`)**: 17 خلاصة RSS مفتوحة لتحديث الحلقات مستقبلاً.
- لا يحتوي المخطط على ملفات فيديو أو `mkv` (أُزيل قسم المرئيات بالكامل ابتداءً من v1.6.0).
