package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlin.math.round
import com.toolbox.allinone.ui.theme.QfSlider as Slider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorScreen(navController: NavController) {
    var hex by remember { mutableStateOf("#4facfe") }
    var r by remember { mutableStateOf(79) }
    var g by remember { mutableStateOf(172) }
    var b by remember { mutableStateOf(254) }

    fun updateFromRgb() { hex = "#%02X%02X%02X".format(r, g, b) }
    fun updateFromHex() {
        runCatching {
            val cleaned = hex.removePrefix("#")
            if (cleaned.length == 6) {
                r = cleaned.substring(0, 2).toInt(16)
                g = cleaned.substring(2, 4).toInt(16)
                b = cleaned.substring(4, 6).toInt(16)
            }
        }
    }

    fun rgbToHsl(r: Int, g: Int, b: Int): Triple<Float, Float, Float> {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val max = maxOf(rf, gf, bf)
        val min = minOf(rf, gf, bf)
        val l = (max + min) / 2f
        if (max == min) return Triple(0f, 0f, l)
        val d = max - min
        val sat = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
        val h = when (max) {
            rf -> ((gf - bf) / d + (if (gf < bf) 6f else 0f)) / 6f
            gf -> ((bf - rf) / d + 2f) / 6f
            else -> ((rf - gf) / d + 4f) / 6f
        }
        return Triple(h * 360f, sat, l)
    }

    val color = remember(r, g, b) { Color(0xFF000000 or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()) }
    val (h, sat, lightness) = remember(r, g, b) { rgbToHsl(r, g, b) }
    val previewContentColor = remember(color) {
        if (color.luminance() > 0.58f) Color(0xFF111315) else Color.White
    }
    val palette = remember {
        listOf(
            0xFFEF4444, 0xFFF97316, 0xFFFBBF24, 0xFF84CC16, 0xFF22C55E,
            0xFF14B8A6, 0xFF06B6D4, 0xFF3B82F6, 0xFF6366F1, 0xFF8B5CF6,
            0xFFA855F7, 0xFFEC4899, 0xFF111827, 0xFF374151, 0xFF6B7280,
            0xFF9CA3AF, 0xFFD1D5DB, 0xFFF3F4F6, 0xFFFFFFFF, 0xFF000000
        )
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("颜色工具") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(76.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(color),
                    contentAlignment = Alignment.Center
                ) {
                    Text(hex, color = previewContentColor, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
                }
            }
            item {
                OutlinedTextField(
                    value = hex,
                    onValueChange = { hex = it; updateFromHex() },
                    label = { Text("HEX") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
                )
            }
            item {
                Text("RGB", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("R", color = Color.Red, fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
                    Slider(value = r.toFloat(), onValueChange = { r = it.toInt(); updateFromRgb() }, valueRange = 0f..255f, modifier = Modifier.weight(1f))
                    Text("$r", modifier = Modifier.width(32.dp), fontFamily = FontFamily.Monospace)
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("G", color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
                    Slider(value = g.toFloat(), onValueChange = { g = it.toInt(); updateFromRgb() }, valueRange = 0f..255f, modifier = Modifier.weight(1f))
                    Text("$g", modifier = Modifier.width(32.dp), fontFamily = FontFamily.Monospace)
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("B", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
                    Slider(value = b.toFloat(), onValueChange = { b = it.toInt(); updateFromRgb() }, valueRange = 0f..255f, modifier = Modifier.weight(1f))
                    Text("$b", modifier = Modifier.width(32.dp), fontFamily = FontFamily.Monospace)
                }
            }
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        ColorCodeRow("RGB", "rgb($r, $g, $b)")
                        ColorCodeRow("HEX", hex)
                        ColorCodeRow("HSL", "hsl(${round(h)}°, ${round(sat * 100)}%, ${round(lightness * 100)}%)")
                    }
                }
            }
            item {
                Text("调色板", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            item {
                LazyVerticalGrid(
                    modifier = Modifier.fillMaxWidth().height(76.dp),
                    columns = GridCells.Fixed(10),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    userScrollEnabled = false
                ) {
                    items(palette) { c ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable {
                                    r = ((c shr 16) and 0xFF).toInt()
                                    g = ((c shr 8) and 0xFF).toInt()
                                    b = (c and 0xFF).toInt()
                                    updateFromRgb()
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ColorCodeRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(value, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
    }
}
