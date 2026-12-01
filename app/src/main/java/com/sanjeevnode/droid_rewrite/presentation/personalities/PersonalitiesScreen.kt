package com.sanjeevnode.droid_rewrite.presentation.personalities

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/** Placeholder with the final signature; replaced by the real screen. */
@Composable
fun PersonalitiesScreen(onOpenEditor: (personalityId: String?) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Personalities") }
}
