package com.example.ota

object VersionComparator {

    /**
     * Returns true if [remoteTag] represents a strictly newer semantic version than [currentVersion].
     * Handles leading 'v'/'V' prefixes and pre-release/build suffixes such as 'v1.0.1-rc1'.
     */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseNumericParts(remoteTag)
        val currentParts = parseNumericParts(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)

        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    fun isSameVersion(versionA: String, versionB: String): Boolean {
        val partsA = parseNumericParts(versionA)
        val partsB = parseNumericParts(versionB)
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            if (partsA.getOrElse(i) { 0 } != partsB.getOrElse(i) { 0 }) {
                return false
            }
        }
        return true
    }

    private fun parseNumericParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        return cleaned.split(".")
            .map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }
    }
}
