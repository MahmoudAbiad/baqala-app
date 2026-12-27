plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "me.abiad.baqala"
    compileSdk = 35

    defaultConfig {
        applicationId = "me.abiad.baqala"
        minSdk = 24
        targetSdk = 35
        // رقم النسخة يأتي من CI حتى كل بناء أحدث من سابقه
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("VERSION_NAME") ?: "1.0.0"
        // عنوان الـ backend — قابل للتغيير من البيئة وقت البناء بلا لمس الكود
        val apiBase = System.getenv("API_BASE_URL") ?: "https://baqala-api.abiad.me"
        buildConfigField("String", "API_BASE_URL", "\"$apiBase\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // v1: توقيع debug للتجربة فقط.
            // قبل الطباعة/التوزيع للزباين: أنشئ مفتاح توقيع ثابتاً وضعه في
            // GitHub Actions secrets (انظر README) حتى التحديثات تنثبّت فوق القديم.
            // لا تضع أي مفتاح توقيع داخل هذا المستودع العام أبداً.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    // تخزين محلي: Room مصدر الحقيقة (offline-first)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    // إعدادات وجلسة الإدارة
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    // كاش صور (ذاكرة + قرص)
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
}
