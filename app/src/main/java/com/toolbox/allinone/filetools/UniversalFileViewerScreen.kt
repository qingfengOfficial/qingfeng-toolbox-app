package com.toolbox.allinone.filetools

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavController

/** Compatibility entry point; the actual renderer lives in the independent FilePreviewScreen. */
@Composable
fun UniversalFileViewerScreen(navController: NavController, uri: Uri) {
    FilePreviewScreen(navController, uri)
}
