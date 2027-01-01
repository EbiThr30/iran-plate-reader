import java.nio.file.Files
import java.security.MessageDigest
import org.gradle.api.DefaultTask
import org.gradle.api.JavaVersion
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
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
// Owner risk acceptance and authorization recorded 2026-12-31 (docs/LICENSE_DECISION.md).
// This opens the repository gate; it does not assert any upstream publisher license.
val modelRightsReviewed = true
check(modelRightsReviewed || (approvedModelFile == null && modelDistributionNotice == null)) {
    "Model staging requires the owner-reviewed rights record and a documented distribution notice"
}
// This existing validation route never generates model assets. Ordinarily the runtime model is
// user-selected and installed into private no-backup storage by LocalModel.install().
val validatedModelDir = layout.buildDirectory.dir("generated/lpi-model/validation")
val pinnedModelSha256 = "548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd"

// Local model binaries are ignored by Git. Fail closed if a checkout with
// private assets is accidentally used for publication, CI or a mixed build.
val ownerAssets = file("src/main/assets/models")
if (ownerAssets.list().orEmpty().isNotEmpty()) {
    val pins = mapOf(
        "plate_yolo_fallback.onnx" to "a6974fcb0a79755c270d50f1ebefd4d96d765c879a29051a19aac00dfda8b5af",
        "ocr_crnn.onnx" to "45f8c45f29eb1ee91f6274cb8d9c328da1a2050ea7d8596bae61f4a6b9f9fb1e",
    )
    check(modelRightsReviewed && approvedModelFile == null && modelDistributionNotice == null)
    check(listOf("GITHUB_ACTIONS", "GITLAB_CI", "JENKINS_URL", "TF_BUILD", "CIRCLECI").none {
        providers.environmentVariable(it).isPresent
    }) { "Private weights must stay out of hosted CI." }
    check(gradle.startParameter.taskNames in listOf(listOf(":app:assemblePelakTest"), listOf(":app:assembleDebug"))) {
        "Build a single local Pelak Test or debug APK. Use a weight-free checkout for other tasks."
    }
    check(ownerAssets.list()?.toSet() == pins.keys) { "Expected exactly two local models." }
    pins.forEach { (name, pin) ->
        val asset = ownerAssets.resolve(name)
        check(asset.isFile && !Files.isSymbolicLink(asset.toPath()) && asset.length() in 1L..16_000_000L)
        val actual = MessageDigest.getInstance("SHA-256").digest(asset.readBytes()).joinToString("") { "%02x".format(it) }
        check(actual == pin) { "Bundled asset digest mismatch." }
    }
}

// Separate, explicitly opted-in owner-only debug variant. Ordinary debug and release never
// see this generated directory, even if an earlier private build left local outputs behind.
val privateModelPath = providers.gradleProperty("lpiPrivateModel").orNull
// Preserve the established production/privateDebug ID. The optional sibling targets
// the existing Pelak Test ID, including old owner-installed test builds of that ID.
val privateModelBuildType = privateModelPath?.let {
    when (gradle.startParameter.taskNames) {
        listOf(":app:assemblePrivateDebug") -> "privateDebug"
        listOf(":app:assemblePrivatePelakTest") -> "privatePelakTest"
        else -> error("The private model is permitted only with :app:assemblePrivateDebug or :app:assemblePrivatePelakTest (one task).")
    }
}
val privateModelFile = privateModelPath?.let { path ->
    // Fail closed on CI and when invoking any generic, release, bundle or publishing task.
    val hostedEnvironmentMarkers = listOf(
        "CI", "GITHUB_ACTIONS", "GITHUB_RUN_ID", "GITLAB_CI", "JENKINS_URL",
        "TF_BUILD", "BUILD_BUILDID", "TEAMCITY_VERSION", "CIRCLECI", "CODEX_CI",
    )
    check(hostedEnvironmentMarkers.none { providers.environmentVariable(it).isPresent }) {
        "Private model packaging is permitted only on the owner's local computer."
    }
    check(modelRightsReviewed) { "Private model packaging requires the existing owner decision." }
    check(gradle.startParameter.projectProperties["lpiPrivateModel"] == path && path.isNotBlank()) {
        "Supply -PlpiPrivateModel explicitly on the command line; never save it in Gradle properties."
    }
    check(!gradle.startParameter.isBuildCacheEnabled && !gradle.startParameter.isConfigurationCacheRequested &&
        gradle.startParameter.isNoBuildScan) {
        "Private model packaging requires --no-build-cache --no-configuration-cache --no-scan."
    }
    check(approvedModelFile == null && modelDistributionNotice == null) {
        "Private model packaging and public model notice validation must be separate invocations."
    }
    val model = file(path).canonicalFile
    check(model.isFile && !model.toPath().startsWith(rootProject.projectDir.canonicalFile.toPath())) {
        "Select an existing local model file outside the repository checkout."
    }
    model
}

