package com.kotsukotsu.kuku

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.kotsukotsu.core.appearance.DrawingCutout
import java.io.ByteArrayInputStream
import java.io.File

/**
 * 本人が描いた相棒の絵を端末に保存する（docs/06 1.8）。
 * 写真の向き（EXIF）を直し、長い辺 512px に縮め、紙の背景を透明にして絵のまわりで切り抜き、PNG で保存する。
 */
object DrawingFile {
    private const val NAME = "buddy.png"

    fun file(context: Context) = File(context.filesDir, NAME)

    fun save(context: Context, bytes: ByteArray): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        val opts = BitmapFactory.Options().apply { inSampleSize = DrawingCutout.sampleSize(bounds.outWidth, bounds.outHeight) }
        var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return false
        bmp = rotateByExif(bmp, bytes)
        val (tw, th) = DrawingCutout.targetSize(bmp.width, bmp.height)
        if (tw != bmp.width || th != bmp.height) bmp = Bitmap.createScaledBitmap(bmp, tw, th, true)
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        val r = DrawingCutout.process(px, bmp.width, bmp.height)
        val out = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888)
        out.setPixels(r.pixels, 0, r.width, 0, 0, r.width, r.height)
        val tmp = File(context.filesDir, "$NAME.tmp")
        tmp.outputStream().use { if (!out.compress(Bitmap.CompressFormat.PNG, 100, it)) return false }
        return tmp.renameTo(file(context))
    }

    private fun rotateByExif(bmp: Bitmap, bytes: ByteArray): Bitmap {
        val deg = runCatching {
            when (ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (deg == 0f) return bmp
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(deg) }, true)
    }

    fun load(context: Context): ImageBitmap? {
        val f = file(context)
        if (!f.exists()) return null
        return runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull()
    }
}
