package com.toolbox.allinone.core.permission

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * Shows a friendly capability explanation when a feature needs permissions.
 * Dismissing the dialog never blocks the feature from rendering; actions can
 * request again when the user actually starts the feature.
 */
@Composable
fun ModulePermissionGate(
    requirement: PermissionCenter.Requirement,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showDialog by remember(requirement.module) { mutableStateOf(false) }
    var explanationShown by remember(requirement.module) { mutableStateOf(false) }

    fun refresh(promptIfNeeded: Boolean = false) {
        val satisfied = PermissionCenter.isSatisfied(context, requirement)
        if (satisfied) {
            showDialog = false
            explanationShown = false
        } else if (promptIfNeeded && !explanationShown) {
            showDialog = true
            explanationShown = true
        } else {
            // Returning from system settings or a denied request must not reopen
            // the same explanation dialog in a loop.
            showDialog = false
        }
    }

    DisposableEffect(lifecycleOwner, requirement.module) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh(promptIfNeeded = false)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        showDialog = false
        if (allGranted) explanationShown = false
        if (requirement.needsExactAlarm &&
            PermissionCenter.missingRuntimePermissions(context, requirement).isEmpty() &&
            !PermissionCenter.exactAlarmAllowed(context)
        ) {
            PermissionCenter.openExactAlarmSettings(context)
        }
    }

    LaunchedEffect(requirement.module) {
        refresh(promptIfNeeded = true)
    }

    content()

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(requirement.title) },
            text = { Text(requirement.reason) },
            confirmButton = {
                Button(onClick = {
                    val missing = PermissionCenter.missingRuntimePermissions(context, requirement)
                    if (missing.isNotEmpty()) {
                        launcher.launch(missing.toTypedArray())
                    } else if (requirement.needsExactAlarm && !PermissionCenter.exactAlarmAllowed(context)) {
                        PermissionCenter.openExactAlarmSettings(context)
                    }
                    showDialog = false
                }) { Text("去授权") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("暂不") }
            }
        )
    }
}
