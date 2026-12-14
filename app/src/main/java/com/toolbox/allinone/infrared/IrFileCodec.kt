package com.toolbox.allinone.infrared

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.OutputStream
import org.json.JSONArray
import org.json.JSONObject

object IrFileCodec {
    suspend fun exportAll(db: com.toolbox.allinone.data.db.AppDatabase, output: OutputStream) {
        val root = JSONObject().apply {
            put("format", "qingfeng-ir-backup")
            put("version", 1)
            put("controllers", JSONArray().apply {
                db.remoteControllerDao().getAll().forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name); put("deviceType", c.deviceType); put("brand", c.brand); put("carrierFrequency", c.carrierFrequency); put("isCustom", c.isCustom); put("favorite", c.favorite); put("groupName", c.groupName)
                        put("keys", JSONArray().apply { db.remoteKeyDao().getForController(c.id).forEach { k -> put(JSONObject().apply { put("name", k.keyName); put("icon", k.iconRes); put("raw", k.rawIrData); put("carrierFrequency", k.carrierFrequency); put("repeatEnable", k.repeatEnable); put("repeatDelay", k.repeatDelay); put("sortOrder", k.sortOrder) }) } })
                    })
                }
            })
        }
        output.bufferedWriter().use { it.write(root.toString(2)) }
    }

    suspend fun importAll(db: com.toolbox.allinone.data.db.AppDatabase, input: InputStream) {
        val root = JSONObject(BufferedReader(input.reader()).use { it.readText() })
        require(root.optString("format") == "qingfeng-ir-backup") { "不是清风红外备份文件" }
        val list = root.optJSONArray("controllers") ?: JSONArray()
        for (i in 0 until list.length()) {
            val c = list.getJSONObject(i)
            val id = db.remoteControllerDao().upsert(RemoteControllerEntity(name = c.optString("name", "导入遥控器"), deviceType = c.optString("deviceType", "其他"), brand = c.optString("brand", "自定义"), carrierFrequency = c.optInt("carrierFrequency", 38_000), isCustom = c.optBoolean("isCustom", true), favorite = c.optBoolean("favorite", false), groupName = c.optString("groupName", "其他")))
            val keys = c.optJSONArray("keys") ?: JSONArray()
            for (j in 0 until keys.length()) { val k = keys.getJSONObject(j); db.remoteKeyDao().upsert(RemoteKeyEntity(controllerId = id, keyName = k.optString("name", "按键"), iconRes = k.optString("icon", "remote"), rawIrData = k.optString("raw"), carrierFrequency = k.optInt("carrierFrequency", 38_000), repeatEnable = k.optBoolean("repeatEnable", false), repeatDelay = k.optLong("repeatDelay", 120L), sortOrder = k.optInt("sortOrder", j))) }
        }
    }
    fun exportController(context: Context, controller: RemoteControllerEntity, keys: List<RemoteKeyEntity>, output: OutputStream) {
        val root = JSONObject().apply {
            put("format", "qingfeng-ir")
            put("version", 1)
            put("name", controller.name)
            put("deviceType", controller.deviceType)
            put("brand", controller.brand)
            put("carrierFrequency", controller.carrierFrequency)
            put("keys", JSONArray().apply {
                keys.forEach { key -> put(JSONObject().apply {
                    put("name", key.keyName)
                    put("icon", key.iconRes)
                    put("carrierFrequency", key.carrierFrequency)
                    put("raw", key.rawIrData)
                    put("repeatEnable", key.repeatEnable)
                    put("repeatDelay", key.repeatDelay)
                }) }
            })
        }
        output.bufferedWriter().use { it.write(root.toString(2)) }
    }

    fun importController(input: InputStream): Pair<RemoteControllerEntity, List<RemoteKeyEntity>> {
        val json = BufferedReader(input.reader()).use { it.readText() }
        val root = JSONObject(json)
        require(root.optString("format") == "qingfeng-ir") { "不是清风红外配置文件" }
        val controller = RemoteControllerEntity(
            name = root.optString("name", "导入遥控器"),
            deviceType = root.optString("deviceType", "其他"),
            brand = root.optString("brand", "自定义"),
            carrierFrequency = root.optInt("carrierFrequency", 38_000),
            isCustom = true
        )
        val keysJson = root.optJSONArray("keys") ?: JSONArray()
        val keys = buildList {
            for (i in 0 until keysJson.length()) {
                val item = keysJson.getJSONObject(i)
                add(RemoteKeyEntity(controllerId = 0, keyName = item.optString("name", "按键"), iconRes = item.optString("icon", "remote"), rawIrData = item.optString("raw"), carrierFrequency = item.optInt("carrierFrequency", controller.carrierFrequency), repeatEnable = item.optBoolean("repeatEnable", false), repeatDelay = item.optLong("repeatDelay", 120L), sortOrder = i))
            }
        }
        return controller to keys
    }
}
