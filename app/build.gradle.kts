import javax.inject.Inject
import org.gradle.process.ExecOperations

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.baselineprofile)
}

/** Capiqlo Lab's repository, when it's checked out next to this one (see sourceSets below). */
val lab: File = rootProject.file("../capiqlo-lab")
// -PnoLab leaves it out, to try a debug or profile build with only what a release has.
val hasLab = lab.resolve("src/java").isDirectory && !providers.gradleProperty("noLab").isPresent

/**
 * The release key stays outside the repository. Release builds are signed only when its password
 * is given, e.g. CAPIQLO_KEY_PASSWORD from the macOS Keychain; otherwise they come out unsigned.
 */
val releaseKeyPassword: String? = providers.environmentVariable("CAPIQLO_KEY_PASSWORD").orNull
val releaseKeyStore: File = providers.environmentVariable("CAPIQLO_KEYSTORE").orNull?.let(::File)
    ?: File(System.getProperty("user.home"), ".capiqlo-signing/capiqlo-release.jks")

android {
    namespace = "com.capiqlo.gallery"
    compileSdk = 37

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        applicationId = "com.capiqlo.gallery"
        // Android 11: All files access (hidden folders) and MediaStore trash.
        minSdk = 30
        targetSdk = 37
        versionCode = 17
        versionName = "0.6.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        if (releaseKeyPassword != null) {
            create("release") {
                storeFile = releaseKeyStore
                storePassword = releaseKeyPassword
                keyAlias = "capiqlo"
                keyPassword = releaseKeyPassword
            }
        }
    }

    packaging {
        jniLibs { excludes += listOf("lib/x86/**", "lib/x86_64/**") }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
            // With the Lab: arm64 only, or its native runtimes add ~150 MB.
            if (hasLab) ndk { abiFilters += "arm64-v8a" }
        }
        // Release-optimized (R8, not debuggable) but debug-signed, for judging smoothness on the
        // phone: Compose debug builds run several times slower. Same app id as debug, so it
        // installs over it and keeps granted permissions.
        create("profile") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
            matchingFallbacks += listOf("release")
            if (hasLab) {
                proguardFiles(lab.resolve("lab-rules.pro"))
                ndk { abiFilters += "arm64-v8a" }
            }
        }
        // Profile without R8: not debuggable (debug builds run Compose several times slower), same
        // app id and baseline profile, so it feels like profile on the phone, but builds in well
        // under a minute instead of five (R8 is most of a profile build). For day-to-day checks;
        // smoothness measurements and the tester still use profile.
        create("dev") {
            initWith(getByName("profile"))
            isMinifyEnabled = false
            isShrinkResources = false
            matchingFallbacks += listOf("profile", "release")
        }
    }

    // Capiqlo Lab (model head-to-heads and speed tests) lives in its own repository. Checked out
    // next to this one as ../capiqlo-lab, it's built into debug and profile builds; never release.
    if (hasLab) {
        sourceSets {
            getByName("debug").kotlin.directories.add(lab.resolve("src/java").path)
            getByName("profile").kotlin.directories.add(lab.resolve("src/java").path)
            getByName("dev").kotlin.directories.add(lab.resolve("src/java").path)
            getByName("debug").manifest.srcFile(lab.resolve("manifests/debug/AndroidManifest.xml"))
            getByName("profile").manifest.srcFile(lab.resolve("manifests/profile/AndroidManifest.xml"))
            getByName("dev").manifest.srcFile(lab.resolve("manifests/profile/AndroidManifest.xml"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Local tests run on Robolectric where they need Android (Uri, preferences, SQLite, strings).
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric reaches into the JDK's file descriptor internals, which newer JDKs lock away.
        unitTests.all { it.jvmArgs("--add-exports=java.base/jdk.internal.access=ALL-UNNAMED", "--add-opens=java.base/java.io=ALL-UNNAMED") }
    }

    buildFeatures {
        compose = true
    }

    // Per-app language (Android 13+, Settings → Apps → Capiqlo → Language): the list of languages is
    // generated from the translated res/values-xx folders; res/resources.properties says the
    // default strings are English.
    androidResources {
        generateLocaleConfig = true
    }
}

// Robolectric's Android 16 runtime needs Java 21+, while builds run on whatever JAVA_HOME is
// (JDK 17 on the owner's Mac). Unit tests alone run on JDK 27, found among installed JDKs.
tasks.withType<Test>().configureEach {
    javaLauncher.set(
        project.extensions.getByType<JavaToolchainService>().launcherFor {
            languageVersion.set(JavaLanguageVersion.of(27))
        },
    )
}

// Dev builds skip the release lint check (two of their three minutes on the build server); the
// profile, release and test builds still run it.
tasks.matching { it.name.startsWith("lintVital") && it.name.contains("Dev") }.configureEach { enabled = false }

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("app/compose-stability.conf"))
}

// Generated by `./gradlew :app:generateBaselineProfile` with the phone connected. Merged into
// src/main so every variant (release and profile) ships it.
baselineProfile {
    mergeIntoMain = true
}

