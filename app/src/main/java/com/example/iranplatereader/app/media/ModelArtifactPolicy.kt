package com.example.iranplatereader.app.media

import java.io.IOException

internal enum class LocalModelStatus {
    LOCAL_HASH_MATCH, LOCAL_INVALID, BUNDLED_UNVERIFIED, ABSENT, RUNTIME_VERIFIED, RUNTIME_FAILED,
}

/** Byte/pin rejection is distinct from a native model execution failure. */
internal class RejectedModelArtifactException(message: String) : IllegalArgumentException(message)
internal class ModelArtifactCopyException(cause: IOException) : IOException("Unable to copy model artifact", cause)

/** Only classify presence here. A bundled candidate is always unverified until copying,
 * checking the pin, and executing the blank-frame probe all succeed. */
internal fun modelArtifactStatus(localPresent: Boolean, localDigestMatches: Boolean, bundledPresent: Boolean): LocalModelStatus {
    require(localPresent || !localDigestMatches)
    return when {
        localDigestMatches -> LocalModelStatus.LOCAL_HASH_MATCH
        bundledPresent -> LocalModelStatus.BUNDLED_UNVERIFIED
        localPresent -> LocalModelStatus.LOCAL_INVALID
        else -> LocalModelStatus.ABSENT
    }
}

/**
 * Try only the explicitly supported bundled source paths, in priority order.
 * An unreadable or wrong-digest asset must not mask another exact pinned asset.
 * Do not retry a native execution, probe or atomic-publication failure using
 * another file: identical pinned bytes would not fix a runtime problem.
 */
internal fun installBundledModelCandidates(paths: List<String>, install: (String) -> Unit) {
    require(paths.isNotEmpty()) { "Invalid or missing local model" }
    var failure: Exception? = null
    for (path in paths) {
        val rejected = try {
            install(path)
            return
        } catch (error: RejectedModelArtifactException) {
            error
        } catch (error: ModelArtifactCopyException) {
            error
        }
        failure?.takeIf { it !== rejected }?.let(rejected::addSuppressed)
        failure = rejected
    }
    throw requireNotNull(failure)
}

/** A completed manager check is authoritative over a remembered presence hint. */
internal fun modelPickerPresence(status: LocalModelStatus?, rememberedPresence: Boolean): Boolean =
    status?.let { it != LocalModelStatus.ABSENT } ?: rememberedPresence

/** Standalone picker may report its own last successful install; an explicit
 * manager state always wins when available. This says nothing about accuracy. */
internal fun modelPickerVerified(status: LocalModelStatus?, lastInstallVerified: Boolean): Boolean =
    status?.let { it == LocalModelStatus.RUNTIME_VERIFIED } ?: lastInstallVerified

internal fun modelPickerActionLabel(present: Boolean, invalid: Boolean): String = when {
    invalid -> "جایگزینی فایل مدل نامعتبر"
    present -> "جایگزینی مدل آفلاین"
    else -> "انتخاب مدل آفلاین"
}
