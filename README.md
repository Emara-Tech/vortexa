# Vortexa

تطبيق أندرويد لتحميل الفيديو والصوت من يوتيوب وتيك توك وإنستجرام وفيسبوك ومواقع تانية كتير، مبني على [yt-dlp](https://github.com/yt-dlp/yt-dlp).

An Android video & audio downloader built on yt-dlp, with a Jetpack Compose "liquid glass" UI, Arabic and English.

## المميزات
- الجودات الحقيقية المتاحة لكل فيديو بس، أو صوت MP3.
- "مشاركة" من أي تطبيق ← قايمة صغيرة تختار منها الجودة والتحميل يكمّل في الخلفية.
- قايمة تحميلات (1–3 في نفس الوقت)، إيقاف واستكمال، وإعادة المحاولة لوحدها لو النت قطع.
- إشعارات بالتقدّم وزراير تحكم.
- عربي وإنجليزي، وضع داكن وفاتح.
- محرك التحميل بيتحدّث لوحده، والتطبيق نفسه بيتحدّث من صفحة الإصدارات هنا.

## التثبيت
نزّل آخر إصدار من [Releases](../../releases/latest):
- `arm64-v8a` لأغلب الموبايلات الحديثة.
- `armeabi-v7a` للموبايلات القديمة.

## إصدار جديد (للمطوّر)
1. غيّر `versionCode` و`versionName` في `app/build.gradle.kts` واكتب التغييرات في `CHANGELOG.md`.
2. اعمل tag بنفس الإصدار: `git tag v1.7.0 && git push origin v1.7.0`.
3. GitHub Actions بيبني APK موقّع وبيعمل Release، والتطبيق بيلاقيه كتحديث.

محتاج secrets في الريبو: `KEYSTORE_BASE64` و`KEYSTORE_PASSWORD` (نفس مفتاح التوقيع دايمًا).

## الرخصة
بيستخدم [youtubedl-android](https://github.com/yausername/youtubedl-android) (GPL-3.0) و yt-dlp و FFmpeg.
حمّل بس المحتوى اللي من حقك تحفظه.
