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

    fun clear(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
    }

    /**
     * @param sampleSize 采样率，1表示原图，2表示缩小一半，4表示缩小四分之一
     * */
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