// Not cacheable; never normalize, re-export, fetch, or mutate the model. Validate the exact
// bounded byte snapshot, then write only that snapshot into a dedicated task-owned asset.
abstract class StagePrivateDebugModel : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val modelFile: RegularFileProperty

    @get:Input
    abstract val expectedSha256: Property<String>

    @get:OutputDirectory
    abstract val assetsDirectory: DirectoryProperty

    @TaskAction
    fun stage() {
        val output = assetsDirectory.get().asFile
        check(!output.exists() || output.deleteRecursively()) { "Could not clear previous private generated assets." }
        val bytes = modelFile.get().asFile.inputStream().use { it.readNBytes(16_000_001) }
        check(bytes.size in 1..16_000_000) { "Private model is empty or exceeds the size limit." }
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        check(digest == expectedSha256.get()) { "Private model SHA-256 does not match the pinned candidate." }
        val target = output.resolve("lpi-model/iran-640.onnx")
        check(target.parentFile.mkdirs()) { "Could not create the private generated assets directory." }
        target.writeBytes(bytes)
    }
}

val stagePrivateDebugModel = privateModelFile?.let { model ->
    val testPrivate = privateModelBuildType == "privatePelakTest"
    tasks.register<StagePrivateDebugModel>(if (testPrivate) "stagePrivatePelakTestModel" else "stagePrivateDebugModel") {
        modelFile.set(model)
        expectedSha256.set(pinnedModelSha256)
        assetsDirectory.set(layout.buildDirectory.dir(if (testPrivate)
            "generated/lpi-private-pelak-test-model/assets" else "generated/lpi-private-model/assets"))
        // Force a new digest check for every opt-in invocation, including after a prior failure.
        outputs.upToDateWhen { false }
    }
}

val validateApprovedModel = tasks.register("validateApprovedModel") {
    inputs.property("pinnedSha256", pinnedModelSha256)
    inputs.property("modelRightsReviewed", modelRightsReviewed)
    approvedModelFile?.let { inputs.file(it) }
    modelDistributionNotice?.let { inputs.file(it) }
    outputs.dir(validatedModelDir)
    doLast {
        val target = validatedModelDir.get().asFile.resolve("lpi-model")
        val report = target.resolve("validation.txt")
        if (approvedModelFile == null && modelDistributionNotice == null) {
            report.parentFile.mkdirs()
            report.writeText("No model staged or validated; default build remains weight-free.\n")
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
        target.mkdirs()
        report.writeText(
            "validated=true\nsha256=$digest\nsize=${bytes.size}\n" +
                "bundled=false\nuserProvided=true\n"
        )
    }
}
// Validation only. These tasks must never receive a model asset.
tasks.matching {
    it.name in setOf("mergeDebugAssets", "generateDebugLintReportModel", "lintAnalyzeDebug",
        "mergePelakTestAssets", "generatePelakTestLintReportModel", "lintAnalyzePelakTest")
}.configureEach { dependsOn(validateApprovedModel) }

android {
    namespace = "com.example.iranplatereader"
    sourceSets.getByName("androidTest").assets.srcDir(project(":core:database").file("schemas"))
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.example.iranplatereader"
        manifestPlaceholders["appLabel"] = "Iranian Plate Reader"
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
        // A normal weight-free app with a distinct Android sandbox and launcher name.
        // PR #26 used the same suffix; compatible signatures permit updating a prior test app.
        create("pelakTest") {
            initWith(getByName("debug"))
            isDebuggable = true
            matchingFallbacks += listOf("debug")
            applicationIdSuffix = ".pelaktest"
            versionNameSuffix = "-pelaktest"
            manifestPlaceholders["appLabel"] = "Pelak Test"
            buildConfigField("boolean", "DEMO", "true")
        }
        if (privateModelFile != null) {
            create(checkNotNull(privateModelBuildType)) {
                initWith(getByName("debug"))
                isDebuggable = true
                matchingFallbacks += listOf("debug")
                buildConfigField("boolean", "DEMO", "true")
                if (privateModelBuildType == "privatePelakTest") {
                    applicationIdSuffix = ".pelaktest"
                    versionNameSuffix = "-pelaktest"
                    manifestPlaceholders["appLabel"] = "Pelak Test"
                }
            }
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
        unitTests.all {
            it.testLogging {
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                events("failed")
            }
            it.reports {
                junitXml.required.set(true)
                html.required.set(true)
            }
        }
    }

    lint {
        abortOnError = true
    }
}

// Generated assets belong exclusively to the private variant. Never configure a
// shared/main or ordinary debug source set with this path.
androidComponents {
    privateModelBuildType?.let { type ->
        onVariants(selector().withBuildType(type)) { variant ->
            checkNotNull(variant.sources.assets).addGeneratedSourceDirectory(
                checkNotNull(stagePrivateDebugModel), StagePrivateDebugModel::assetsDirectory,
            )
        }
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
