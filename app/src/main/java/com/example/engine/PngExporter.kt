package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

/**
 * Exports bitmaps as standards-compliant uncompressed PNG (zlib level 0 stored blocks)
 * or standard lossless PNG. Completely offline with zero external dependencies.
 */
object PngExporter {

    private val PNG_SIGNATURE = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    fun estimateUncompressedPngBytes(width: Int, height: Int): Long {
        val scanlineBytes = width.toLong() * 3L + 1L
        val rawBytes = scanlineBytes * height.toLong()
        // Minimal zlib header/footer + stored block headers (5 bytes per 65535 bytes) + PNG chunks
        val blockOverhead = (rawBytes / 65535L + 1L) * 5L
        return rawBytes + blockOverhead + 128L
    }

    fun writePng(bitmap: Bitmap, outputStream: OutputStream, uncompressed: Boolean) {
        if (!uncompressed) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            outputStream.flush()
            return
        }

        val width = bitmap.width
        val height = bitmap.height
        val argb = IntArray(width * height)
        bitmap.getPixels(argb, 0, width, 0, 0, width, height)

        val buffered = BufferedOutputStream(outputStream, 64 * 1024)
        val dos = DataOutputStream(buffered)
        dos.write(PNG_SIGNATURE)

        // IHDR chunk: 8-bit truecolor RGB (color type 2), no interlace
        val ihdr = ByteArrayOutputStream(13)
        val ihdrOut = DataOutputStream(ihdr)
        ihdrOut.writeInt(width)
        ihdrOut.writeInt(height)
        ihdrOut.writeByte(8) // bit depth
        ihdrOut.writeByte(2) // color type: RGB
        ihdrOut.writeByte(0) // compression method: deflate
        ihdrOut.writeByte(0) // filter method: adaptive
        ihdrOut.writeByte(0) // interlace: none
        writeChunk(dos, "IHDR", ihdr.toByteArray())

        // IDAT chunk with NO_COMPRESSION (stored zlib blocks -> genuine uncompressed PNG)
        val idatBytes = ByteArrayOutputStream(width * height * 3 + height + 64)
        val deflater = Deflater(Deflater.NO_COMPRESSION)
        try {
            DeflaterOutputStream(idatBytes, deflater, 32 * 1024).use { zos ->
                val row = ByteArray(1 + width * 3)
                row[0] = 0 // filter type 0: None
                var srcIdx = 0
                for (y in 0 until height) {
                    var dstIdx = 1
                    for (x in 0 until width) {
                        val px = argb[srcIdx++]
                        row[dstIdx++] = ((px shr 16) and 0xFF).toByte()
                        row[dstIdx++] = ((px shr 8) and 0xFF).toByte()
                        row[dstIdx++] = (px and 0xFF).toByte()
                    }
                    zos.write(row)
                }
            }
        } finally {
            deflater.end()
        }
        writeChunk(dos, "IDAT", idatBytes.toByteArray())

        // IEND chunk
        writeChunk(dos, "IEND", ByteArray(0))
        dos.flush()
    }

    private fun writeChunk(out: DataOutputStream, type: String, data: ByteArray) {
        val typeBytes = type.toByteArray(Charsets.US_ASCII)
        out.writeInt(data.size)
        out.write(typeBytes)
        if (data.isNotEmpty()) {
            out.write(data)
        }
        val crc = CRC32()
        crc.update(typeBytes)
        if (data.isNotEmpty()) {
            crc.update(data)
        }
        out.writeInt(crc.value.toInt())
    }

    fun saveToFile(bitmap: Bitmap, file: File, uncompressed: Boolean): Long {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { fos ->
            writePng(bitmap, fos, uncompressed)
        }
        return file.length()
    }

    fun exportToGallery(
        context: Context,
        bitmap: Bitmap,
        baseName: String,
        uncompressed: Boolean
    ): Uri {
        val safeName = baseName
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('_')
            .ifBlank { "aether_stack" }
        val fileName = "${safeName}_stacked.png"

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/AetherStack"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Could not create MediaStore entry for PNG export.")

        try {
            resolver.openOutputStream(uri)?.use { os ->
                writePng(bitmap, os, uncompressed)
            } ?: throw IllegalStateException("Unable to open output stream for export.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            return uri
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    fun exportToUri(
        context: Context,
        bitmap: Bitmap,
        targetUri: Uri,
        uncompressed: Boolean
    ) {
        context.contentResolver.openOutputStream(targetUri)?.use { os ->
            writePng(bitmap, os, uncompressed)
        } ?: throw IllegalStateException("Could not open selected destination for PNG.")
    }
}
