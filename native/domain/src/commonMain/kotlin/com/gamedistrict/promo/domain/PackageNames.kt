package com.gamedistrict.promo.domain

/** Same rule as ResponseParser.IsValidPackageName (C#) and GDPromoNative.isValidPackageName (Java). SRS FR-26. */
internal object PackageNames {
    fun isValid(name: String?): Boolean {
        if (name.isNullOrEmpty() || name.length > 255) return false
        val parts = name.split('.')
        if (parts.size < 2) return false
        return parts.all { part ->
            part.isNotEmpty() && part[0].isAsciiLetter() &&
                part.all { it.isAsciiLetter() || it in '0'..'9' || it == '_' }
        }
    }

    private fun Char.isAsciiLetter() = this in 'a'..'z' || this in 'A'..'Z'
}