// Native libraries are unpacked onto the phone: Qualcomm's NPU runtime is loaded from the app's
// library folder, not from inside the APK. Only the Lab compiles models on the phone; everything
// else uses models compiled ahead of time (capiqlo-npu-build), so the 85 MB compiler stays out, and
// so do the Snapdragon 888's (v68) and older DSPs' libraries, which those models can't run on.
/**
 * rclone for Capiqlo Backup's servers (WebDAV, S3, SFTP, SMB): `app/rclone` (Go, rclone as a
 * dependency, only those backends) built per ABI with the NDK's clang into `librclone.so`. Needs
 * Go ([goBinary]); without it, builds other than release go on without rclone (Rclone.available
 * is false and Backup offers only folders).
 */
abstract class BuildRclone @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val source: DirectoryProperty
    @get:Internal abstract val sdk: DirectoryProperty
    @get:Input abstract val required: Property<Boolean>
    @get:OutputDirectory abstract val outDir: DirectoryProperty

    private fun goBinary(): String? {
        val home = System.getProperty("user.home")
        val onPath = System.getenv("PATH").orEmpty().split(File.pathSeparator).map { "$it/go" }
        // An older Go fetches the version go.mod asks for by itself (GOTOOLCHAIN=auto).
        return (listOfNotNull(System.getenv("CAPIQLO_GO"), "$home/rclone-build/go/bin/go", "/opt/homebrew/bin/go", "/usr/local/go/bin/go") + onPath)
            .firstOrNull { File(it).canExecute() }
    }

    @TaskAction
    fun build() {
        val out = outDir.get().asFile.apply { deleteRecursively(); mkdirs() }
        val go = goBinary()
        val ndk = sdk.get().asFile.resolve("ndk").listFiles().orEmpty()
            .filter { it.resolve("toolchains/llvm/prebuilt").isDirectory }.maxByOrNull { it.name }
        val bin = ndk?.resolve("toolchains/llvm/prebuilt")?.listFiles()?.firstOrNull()?.resolve("bin")
        if (go == null || bin == null) {
            val why = if (go == null) "Go isn't installed" else "no NDK in ${sdk.get().asFile}"
            if (required.get()) throw GradleException("rclone can't be built: $why")
            logger.warn("Capiqlo: building without rclone ($why); Backup will offer folders only.")
            return
        }
        for ((abi, target) in mapOf("arm64-v8a" to ("arm64" to "aarch64-linux-android30"), "armeabi-v7a" to ("arm" to "armv7a-linux-androideabi30"))) {
            exec.exec {
                workingDir = source.get().asFile
                environment("CGO_ENABLED", "1")
                environment("GOOS", "android")
                environment("GOARCH", target.first)
                environment("CC", bin.resolve("${target.second}-clang").path)
                environment("GOFLAGS", "-trimpath -mod=readonly")
                commandLine(go, "build", "-buildmode=c-shared", "-ldflags=-s -w -buildid= -extldflags=-Wl,-z,max-page-size=16384",
                    "-o", out.resolve("$abi/librclone.so").path, ".")
            }
            out.resolve("$abi/librclone.h").delete()
        }
    }
}

val buildRclone = tasks.register<BuildRclone>("buildRclone") {
    source.set(layout.projectDirectory.dir("rclone"))
    sdk.set(androidComponents.sdkComponents.sdkDirectory)
    // Optional: when Go is unavailable the APK still builds and folder backup remains
    // available; server backup needs librclone. Set -Pincluderclone to make it mandatory.
    required.set(providers.gradleProperty("includerclone").isPresent)
    outDir.set(layout.buildDirectory.dir("rclone/jniLibs"))
}

androidComponents {
    onVariants { variant ->
        variant.packaging.jniLibs.useLegacyPackaging.set(true)
        variant.sources.jniLibs?.addGeneratedSourceDirectory(buildRclone, BuildRclone::outDir)
    }
}

dependencies {
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    // Android's org.json is a stub in local tests; the real one stands in.
    testImplementation(libs.org.json)
    testImplementation(libs.robolectric)
    // Draws Capiqlo's components in each style off the phone (StyleRenderTest).
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))
    implementation(libs.androidx.core.ktx)
    // Argon2id for the Hidden vault's recovery file (MIT-style Bouncy Castle licence).
    implementation(libs.bouncycastle.prov)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.print)
    // Model downloads on Android 11–13 (14+ uses a user-initiated job instead).
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    // Material colour schemes from a chosen colour (MaterialKolor, MIT).
    implementation(libs.material.kolor)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.coil.svg)
    implementation(libs.coil.gif)
    implementation(libs.avif.coder.coil)
    // JPEG XL, which no Android version decodes itself (bundled libjxl).
    implementation(libs.jxl.coder.coil)

    // Zoomable, subsampled photos — saket/telephoto, Apache 2.0.
    implementation(libs.telephoto.zoomable.image.coil3)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui.compose)
    // Exports from the video editor: trim, mute and turn, re-encoding only when it has to.
    implementation(libs.media3.transformer)

    // Liquid glass — Kyant0/backdrop, Apache 2.0.
    implementation(libs.backdrop)
    implementation(libs.maplibre.android)

    // No external AI/ONNX/LiteRT/QNN runtime ships in this build. The few shared shapes in
    // com.capiqlo.gallery.ai are local pure-Kotlin types (see LocalAiTypes.kt/Cutout.kt).

}
