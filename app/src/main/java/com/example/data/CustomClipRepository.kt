package com.example.data

import android.content.Context
import com.example.audio.CustomPrankClip
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class CustomClipRepository(private val context: Context) {

    private val metaFile: File
        get() = File(context.filesDir, "custom_clips.json")

    val clipsDir: File
        get() = File(context.filesDir, "prank_clips").apply { mkdirs() }

    fun loadClips(): List<CustomPrankClip> {
        if (!metaFile.exists()) return emptyList()
        return runCatching {
            val raw = metaFile.readText()
            val arr = JSONArray(raw)
            val list = ArrayList<CustomPrankClip>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val path = obj.getString("filePath")
                if (File(path).exists()) {
                    list.add(
                        CustomPrankClip(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            filePath = path,
                            sourcePresetLabel = obj.optString("sourcePresetLabel", "Custom"),
                            pinnedToOverlay = obj.optBoolean("pinnedToOverlay", true),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            list.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun saveClips(clips: List<CustomPrankClip>) {
        val arr = JSONArray()
        clips.forEach { clip ->
            val obj = JSONObject().apply {
                put("id", clip.id)
                put("name", clip.name)
                put("filePath", clip.filePath)
                put("sourcePresetLabel", clip.sourcePresetLabel)
                put("pinnedToOverlay", clip.pinnedToOverlay)
                put("createdAt", clip.createdAt)
            }
            arr.put(obj)
        }
        metaFile.writeText(arr.toString())
    }

    fun deleteClipFile(clip: CustomPrankClip) {
        runCatching { File(clip.filePath).delete() }
    }
}
