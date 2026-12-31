package com.toolbox.allinone.life

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** R78 生活功能共享的本地存储与轻量 Compose 组件；全部数据留在本机。 */
fun lifePrefs(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences("qf_life_voyage", Context.MODE_PRIVATE)

fun lifeGetJson(prefs: SharedPreferences, key: String): JSONObject? =
    runCatching { JSONObject(prefs.getString(key, "") ?: "") }.getOrNull()

fun lifeGetArray(prefs: SharedPreferences, key: String): JSONArray =
    runCatching { JSONArray(prefs.getString(key, "[]") ?: "[]") }.getOrDefault(JSONArray())

fun lifePutJson(prefs: SharedPreferences, key: String, obj: JSONObject) {
    prefs.edit().putString(key, obj.toString()).apply()
}

fun lifePutArray(prefs: SharedPreferences, key: String, arr: JSONArray) {
    prefs.edit().putString(key, arr.toString()).apply()
}

fun lifeToday(): LocalDate = LocalDate.now()

fun lifeEpoch(text: String): Long? =
    runCatching { LocalDate.parse(text.trim(), DateTimeFormatter.ISO_LOCAL_DATE).toEpochDay() }.getOrNull()

fun lifeDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

fun lifeDateText(epochDay: Long): String =
    lifeDate(epochDay).format(DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.CHINA))

@Composable
fun LifePage(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
        QfTopAppBarBack(onBack = onBack, title = title, subtitle = subtitle)
        Column(
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
    }
}

@Composable
fun LifeCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        content = {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        },
    )
}

@Composable
fun LifeChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun LifeRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun LifeKeyValue(key: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            key,
            modifier = Modifier.padding(end = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}