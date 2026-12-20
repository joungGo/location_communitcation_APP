plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.spotless)
}

spotless {
    kotlin {
        target("**/src/**/*.kt")
        // 디자인 시스템 tokens.json 에서 생성한 파일. 다시 생성할 때 그대로 덮어쓰도록 포맷 검사에서 뺀다.
        targetExclude(
            "**/designsystem/LoCommColors.kt",
            "**/designsystem/LoCommTypography.kt",
            "**/designsystem/LoCommDimens.kt",
        )
        ktlint().setEditorConfigPath(rootProject.file("../.editorconfig"))
    }
    kotlinGradle {
        target("*.gradle.kts", "app/*.gradle.kts")
        ktlint().setEditorConfigPath(rootProject.file("../.editorconfig"))
    }
}
