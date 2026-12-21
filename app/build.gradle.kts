import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

// google-services.json comes from the Firebase console. Until it is added, the app still builds
// (CI stays green) but cannot reach Firebase; the sign-in screen then says so.
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

// Release signing comes from environment variables (GitHub secrets in CI) or from a local
// keystore.properties file that is git-ignored. The keystore itself never enters the repository.
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun signingValue(key: String): String? = System.getenv(key) ?: keystoreProps.getProperty(key)

android {
    namespace = "fr.familia.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "fr.familia.app"
        minSdk = 26
        targetSdk = 35
        // The workflow « APK de publication » numbers each release by itself (docs/mise-a-jour.md):
        // versionCode is the number of commits on main, so it always goes up. versionName is the
        // milestone of the file VERSION (« 1.0 ») and the number of commits since it changed
        // (« 1.0.3 »), computed by the workflow. Change VERSION only to mark a milestone.
        val releaseCode = (findProperty("familiaVersionCode") as String?)?.toInt()
        versionCode = releaseCode ?: 1
        versionName = (findProperty("familiaVersionName") as String?)
            ?: "${rootProject.file("VERSION").readText().trim()}.0-dev"
        // The Drive folder where the main admin puts each new APK (DEV-6). It is in the invitation
        // and behind the "Mettre à jour" button. It comes from the GitHub secret FAMILIA_DOWNLOAD_URL
        // (or keystore.properties), so the public repository does not show it. Empty otherwise: the
        // workflow « APK de publication » refuses to build without it.
        val downloadUrl = signingValue("FAMILIA_DOWNLOAD_URL").orEmpty().trim()
        buildConfigField("String", "DOWNLOAD_URL", "\"${downloadUrl.replace("\"", "")}\"")
        // The public token (pk.) of the street map (PRODUIT-147). Only « APK de publication » has it,
        // from the GitHub secret MAPBOX_PUBLIC_TOKEN (or keystore.properties): never in the repository,
        // never in the test APKs, which are public artifacts. Empty: the drawn map stays.
        val mapToken = signingValue("MAPBOX_PUBLIC_TOKEN").orEmpty().trim()
        buildConfigField("String", "MAPBOX_PUBLIC_TOKEN", "\"${mapToken.replace("\"", "")}\"")
    }

    signingConfigs {
        // Two stable keys: the release key signs only the APKs given to the family; the test key
        // signs CI test builds, so a test APK can never replace the family's installed app.
        create("release") {
            signingValue("FAMILIA_KEYSTORE_PATH")?.let { path ->
                storeFile = file(path)
                storePassword = signingValue("FAMILIA_KEYSTORE_PASSWORD")
                keyAlias = signingValue("FAMILIA_KEY_ALIAS")
                keyPassword = signingValue("FAMILIA_KEY_PASSWORD")
            }
        }
        create("test") {
            signingValue("FAMILIA_TEST_KEYSTORE_PATH")?.let { path ->
                storeFile = file(path)
                storePassword = signingValue("FAMILIA_TEST_KEYSTORE_PASSWORD")
                keyAlias = signingValue("FAMILIA_TEST_KEY_ALIAS")
                keyPassword = signingValue("FAMILIA_TEST_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        // Without the test key (e.g. on a fresh machine) debug builds fall back to the local debug key.
        debug {
            applicationIdSuffix = ".test"
            if (signingValue("FAMILIA_TEST_KEYSTORE_PATH") != null) signingConfig = signingConfigs.getByName("test")
        }
        // R8 and the resource shrinker (audit du 22/11, APK de 31 Mo): unused code, icons and
        // resources leave the APK. Names are kept (-dontobfuscate in proguard-rules.pro), so the
        // crash reports stay readable and nothing that reads a class name breaks.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // The globe brings native code for every processor: the family's phones are 64 and 32 bits ARM.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingValue("FAMILIA_KEYSTORE_PATH") != null) signingConfig = signingConfigs.getByName("release")
        }
        // « Familia Test » (06/12): the release build, same speed and same R8, installed next to the
        // family's app. It takes the id and the test key of the debug APKs (fr.familia.app.test), so it
        // can never replace Familia, and it is named « Familia Test » on the phone (src/essai). Built
        // only by the workflow « APK de test »: no Drive link, so it never offers « Mettre à jour », and
        // nothing is announced to the family. Same Firebase project as Familia (DEV-1).
        create("essai") {
            initWith(getByName("release"))
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test"
            matchingFallbacks += listOf("release")
            signingConfig = if (signingValue("FAMILIA_TEST_KEYSTORE_PATH") != null) {
                signingConfigs.getByName("test")
            } else {
                null
            }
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
    testOptions {
        // Robolectric renders Compose screens on the JVM for the screenshot tests.
        unitTests.isIncludeAndroidResources = true
    }
    // The native code is compressed in the APK (récit 160, 20/12): the face model of the grimaces
    // brings 14 MB of native code for the two processors, 6 MB once compressed. Android unpacks it
    // at install, so the APK the family downloads stays small (the Mapbox globe shrinks the same way).
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
    lint {
        warningsAsErrors = false
        abortOnError = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.functions)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.storage)
    implementation(libs.coil.compose)
    // Secousse de l'Accueil (récit 159 ter): the Lottie animations of res/raw.
    implementation(libs.lottie.compose)
    // The real blur behind the glass cards of the photo themes, Android 12 and newer (récit 113, A5).
    implementation(libs.haze)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.androidx.exifinterface)
    // The films of the albums (récit 16), made on the phone from their photos.
    implementation(libs.media3.transformer)
    implementation(libs.media3.effect)
    implementation(libs.media3.common)
    // The videos (récit 120): played on a touch, in a sheet of the whole screen, one at a time.
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
    // The videos already seen are kept on the phone, 200 Mo (lot « appli plus rapide »).
    implementation(libs.media3.datasource)
    implementation(libs.media3.database)
    // A video is sent in the background, again from where it stopped after a cut (récit 120).
    implementation(libs.androidx.work.runtime)
    // The grimaces on the photos (récit 160): faces found on the phone, offline. The model is built
    // into the APK (not the Google Play services version), so it works on every phone of the family.
    implementation(libs.mlkit.face.detection)
    // Lancer une photo au téléphone d'à côté (PRODUIT-10): Nearby Connections, Bluetooth and Wi-Fi,
    // offline, free, without key. Only the path of a photo passes between two phones of the family.
    implementation(libs.play.services.nearby)
    // The globe of the trip (récit 94, essai du SDK): the map view of Mapbox, its public token in the release build only.
    implementation("com.mapbox.maps:android:11.35.2")
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// The Android images that Robolectric runs the tests on (one big jar per Android version, about
// 140 MB each). By itself, Robolectric downloads them from Maven Central at every CI run, outside
// of Gradle and of its cache, and Maven Central often answers « 429 Too Many Requests » to the
// shared GitHub machines (CI of #545, 24/11). On the CI they now come through Gradle instead:
// from the Google mirror first, retried on failure, and kept in the Gradle cache of main.
// One line per Android version Robolectric opens: @Config(sdk = [30]), [31, 34], and 35, the
// newest one, which Robolectric always reads too (CI of #552). A test on another version fails on
// the CI with « Path is not a file: …/android-all-instrumented-… »: add its line here. The versions
// come from DefaultSdkProvider of Robolectric (libs.versions.toml), to update with it.
// One configuration per version: in a single one, Gradle would keep only the highest version.
val robolectricAndroidAll = listOf(
    "11-robolectric-6757853-i7", // Android 11, sdk 30
    "12-robolectric-7732740-i7", // Android 12, sdk 31
    "14-robolectric-10818077-i7", // Android 14, sdk 34
    "15-robolectric-12650502-i7", // Android 15, sdk 35
).map { version ->
    configurations.create("robolectricAndroidAll$version".replace(Regex("[^A-Za-z0-9]"), "")) {
        isTransitive = false
        dependencies.add(project.dependencies.create("org.robolectric:android-all-instrumented:$version"))
    }
}
val robolectricJarsDir = layout.buildDirectory.dir("robolectric-android-all")
val copyRobolectricJars by tasks.registering(Sync::class) {
    from(robolectricAndroidAll)
    into(robolectricJarsDir)
}

// A failing test prints its message in the CI log (which screen, which button), not only its line:
// the reports of the CI cannot be downloaded from here.
tasks.withType<Test>().configureEach {
    // Gradle gives a test JVM 512 MB by default: with ~2,300 tests and Robolectric screenshots in one
    // JVM, the last screenshot classes ran out of memory (« Java heap space », 03-04/12).
    maxHeapSize = "2g"
    // Two test JVMs side by side, each with half the classes (04/12): in one JVM, the tests took
    // 21 minutes and the « Unit tests and screenshots » job neared its 30. The CI machine has 4 cores
    // and 16 GB, enough for two JVMs of 2 GB next to Gradle and the Kotlin daemon.
    maxParallelForks = 2
    testLogging {
        exceptionFormat = TestExceptionFormat.FULL
        showStackTraces = false
    }
    // On a computer, Robolectric keeps downloading by itself (once, into ~/.m2), but from the
    // Google mirror. On the CI, it reads only the jars fetched by Gradle above.
    systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
    if (System.getenv("CI") == "true") {
        dependsOn(copyRobolectricJars)
        systemProperty("robolectric.offline", "true")
        systemProperty("robolectric.dependency.dir", robolectricJarsDir.get().asFile.absolutePath)
    }
}
