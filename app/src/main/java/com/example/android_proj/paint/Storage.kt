package com.example.android_proj.paint

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONObject
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Автозбереження малюнка, вставлені картинки і експорт PNG у галерею. */
object Storage {
    private const val DOC = "drawing.json"

    fun save(ctx: Context, json: String) {
        val tmp = File(ctx.filesDir, "$DOC.tmp")
        tmp.writeText(json)
        tmp.renameTo(File(ctx.filesDir, DOC))
    }

    fun load(ctx: Context): JSONObject? = runCatching {
        JSONObject(File(ctx.filesDir, DOC).readText())
    }.getOrNull()

    private fun assets(ctx: Context) = File(ctx.filesDir, "assets").apply { mkdirs() }

    class Imported(val name: String, val w: Int, val h: Int)

    /** Копіює вибране фото у файли застосунку (зменшене до 1600 px), щоб малюнок не залежав від галереї. */
    fun importImage(ctx: Context, uri: Uri): Imported? = runCatching {
        val src = ImageDecoder.createSource(ctx.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            val s = info.size
            val k = min(1f, 1600f / max(s.width, s.height))
            decoder.setTargetSize(max(1, (s.width * k).roundToInt()), max(1, (s.height * k).roundToInt()))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val png = bmp.hasAlpha()
        val name = newId() + if (png) ".png" else ".jpg"
        File(assets(ctx), name).outputStream().use {
            bmp.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, it)
        }
        Imported(name, bmp.width, bmp.height)
    }.getOrNull()

    fun loadImage(ctx: Context, name: String): ImageBitmap? =
        BitmapFactory.decodeFile(File(assets(ctx), name).path)?.asImageBitmap()

    /** Зберігає PNG у Pictures/Malyuvalka (дозвіл не потрібен — MediaStore, Android 10+). */
    fun savePng(ctx: Context, bitmap: Bitmap): Uri? {
        val resolver = ctx.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "malyuvalka_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Malyuvalka")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return runCatching {
            resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        }.getOrElse {
            resolver.delete(uri, null, null)
            null
        }
    }
}
