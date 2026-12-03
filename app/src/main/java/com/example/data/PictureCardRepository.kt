package com.example.data

import android.content.Context
import com.example.audio.PictureAudioType
import com.example.audio.PictureSoundCard
import com.example.audio.TtsVoiceStyle
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class PictureCardRepository(private val context: Context) {

    private val metaFile: File
        get() = File(context.filesDir, "picture_cards.json")

    val imagesDir: File
        get() = File(context.filesDir, "picture_images").apply { mkdirs() }

    val audioDir: File
        get() = File(context.filesDir, "picture_sounds").apply { mkdirs() }

    fun loadCards(): List<PictureSoundCard> {
        if (!metaFile.exists()) return defaultCards()
        return runCatching {
            val arr = JSONArray(metaFile.readText())
            if (arr.length() == 0) return emptyList()
            val list = ArrayList<PictureSoundCard>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.getString("id")
                val imgPath = obj.optString("customImagePath", "").takeIf { it.isNotEmpty() && File(it).exists() }
                val wavPath = obj.optString("wavFilePath", "").takeIf { it.isNotEmpty() && File(it).exists() }

                // Remove old uncustomized pre-built cards and Omar On Fire
                if (id == "card_omar_fire" ||
                    ((id == "card_troll_horn" || id == "card_headshot") && imgPath == null && wavPath == null)
                ) {
                    continue
                }

                val typeStr = obj.optString("audioType", PictureAudioType.BUILT_IN.name)
                var audioType = runCatching { PictureAudioType.valueOf(typeStr) }.getOrDefault(PictureAudioType.BUILT_IN)
                if (audioType == PictureAudioType.WAV_FILE && wavPath == null) {
                    audioType = PictureAudioType.BUILT_IN
                }
                val builtInId = obj.optString("builtInSoundId", "").takeIf { it.isNotEmpty() && it != "omar_fire" }
                if (audioType == PictureAudioType.BUILT_IN && builtInId == null && wavPath == null) {
                    continue
                }
                val styleStr = obj.optString("ttsStyle", TtsVoiceStyle.NORMAL.name)
                val ttsStyle = runCatching { TtsVoiceStyle.valueOf(styleStr) }.getOrDefault(TtsVoiceStyle.NORMAL)

                list.add(
                    PictureSoundCard(
                        id = id,
                        title = obj.getString("title"),
                        subtitle = obj.optString("subtitle", ""),
                        defaultArtworkKey = obj.optString("defaultArtworkKey", "fire_gamer"),
                        customImagePath = imgPath,
                        audioType = audioType,
                        builtInSoundId = builtInId,
                        wavFilePath = wavPath,
                        ttsText = obj.optString("ttsText", "").takeIf { it.isNotEmpty() },
                        ttsStyle = ttsStyle,
                        pinnedToOverlay = obj.optBoolean("pinnedToOverlay", true)
                    )
                )
            }
            list
        }.getOrElse { defaultCards() }
    }

    fun saveCards(cards: List<PictureSoundCard>) {
        val arr = JSONArray()
        cards.forEach { card ->
            val obj = JSONObject().apply {
                put("id", card.id)
                put("title", card.title)
                put("subtitle", card.subtitle)
                put("defaultArtworkKey", card.defaultArtworkKey)
                put("customImagePath", card.customImagePath ?: "")
                put("audioType", card.audioType.name)
                put("builtInSoundId", card.builtInSoundId ?: "")
                put("wavFilePath", card.wavFilePath ?: "")
                put("ttsText", card.ttsText ?: "")
                put("ttsStyle", card.ttsStyle.name)
                put("pinnedToOverlay", card.pinnedToOverlay)
            }
            arr.put(obj)
        }
        metaFile.writeText(arr.toString())
    }

    fun defaultCards(): List<PictureSoundCard> = emptyList()
}
