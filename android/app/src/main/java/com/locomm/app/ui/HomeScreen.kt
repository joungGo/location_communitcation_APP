package com.locomm.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.locomm.app.designsystem.LoCommTheme

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize().background(LoCommTheme.colors.backgroundNeutralPrimary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "LoComm",
            style = LoCommTheme.typography.title3,
            color = LoCommTheme.colors.foregroundBrandPrimary,
        )
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    LoCommTheme {
        HomeScreen()
    }
}
