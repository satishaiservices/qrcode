package `in`.satishyadav.sanket.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Local Room entity storing scanned and generated QR/Barcode history.
 */
@Entity(
    tableName = "history_entries",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["mode", "direction"]),
        Index(value = ["format"])
    ]
)
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** [MODE_QR] or [MODE_BARCODE] */
    val mode: String,
    /** [DIRECTION_SCANNED] or [DIRECTION_GENERATED] */
    val direction: String,
    /** Payload or symbology format, e.g. URL, TEXT, WIFI, UPI, VCARD, EMAIL, SMS, PHONE, EAN_13, ... */
    val format: String,
    val rawContent: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    companion object {
        // Modes
        const val MODE_QR = "QR"
        const val MODE_BARCODE = "BARCODE"

        // Directions
        const val DIRECTION_SCANNED = "SCANNED"
        const val DIRECTION_GENERATED = "GENERATED"

        // QR / Payload formats
        const val FORMAT_URL = "URL"
        const val FORMAT_TEXT = "TEXT"
        const val FORMAT_WIFI = "WIFI"
        const val FORMAT_UPI = "UPI"
        const val FORMAT_VCARD = "VCARD"
        const val FORMAT_EMAIL = "EMAIL"
        const val FORMAT_SMS = "SMS"
        const val FORMAT_PHONE = "PHONE"

        // 1D Barcode formats
        const val FORMAT_EAN_13 = "EAN_13"
        const val FORMAT_UPC_A = "UPC_A"
        const val FORMAT_EAN_8 = "EAN_8"
        const val FORMAT_CODE_128 = "CODE_128"
        const val FORMAT_CODE_39 = "CODE_39"
        const val FORMAT_ITF = "ITF"
    }
}
