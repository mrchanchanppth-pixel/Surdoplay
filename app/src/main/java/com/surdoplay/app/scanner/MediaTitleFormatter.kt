package com.surdoplay.app.scanner

/**
 * Formats audio/video metadata titles and filenames into clean, readable song titles
 * for Library -> Uploaded (eliminating raw long hex hashes, download prefixes, and numeric IDs).
 */
object MediaTitleFormatter {

    private val GENERIC_TITLES = setOf(
        "unknown", "untitled", "audio", "track", "song", "video", "recording", "voice", "music", "none"
    )
    private val HEX_HASH_REGEX = Regex("^[0-9a-fA-F\\-]{10,}$")
    private val DIGITS_ONLY_REGEX = Regex("^[0-9_\\-\\s]{6,}$")
    private val RANDOM_ALNUM_ID_REGEX = Regex("^[A-Za-z0-9]{14,}$")
    private val CAMERA_MEDIA_REGEX = Regex("^(VID|AUD|IMG|REC|PXL|WA|PTT)[_\\-]?[0-9]{6,}.*$", RegexOption.IGNORE_CASE)
    private val DOWNLOADER_PREFIX_REGEX = Regex(
        "^(ssstik\\.io|snaptik\\.app|savetik|y2mate\\.com|yt1s\\.com|mp3juices|tiktok|downloader)[_\\-\\s]+",
        RegexOption.IGNORE_CASE
    )
    private val NOISE_BRACKET_REGEX = Regex(
        "\\s*[\\(\\[](official\\s*(music\\s*)?(video|audio|lyric|mv)|lyrics?|hd|4k|320\\s*kbps|128\\s*kbps|mp3|audio|hq)[\\)\\]]",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_HASH_REGEX = Regex("[_\\-\\s]+([0-9a-fA-F]{8,}|[0-9]{9,})$")
    private val MULTISPACE_REGEX = Regex("\\s+")

    fun formatDisplayTitle(metadataTitle: String?, rawFileName: String?): String {
        val cleanMeta = metadataTitle?.let { sanitizeCandidate(it) }
        if (cleanMeta != null && !isHashOrGarbage(cleanMeta)) {
            return cleanMeta.take(48).trim()
        }

        val stripped = rawFileName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.substringBeforeLast('.')
            .orEmpty()

        val cleanFile = sanitizeCandidate(stripped)
        if (cleanFile != null && !isHashOrGarbage(cleanFile)) {
            return cleanFile.take(48).trim()
        }

        val shortTag = extractShortReadableTag(stripped)
        return if (shortTag.isNotEmpty()) "Uploaded Song ($shortTag)" else "Uploaded Song"
    }

    fun formatArtist(metadataArtist: String?, detectedKey: String): String {
        val cleanArtist = metadataArtist
            ?.trim()
            ?.takeIf { it.isNotBlank() && it.lowercase() !in GENERIC_TITLES && !isHashOrGarbage(it) }
            ?.take(28)
        return when {
            cleanArtist != null && detectedKey.isNotBlank() -> "$cleanArtist • $detectedKey"
            cleanArtist != null -> cleanArtist
            detectedKey.isNotBlank() -> "Uploaded • $detectedKey"
            else -> "Uploaded Piano"
        }
    }

    private fun sanitizeCandidate(raw: String): String? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        s = DOWNLOADER_PREFIX_REGEX.replace(s, "")
        s = NOISE_BRACKET_REGEX.replace(s, "")
        s = TRAILING_HASH_REGEX.replace(s, "")
        s = s.replace('_', ' ')
        s = MULTISPACE_REGEX.replace(s, " ").trim(' ', '-', '.', '_')
        if (s.length < 2) return null
        return s
    }

    internal fun isHashOrGarbage(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.lowercase() in GENERIC_TITLES) return true
        if (HEX_HASH_REGEX.matches(trimmed)) return true
        if (DIGITS_ONLY_REGEX.matches(trimmed)) return true
        if (CAMERA_MEDIA_REGEX.matches(trimmed)) return true

        val compact = trimmed.replace(" ", "")
        if (RANDOM_ALNUM_ID_REGEX.matches(compact)) {
            val digitCount = compact.count { it.isDigit() }
            val vowelCount = compact.lowercase().count { it in "aeiou" }
            if (digitCount >= 4 || vowelCount <= 1) return true
        }
        return false
    }

    private fun extractShortReadableTag(raw: String): String {
        val alnum = raw.filter { it.isLetterOrDigit() }
        return if (alnum.length >= 4) alnum.take(4).uppercase() else ""
    }
}
