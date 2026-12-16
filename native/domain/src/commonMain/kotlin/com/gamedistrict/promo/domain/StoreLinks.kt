package com.gamedistrict.promo.domain

/** Store links in the order the shells try them (SRS FR-51–FR-53, FR-83). */
object StoreLinks {
    private const val PLAY_PAGE = "https://play.google.com/store/apps/details?id="

    /** Play app, then the item's own Play page (keeps its referrer), else the standard Play page. Empty for a bad package. */
    fun android(target: StoreTarget): List<String> {
        if (!PackageNames.isValid(target.storeId)) return emptyList()
        val web = target.storeUrl?.takeIf { it.startsWith("https://play.google.com/") } ?: (PLAY_PAGE + target.storeId)
        return listOf("market://details?id=" + target.storeId, web)
    }

    /** App id for the in-app App Store sheet, when the item has one. */
    fun iosSheetId(target: StoreTarget): Long? = target.appStoreId.takeIf { it > 0 }

    /** App Store URL when the sheet is not possible or fails. */
    fun iosUrl(target: StoreTarget): String? = when {
        target.appStoreId > 0 -> "https://apps.apple.com/app/id${target.appStoreId}"
        target.storeUrl?.startsWith("https://apps.apple.com/") == true -> target.storeUrl
        else -> null
    }
}
