# قابلية التوسّع لـ Apple CarPlay — تطبيق «أدب»

صُمّم ملف البيانات `app/src/main/assets/catalog.json` بمخطط موحّد ومستقل عن المنصة (`schemaVersion: "1.0"`) ليعمل مباشرة في تطبيق iOS / CarPlay مستقبلاً دون إعادة فهرسة المحتوى:

1. **مشاركة الفهرس (`catalog.json`)**: يُقرأ نفس القسم `audios` في Swift عبر `Codable` وتُبنى شجرة التصفح داخل `CPInterfaceController` باستخدام `CPListTemplate`:
   - `قول على قول – حسن الكرمي (78 حلقة)` (`seriesId == "qawl_ala_qawl"`)
   - `قول على قول – مختارات إذاعية (18 حلقة)` (`seriesId == "qawl_ala_qawl_extra"`)
   - `متعة الحديث – قول على قول (4 حلقات)` (`seriesId == "qawl_mutaat_alhadith"`)
2. **التشغيل والتحكم**: يُربط `AVPlayer` مع `MPRemoteCommandCenter` و`MPNowPlayingInfoCenter` لعرض عنوان الحلقة واسم المؤلف والمدة داخل `CPNowPlayingTemplate`.
3. **متطلبات Apple CarPlay**:
   - حساب **Apple Developer Program** فعّال ($99/سنة).
   - تقديم طلب صلاحية (Entitlement) من نوع `com.apple.developer.carplay-audio` والموافقة عليه قبل التوقيع.
4. **ملاحظة الصيغ**: جميع الصوتيات في `catalog.json` بصيغة **MP3** المتوافقة أصلياً مع `AVPlayer` وCarPlay. أما في المرئيات على iOS مستقبلاً، فالحلقتان `137.mkv` و`149.mkv` في *كرسي المتنبي* تتطلبان مشغلاً يدعم MKV (مثل `MobileVLCKit`) أو تحويلهما إلى MP4.
