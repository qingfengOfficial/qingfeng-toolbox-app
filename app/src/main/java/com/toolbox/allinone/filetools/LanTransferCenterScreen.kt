package com.toolbox.allinone.filetools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.filetools.cloudlan.CloudLanShareScreen

/**
 * Native LAN transfer center. FastShare v1 direct discovery and file transfer are
 * implemented by LanShareService in Kotlin; Cloud LAN directory browsing is a
 * separate Qingfeng-only workflow. No Flutter Activity/AAR or third-party transfer dependency.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalTransferCenterScreen(navController: NavController) {
    var selectedMode by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("局域网传输中心", fontWeight = FontWeight.Bold)
                        Text(
                            "局域网快传核心互传 · 云枢目录共享",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = { navController.popBackStack() }) {
                        androidx.compose.material3.Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (selectedMode == 0) {
                    Button(onClick = { selectedMode = 0 }, modifier = Modifier.weight(1f)) {
                        Text("设备互传")
                    }
                } else {
                    OutlinedButton(onClick = { selectedMode = 0 }, modifier = Modifier.weight(1f)) {
                        Text("设备互传")
                    }
                }
                if (selectedMode == 1) {
                    Button(onClick = { selectedMode = 1 }, modifier = Modifier.weight(1f)) {
                        Text("云枢目录共享")
                    }
                } else {
                    OutlinedButton(onClick = { selectedMode = 1 }, modifier = Modifier.weight(1f)) {
                        Text("云枢目录共享")
                    }
                }
            }

            if (selectedMode == 0) {
                FileShareScreen(
                    navController = navController,
                    embedded = true,
                    modifier = Modifier.weight(1f),
                )
            } else {
                CloudLanShareScreen(
                    navController = navController,
                    embedded = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
