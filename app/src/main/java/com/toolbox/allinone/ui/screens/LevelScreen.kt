package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfSlider as Slider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelScreen(navController: NavController) {
    var angleX by remember { mutableFloatStateOf(0f) }
    var angleY by remember { mutableFloatStateOf(0f) }

    // Simulated values — in a real app these would come from accelerometer
    // For now, provide sliders for manual input

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("水平仪") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val isLevel = kotlin.math.abs(angleX) < 1f && kotlin.math.abs(angleY) < 1f

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isLevel) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = if (isLevel) "水平" else "倾斜",
                            tint = if (isLevel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isLevel) "水平" else "倾斜",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isLevel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    Text("X 轴: %.1f°".format(angleX), fontSize = 20.sp, fontFamily = FontFamily.Monospace)
                    Text("Y 轴: %.1f°".format(angleY), fontSize = 20.sp, fontFamily = FontFamily.Monospace)
                }
            }

            Spacer(Modifier.height(32.dp))

            Text("X 轴倾斜", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = angleX,
                onValueChange = { angleX = it },
                valueRange = -90f..90f,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Text("Y 轴倾斜", style = MaterialTheme.typography.labelLarge)
            Slider(
                value = angleY,
                onValueChange = { angleY = it },
                valueRange = -90f..90f,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            OutlinedButton(onClick = { angleX = 0f; angleY = 0f }) {
                Text("校准归零")
            }
        }
    }
}
