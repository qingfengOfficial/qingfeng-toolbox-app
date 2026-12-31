/*
 * Direct port from CryptX (https://github.com/PersonX-46/CryptX)
 * Source: cryptography/src/main/java/com/example/cryptography/utils/SteganographyUtils.kt
 * Copyright (c) 2024 PersonX
 *
 * Licensed under the MIT License. See licenses/CryptX-MIT.txt.
 *
 * QingFeng port notes (R69, 2026-12-22):
 * - LSB wire format is kept identical to upstream CryptX (header = file size int +
 *   UTF-8 file-name size int, followed by name bytes and file bytes, one bit per
 *   pixel in the blue channel).
 * - QF-PORT-FIX 1: upstream canEmbed() divided the byte capacity by 8 twice.
 * - QF-PORT-FIX 2: validate header lengths before copyOfRange so a normal image
 *   cannot crash extraction with a negative array size / OOM.
 * - QF-PORT-FIX 3: stream bits straight from pixels instead of boxing every bit
 *   of a multi-megapixel image into List<Int>. Output bytes stay byte-identical.
 */
package com.example.cryptography.utils

import android.graphics.Bitmap
import androidx.core.graphics.get
import androidx.core.graphics.set
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets

/**
 * SteganographyUtils provides utility functions for embedding files into images and extracting
 * files from images using the least significant bit (LSB) method.
 * It also includes methods for saving the embedded image and extracted file to the device storage.
 */
object SteganographyUtils {

    private const val HEADER_SIZE = 8  // 4 bytes for length, 4 bytes for name length
    private const val MAX_FILE_NAME_BYTES = 512

    /**
     * Checks if the image can accommodate the file to be embedded.
     * The image must have enough capacity based on its dimensions and the size of the file.
     *
     * @param image The Bitmap image where the file will be embedded.
     * @param fileBytes The byte array of the file to be embedded.
     * @param fileName The name of the file to be embedded.
     * @return True if the file can be embedded, false otherwise.
     */
    private fun canEmbed(image: Bitmap, fileBytes: ByteArray, fileName: String): Boolean {
        val imageCapacity = imageCapacity(image)
        val metaSize = HEADER_SIZE + fileName.toByteArray(StandardCharsets.UTF_8).size
        // QF-PORT-FIX 1: imageCapacity is already in bytes (pixels / 8).
        return fileBytes.size + metaSize <= imageCapacity
    }

    /**
     * Calculates the capacity of the image in bytes based on its dimensions.
     * The capacity is determined by the number of pixels in the image, assuming each pixel can store 1 bit.
     *
     * @param image The Bitmap image for which to calculate the capacity.
     * @return The capacity of the image in bytes.
     */
    fun imageCapacity(image: Bitmap): Int {
        return (image.width.toLong() * image.height.toLong() / 8L)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
    }

    /**
     * Calculates the size of the file name in bytes.
     * This is used to determine how much space is needed for metadata when embedding a file.
     *
     * @param fileName The name of the file to be embedded.
     * @return The size of the file name in bytes.
     */
    fun fileAndMetaSize(fileName: String, fileBytes: ByteArray): Int {
        return fileBytes.size + HEADER_SIZE + fileName.toByteArray(StandardCharsets.UTF_8).size
    }

    /**
     * Embeds a file into an image using the least significant bit (LSB) method.
     * The file is embedded in the blue channel of each pixel, with the first few pixels storing metadata
     * about the file size and name.
     *
     * @param image The Bitmap image where the file will be embedded.
     * @param fileBytes The byte array of the file to be embedded.
     * @param fileName The name of the file to be embedded.
     * @return A new Bitmap with the file embedded, or null if embedding is not possible.
     */
    fun embedFileInImage(image: Bitmap, fileBytes: ByteArray, fileName: String): Bitmap? {
        if (!canEmbed(image, fileBytes, fileName)) return null

        val metaBuffer = ByteBuffer.allocate(HEADER_SIZE)
        val fileNameBytes = fileName.toByteArray(StandardCharsets.UTF_8)
        metaBuffer.putInt(fileBytes.size)
        metaBuffer.putInt(fileNameBytes.size)

        val allBytes = metaBuffer.array() + fileNameBytes + fileBytes
        val totalBits = allBytes.size * 8

        val mutableImage = image.copy(Bitmap.Config.ARGB_8888, true)
        var bitIndex = 0

        loop@ for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                if (bitIndex >= totalBits) break@loop

                val pixel = mutableImage[x, y]
                val blue = pixel and 0xFF
                // QF-PORT-FIX 3: read the current bit directly (MSB first, same as upstream).
                val bit = (allBytes[bitIndex ushr 3].toInt() ushr (7 - (bitIndex and 7))) and 1
                val newBlue = (blue and 0xFE) or bit
                val newPixel = (pixel and 0xFFFFFF00.toInt()) or newBlue
                mutableImage[x, y] = newPixel
                bitIndex++
            }
        }
        return mutableImage
    }

    /**
     * Extracts a file from an image that has been embedded using the least significant bit (LSB) method.
     * It retrieves the file size and name from the first few pixels and then extracts the file content.
     *
     * @param image The Bitmap image from which the file will be extracted.
     * @return A Pair containing the file name and its byte array, or null if extraction fails.
     */
    fun extractFileFromImage(image: Bitmap): Pair<String, ByteArray>? {
        val capacity = imageCapacity(image)
        if (image.width <= 0 || image.height <= 0 || capacity < HEADER_SIZE) return null

        fun bitAt(bitIndex: Int): Int {
            val x = bitIndex % image.width
            val y = bitIndex / image.width
            return image[x, y] and 1
        }

        fun byteAt(byteIndex: Int): Int {
            var value = 0
            val base = byteIndex * 8
            for (offset in 0 until 8) {
                value = (value shl 1) or bitAt(base + offset)
            }
            return value
        }

        val header = ByteArray(HEADER_SIZE) { byteAt(it).toByte() }
        val buffer = ByteBuffer.wrap(header)
        val fileSize = buffer.int
        val nameSize = buffer.int

        // QF-PORT-FIX 2: reject normal images / truncated STEGO images safely.
        if (nameSize <= 0 || nameSize > MAX_FILE_NAME_BYTES) return null
        if (fileSize < 0) return null
        val totalBytes = HEADER_SIZE.toLong() + nameSize.toLong() + fileSize.toLong()
        if (totalBytes > capacity.toLong()) return null

        val fileNameBytes = ByteArray(nameSize) { byteAt(HEADER_SIZE + it).toByte() }
        val fileName = String(fileNameBytes, StandardCharsets.UTF_8)
        if (fileName.isBlank()) return null
        val fileContentBytes = ByteArray(fileSize) { byteAt(HEADER_SIZE + nameSize + it).toByte() }
        return Pair(fileName, fileContentBytes)
    }
}