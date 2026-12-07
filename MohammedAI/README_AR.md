# MOHAMMED AI — العدسة الذكية لنظام Android

تطبيق عدسة ذكية متخصصة لتحليل محتوى الشاشة وإطارات الفيديو (بدون أي واجهة دردشة أو شات بوت).

## البنية والمجلدات
- `app/src/main/java/com/mohammedai/lens/capture/` — اختصار Quick Settings (`SmartLensTileService` باسم «لقطة ذكية»)، وخدمة الالتقاط الرسمية `MediaProjection` (`ScreenCaptureService` + `MediaProjectionPermissionActivity`).
- `app/src/main/java/com/mohammedai/lens/overlay/` — النافذة العائمة الرسمية `FloatingLensService` (`TYPE_APPLICATION_OVERLAY`) بحجم نصف الشاشة في المنتصف، قابلة للسحب والتكبير والتصغير وتحديد جزء (`CropZoomImageView`) وإعادة الالتقاط.
- `app/src/main/java/com/mohammedai/lens/ocr/` — محرك OCR (`OcrEngine`) واستخراج الروابط والتواريخ والكلمات المفتاحية (`EntityExtractor`) وقراءة صفحات PDF (`PdfReaderHelper`).
- `app/src/main/java/com/mohammedai/lens/vision/` — التعرف المحلي على العناصر (`ObjectDetectionEngine`).
- `app/src/main/java/com/mohammedai/lens/ai/` — منسق الذكاء الاصطناعي (`AiOrchestrator`) ومزود الخادم الآمن (`BackendAiProvider`).
- `app/src/main/java/com/mohammedai/lens/search/` — محرك البحث الحقيقي وترتيب المصادر (`WebSearchEngine` + `SourceRanker`).
- `app/src/main/java/com/mohammedai/lens/data/` — قاعدة بيانات Room المحلية (`LensDatabase`) وحفظ الصور (`ImageStorageManager`).
- `backend/` — خادم Node.js/Express آمن لحفظ مفاتيح `GEMINI_API_KEY` و`SERPER_API_KEY` خارج ملف APK.

## خطوات البناء والتثبيت
1. افتح مجلد `MohammedAI` في **Android Studio** (يدعم Gradle 8.7 وAGP 8.5.2 وJDK 17).
2. نفّذ **Sync Project with Gradle Files**.
3. لبناء نسخة التصحيح:
   `./gradlew assembleDebug`
   وستجد ملف APK في: `app/build/outputs/apk/debug/app-debug.apk`
4. لتشغيل الخادم الآمن (اختياري لتفعيل الرؤية السحابية والبحث الموسع):
   - ادخل لمجلد `backend`، انسخ `.env.example` إلى `.env` وأضف `GEMINI_API_KEY` (و`SERPER_API_KEY` اختياريًا).
   - شغّل `npm install && npm start`.
   - أدخل عنوان الخادم داخل التطبيق (للمحاكي: `http://10.0.2.2:8080` أو عنوان IP جهازك على الشبكة المحلية للهاتف الحقيقي).
5. افتح التطبيق، فعّل إذن **الظهور فوق التطبيقات**، واضغط **إضافة «لقطة ذكية» للوحة الاختصارات** ثم اسحبها بجانب Wi-Fi.
