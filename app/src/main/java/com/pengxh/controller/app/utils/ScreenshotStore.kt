package com.pengxh.controller.app.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

object ScreenshotStore {
    private const val DIR = "screenshot"

    private fun dir(context: Context): File {
        return File(context.filesDir, DIR).apply {
            if (!exists()) mkdirs()
        }
    }

    fun save(context: Context, msgId: String, bytes: ByteArray) {
        File(dir(context), "$msgId.webp").writeBytes(bytes)
    }

    fun loadBitmap(context: Context, msgId: String, sampleSize: Int = 2): Bitmap? {
        if (msgId.isEmpty()) return null
        val file = File(dir(context), "$msgId.webp")
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
        )
    }
}