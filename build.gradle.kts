plugins {
    id("com.android.application") version "8.11.1" apply false
    id("org.jetbrains.kotlin.android") version "2.2.0" apply false
    // مترجم Compose بقى جزء من Kotlin نفسه، ولازم نفس الإصدار
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.0" apply false
    // KSP لازم يطابق إصدار Kotlin (2.2.0)
    id("com.google.devtools.ksp") version "2.2.0-2.0.2" apply false
}
