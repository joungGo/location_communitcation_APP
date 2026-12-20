package com.locomm.app.designsystem

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/** 화면 코드는 LoCommTheme.colors / LoCommTheme.typography 의 시맨틱 이름으로만 색과 글자를 읽는다. */
object LoCommTheme {
    val colors: LoCommColors
        @Composable get() = LocalLoCommColors.current

    val typography: LoCommTypography
        @Composable get() = LocalLoCommTypography.current
}

@Composable
fun LoCommTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) darkLoCommColors else lightLoCommColors
    // Material 3 컴포넌트를 섞어 쓸 때도 LoComm 색을 따르게 맞춘다.
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    val colorScheme =
        base.copy(
            primary = colors.surfaceBrandPrimary,
            onPrimary = colors.foregroundBrandInverse,
            background = colors.backgroundNeutralPrimary,
            surface = colors.backgroundNeutralPrimary,
            onBackground = colors.foregroundNeutralPrimary,
            onSurface = colors.foregroundNeutralPrimary,
            error = colors.foregroundNegativeStrong,
        )
    CompositionLocalProvider(
        LocalLoCommColors provides colors,
        LocalLoCommTypography provides LoCommTypography(),
    ) {
        MaterialTheme(colorScheme = colorScheme) {
            CompositionLocalProvider(
                LocalIndication provides ripple(color = colors.foregroundNeutralPrimary),
                content = content,
            )
        }
    }
}
