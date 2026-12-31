package com.example.iranplatereader.app.media

internal inline fun <T : Any> withCameraBitmap(
    original: T,
    orient: (T) -> T,
    recycle: (T) -> Unit,
    process: (T) -> Unit,
) {
    try {
        val oriented = orient(original)
        try {
            process(oriented)
        } finally {
            if (oriented !== original) recycle(oriented)
        }
    } finally {
        recycle(original)
    }
}
