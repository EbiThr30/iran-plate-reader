package com.example.iranplatereader.app.media

import java.io.DataInputStream
import java.io.File
import java.security.MessageDigest

internal const val MAX_MODEL_BYTES = 16_000_000

// Verify exactly the bytes handed to ONNX. Never reopen the path after hashing.
internal fun modelSnapshot(file: File, expectedDigest: String): ByteArray {
    require(file.isFile)
    val bytes = DataInputStream(file.inputStream()).use { input ->
        val size = file.length()
        require(size in 1L..MAX_MODEL_BYTES.toLong())
        ByteArray(size.toInt()).also {
            input.readFully(it)
            require(input.read() == -1)
        }
    }
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    require(digest.joinToString("") { "%02x".format(it) } == expectedDigest)
    return bytes
}
