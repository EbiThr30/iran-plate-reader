package com.example.iranplatereader.app.media

internal inline fun <T : Any, R> withCameraBitmap(
    original: T,
    orient: (T) -> T,
    recycle: (T) -> Unit,
    process: (T) -> R,
): R {
    try {
        val oriented = orient(original)
        try {
            return process(oriented)
        } finally {
            if (oriented !== original) recycle(oriented)
        }
    } finally {
        recycle(original)
    }
}
