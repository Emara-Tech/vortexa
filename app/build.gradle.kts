import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// بيانات التوقيع بتتقري من keystore.properties (مش بيترفع على Git).
// لو الملف مش موجود البناء بيقف، عشان مايطلعش APK بمفتاح تاني مايتثبتش فوق النسخة القديمة.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (!f.exists()) {
        throw GradleException(
            "keystore.properties مش موجود في فولدر المشروع. " +
                "انسخ keystore.properties.example باسم keystore.properties واكتب فيه بيانات التوقيع."
        )
    }
    f.inputStream().use { load(it) }
}

fun signingValue(key: String): String =
    keystoreProps.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: throw GradleException("القيمة '$key' ناقصة في keystore.properties")

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.nazzilha.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nazzilha.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 9
        versionName = "1.6.1"

        // الريبو العام اللي التطبيق بيدوّر فيه على تحديثات (GitHub Releases)
        buildConfigField("String", "UPDATE_REPO", "\"Emara-Tech/vortexa\"")
    }

    // APK منفصل لكل نوع معالج عشان الحجم يبقى أصغر
    // arm64-v8a = معظم الموبايلات الحديثة
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    // مفتاح توقيع ثابت: عشان كل نسخة جديدة تتثبت فوق القديمة من غير ما تمسحها
    signingConfigs {
        create("app") {
            storeFile = rootProject.file(signingValue("storeFile"))
            storePassword = signingValue("storePassword")
            keyAlias = signingValue("keyAlias")
            keyPassword = signingValue("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("app")
        }
        debug {
            signingConfig = signingConfigs.getByName("app")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // مكتبة yt-dlp محتاجة الـ native libs تتفك على الموبايل
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

// مخطط قاعدة البيانات بيتحفظ مع الكود، عشان أي تعديل بعدين يتعمله migration صح ومن غير فقد بيانات
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val ytdl = "0.18.1"
    implementation("io.github.junkfood02.youtubedl-android:library:$ytdl")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:$ytdl")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("io.coil-kt:coil-compose:2.7.0")

    // الواجهة: Jetpack Compose + Material 3 (الإصدارات متظبطة من الـ BOM)
    val composeBom = platform("androidx.compose:compose-bom:2025.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")

    // قاعدة البيانات المحلية (سجل التحميلات) والإعدادات
    val room = "2.7.2"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")
    implementation("androidx.datastore:datastore-preferences:1.1.7")

    // التحميل في الخلفية
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    testImplementation("junit:junit:4.13.2")
    // تنفيذ حقيقي لـ org.json في اختبارات الـ JVM (أندرويد بيوفّرها على الموبايل بس)
    testImplementation("org.json:json:20240303")
}
