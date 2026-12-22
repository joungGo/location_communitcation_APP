import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose)
}

android {
    namespace = "com.locomm.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.locomm.app"
        minSdk = 31
        targetSdk = 36
        versionCode = 1
        versionName = "0.0.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit4)
}

/** 라이브러리가 끌고 온 것까지 합친 매니페스트에 넣지 않기로 한 권한이 있으면 빌드를 막는다. */
abstract class CheckManifestPermissions : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:Input
    abstract val forbidden: SetProperty<String>

    @TaskAction
    fun check() {
        val text = manifest.get().asFile.readText()
        val found = forbidden.get().filter { "\"$it\"" in text }
        if (found.isNotEmpty()) throw GradleException("매니페스트에 넣지 않기로 한 권한이 있습니다: $found")
    }
}

androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar(Char::uppercase)
        val check =
            tasks.register<CheckManifestPermissions>("check${name}ManifestPermissions") {
                manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
                forbidden =
                    listOf(
                        "ACCESS_FINE_LOCATION",
                        "ACCESS_COARSE_LOCATION",
                        "ACCESS_BACKGROUND_LOCATION",
                        "RECEIVE_BOOT_COMPLETED",
                    ).map { "android.permission.$it" }
            }
        tasks.named("check") { dependsOn(check) }
    }
}
