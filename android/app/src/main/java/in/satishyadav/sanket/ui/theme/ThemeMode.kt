package `in`.satishyadav.sanket.ui.theme

/**
 * Three-state theme mode controlled by the Sun / Moon / Auto ("A") toggle.
 * Default is [AUTO]: 6:00 AM–6:00 PM = Day, 6:00 PM–6:00 AM = Night.
 */
enum class ThemeMode(val storageKey: String, val label: String) {
    DAY(storageKey = "day", label = "Day"),
    NIGHT(storageKey = "night", label = "Night"),
    AUTO(storageKey = "auto", label = "Auto");

    companion object {
        val DEFAULT: ThemeMode = AUTO

        fun fromStorageKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DEFAULT
    }
}
