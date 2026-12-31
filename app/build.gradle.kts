import java.nio.file.Files
import java.security.MessageDigest
import org.gradle.api.JavaVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

apply(plugin = "io.github.takahirom.roborazzi")

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Optional, explicitly cleared local artifact. Default and release builds stay weight-free.
val approvedModelFile = providers.gradleProperty("lpiApprovedModel").orNull?.let { file(it) }
val modelDistributionNotice = providers.gradleProperty("lpiPublicModelNotice").orNull?.let { file(it) }
// LICENSE_DECISION is PENDING. Reject optional staging before any model input is read.
val modelRightsReviewed = false
check(modelRightsReviewed || (approvedModelFile == null && modelDistributionNotice == null)) {
    "Model staging blocked: model/data rights not reviewed; no approved model with public notice supplied"
}
val debugModelAssets = layout.buildDirectory.dir("generated/lpi-model/debugAssets")
val pinnedModelSha256 = "548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd"

val stageApprovedDebugModel = tasks.register("stageApprovedDebugModel") {
    inputs.property("pinnedSha256", pinnedModelSha256)
    inputs.property("modelRightsReviewed", modelRightsReviewed)
    approvedModelFile?.let { inputs.file(it) }
    modelDistributionNotice?.let { inputs.file(it) }
    outputs.dir(debugModelAssets)
    doLast {
        val target = debugModelAssets.get().asFile.resolve("lpi-model")
        val binary = target.resolve("iran-640.onnx")
        val notice = target.resolve("NOTICE.txt")
        if (approvedModelFile == null && modelDistributionNotice == null) {
            Files.deleteIfExists(binary.toPath())
            Files.deleteIfExists(notice.toPath())
            return@doLast
        }
        checkNotNull(approvedModelFile) { "Supply the approved model together with a public notice." }
        checkNotNull(modelDistributionNotice) { "Supply the documented public model distribution notice." }
        val text = modelDistributionNotice.inputStream().use { it.readNBytes(65_537) }
        check(text.size in 1..65_536) { "Invalid public distribution notice size." }
        val documentation = text.toString(Charsets.UTF_8)
        check(documentation.lineSequence().any { it.trim() == "sha256=$pinnedModelSha256" })
        fun documented(key: String) = documentation.lineSequence().any {
            it.startsWith("$key=") && it.substringAfter('=').isNotBlank()
        }
        check(documented("weights-rights-reference") && documented("dataset-rights-reference")) {
            "The public notice must reference documented weight and training/evaluation-data rights."
        }
        val bytes = approvedModelFile.inputStream().use { it.readNBytes(16_000_001) }
        check(bytes.size in 1..16_000_000) { "Model is empty or exceeds the size limit." }
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        check(digest == pinnedModelSha256) { "Model SHA-256 does not match the approved app pin." }
        check(target.isDirectory || target.mkdirs()) { "Could not create debug model asset directory." }
        binary.writeBytes(bytes)
        notice.writeBytes(text)
    }
}
// These tasks consume the same generated asset directory. Lint must not race the staging task.
tasks.matching {
    it.name in setOf("mergeDebugAssets", "generateDebugLintReportModel", "lintAnalyzeDebug")
}.configureEach { dependsOn(stageApprovedDebugModel) }

android {
    namespace = "com.example.iranplatereader"
    sourceSets.getByName("debug").assets.srcDir(debugModelAssets.get().asFile)
    sourceSets.getByName("androidTest").assets.srcDir(project(":core:database").file("schemas"))
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.example.iranplatereader"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "DEMO", "true")
        }
        release {
            buildConfigField("boolean", "DEMO", "false")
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        abortOnError = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:ocr"))
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
    implementation(project(":core:model"))
    implementation(project(":core:database"))
    implementation(project(":core:export"))
    implementation(project(":core:pipeline"))
    implementation(project(":feature:review"))
    implementation("androidx.room:room-ktx:2.8.5")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    testImplementation(libs.junit)
    testImplementation("io.github.takahirom.roborazzi:roborazzi:${libs.versions.roborazzi.get()}")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:${libs.versions.roborazzi.get()}")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-junit-rule:${libs.versions.roborazzi.get()}")
    testImplementation("org.robolectric:robolectric:${libs.versions.robolectric.get()}")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
