package `in`.satishyadav.sanket.util

import `in`.satishyadav.sanket.data.HistoryEntry

/**
 * Pure-Kotlin 1D barcode validator and GS1 check-digit calculator.
 *
 * Supported formats:
 * - EAN-13: 12 digits (+ auto-calculated 13th check digit) or validated 13 digits
 * - UPC-A:  11 digits (+ auto-calculated 12th check digit) or validated 12 digits
 * - EAN-8:   7 digits (+ auto-calculated 8th check digit) or validated 8 digits
 * - Code 128: variable-length printable ASCII (0x20..0x7E)
 * - Code 39:  variable-length uppercase A-Z, 0-9, and symbols (- . space $ / + %)
 * - ITF:      even number of digits only
 */
object BarcodeValidator {

    enum class BarcodeFormat(val formatKey: String, val displayName: String) {
        EAN_13(HistoryEntry.FORMAT_EAN_13, "EAN-13"),
        UPC_A(HistoryEntry.FORMAT_UPC_A, "UPC-A"),
        EAN_8(HistoryEntry.FORMAT_EAN_8, "EAN-8"),
        CODE_128(HistoryEntry.FORMAT_CODE_128, "Code 128"),
        CODE_39(HistoryEntry.FORMAT_CODE_39, "Code 39"),
        ITF(HistoryEntry.FORMAT_ITF, "ITF");

        companion object {
            fun fromFormatKey(key: String?): BarcodeFormat? =
                entries.firstOrNull { it.formatKey.equals(key?.trim(), ignoreCase = true) }
        }
    }

    data class ValidationResult(
        val format: BarcodeFormat,
        val isValid: Boolean,
        val normalizedContent: String,
        val checkDigit: Int? = null,
        val errorMessage: String? = null
    )

    private val DIGITS_ONLY_REGEX = Regex("^\\d+$")
    private val CODE_39_REGEX = Regex("^[A-Z0-9\\-. $/+%]+$")
    private val CODE_128_REGEX = Regex("^[\\x20-\\x7E]+$")

    /** Validates [input] for [formatKey] (returns null if [formatKey] is unsupported). */
    fun validate(formatKey: String, input: String): ValidationResult? {
        val format = BarcodeFormat.fromFormatKey(formatKey) ?: return null
        return validate(format, input)
    }

    /** Validates [input] for [format] and auto-appends GS1 check digits when omitted. */
    fun validate(format: BarcodeFormat, input: String): ValidationResult {
        val trimmed = input.trim()
        return when (format) {
            BarcodeFormat.EAN_13 -> validateGs1(
                format = BarcodeFormat.EAN_13,
                value = trimmed,
                dataLength = 12,
                calculator = ::calculateEan13CheckDigit
            )

            BarcodeFormat.UPC_A -> validateGs1(
                format = BarcodeFormat.UPC_A,
                value = trimmed,
                dataLength = 11,
                calculator = ::calculateUpcACheckDigit
            )

            BarcodeFormat.EAN_8 -> validateGs1(
                format = BarcodeFormat.EAN_8,
                value = trimmed,
                dataLength = 7,
                calculator = ::calculateEan8CheckDigit
            )

            BarcodeFormat.CODE_128 -> validateCode128(trimmed)
            BarcodeFormat.CODE_39 -> validateCode39(trimmed)
            BarcodeFormat.ITF -> validateItf(trimmed)
        }
    }

    /**
     * Calculates the 13th GS1 Mod-10 check digit for a 12-digit EAN-13 payload.
     * Weights alternate 1, 3 from left to right.
     */
    fun calculateEan13CheckDigit(data12: String): Int {
        require(data12.length == 12 && DIGITS_ONLY_REGEX.matches(data12)) {
            "EAN-13 check digit calculation requires exactly 12 digits."
        }
        var sum = 0
        for (i in data12.indices) {
            val digit = data12[i] - '0'
            val weight = if (i % 2 == 0) 1 else 3
            sum += digit * weight
        }
        return (10 - (sum % 10)) % 10
    }

    /**
     * Calculates the 12th GS1 Mod-10 check digit for an 11-digit UPC-A payload.
     * Weights alternate 3, 1 from left to right.
     */
    fun calculateUpcACheckDigit(data11: String): Int {
        require(data11.length == 11 && DIGITS_ONLY_REGEX.matches(data11)) {
            "UPC-A check digit calculation requires exactly 11 digits."
        }
        var sum = 0
        for (i in data11.indices) {
            val digit = data11[i] - '0'
            val weight = if (i % 2 == 0) 3 else 1
            sum += digit * weight
        }
        return (10 - (sum % 10)) % 10
    }

    /**
     * Calculates the 8th GS1 Mod-10 check digit for a 7-digit EAN-8 payload.
     * Weights alternate 3, 1 from left to right.
     */
    fun calculateEan8CheckDigit(data7: String): Int {
        require(data7.length == 7 && DIGITS_ONLY_REGEX.matches(data7)) {
            "EAN-8 check digit calculation requires exactly 7 digits."
        }
        var sum = 0
        for (i in data7.indices) {
            val digit = data7[i] - '0'
            val weight = if (i % 2 == 0) 3 else 1
            sum += digit * weight
        }
        return (10 - (sum % 10)) % 10
    }

    /** Returns true if [digits] matches the exact full length and GS1 check digit of [format]. */
    fun isCompleteValidGs1(format: BarcodeFormat, digits: String): Boolean {
        if (!DIGITS_ONLY_REGEX.matches(digits)) return false
        return when (format) {
            BarcodeFormat.EAN_13 ->
                digits.length == 13 && (digits[12] - '0') == calculateEan13CheckDigit(digits.substring(0, 12))
            BarcodeFormat.UPC_A ->
                digits.length == 12 && (digits[11] - '0') == calculateUpcACheckDigit(digits.substring(0, 11))
            BarcodeFormat.EAN_8 ->
                digits.length == 8 && (digits[7] - '0') == calculateEan8CheckDigit(digits.substring(0, 7))
            else -> false
        }
    }

    private fun validateGs1(
        format: BarcodeFormat,
        value: String,
        dataLength: Int,
        calculator: (String) -> Int
    ): ValidationResult {
        val fullLength = dataLength + 1
        if (value.isEmpty()) {
            return ValidationResult(
                format = format,
                isValid = false,
                normalizedContent = "",
                errorMessage = "${format.displayName} requires $dataLength or $fullLength digits."
            )
        }
        if (!DIGITS_ONLY_REGEX.matches(value)) {
            return ValidationResult(
                format = format,
                isValid = false,
                normalizedContent = value,
                errorMessage = "${format.displayName} must contain digits (0–9) only."
            )
        }
        return when (value.length) {
            dataLength -> {
                val checkDigit = calculator(value)
                ValidationResult(
                    format = format,
                    isValid = true,
                    normalizedContent = "$value$checkDigit",
                    checkDigit = checkDigit
                )
            }

            fullLength -> {
                val expected = calculator(value.substring(0, dataLength))
                val actual = value[dataLength] - '0'
                if (actual == expected) {
                    ValidationResult(
                        format = format,
                        isValid = true,
                        normalizedContent = value,
                        checkDigit = expected
                    )
                } else {
                    ValidationResult(
                        format = format,
                        isValid = false,
                        normalizedContent = value,
                        checkDigit = expected,
                        errorMessage = "Invalid ${format.displayName} check digit: expected $expected, got $actual."
                    )
                }
            }

            else -> ValidationResult(
                format = format,
                isValid = false,
                normalizedContent = value,
                errorMessage = "${format.displayName} requires $dataLength digits (auto check digit) or $fullLength digits."
            )
        }
    }

    private fun validateCode128(value: String): ValidationResult {
        if (value.isEmpty()) {
            return ValidationResult(
                format = BarcodeFormat.CODE_128,
                isValid = false,
                normalizedContent = "",
                errorMessage = "Code 128 content cannot be empty."
            )
        }
        if (!CODE_128_REGEX.matches(value)) {
            return ValidationResult(
                format = BarcodeFormat.CODE_128,
                isValid = false,
                normalizedContent = value,
                errorMessage = "Code 128 supports printable ASCII characters only."
            )
        }
        return ValidationResult(
            format = BarcodeFormat.CODE_128,
            isValid = true,
            normalizedContent = value
        )
    }

    private fun validateCode39(value: String): ValidationResult {
        if (value.isEmpty()) {
            return ValidationResult(
                format = BarcodeFormat.CODE_39,
                isValid = false,
                normalizedContent = "",
                errorMessage = "Code 39 content cannot be empty."
            )
        }
        if (!CODE_39_REGEX.matches(value)) {
            return ValidationResult(
                format = BarcodeFormat.CODE_39,
                isValid = false,
                normalizedContent = value,
                errorMessage = "Code 39 allows uppercase A–Z, digits 0–9, and symbols (- . space $ / + %)."
            )
        }
        return ValidationResult(
            format = BarcodeFormat.CODE_39,
            isValid = true,
            normalizedContent = value
        )
    }

    private fun validateItf(value: String): ValidationResult {
        if (value.isEmpty()) {
            return ValidationResult(
                format = BarcodeFormat.ITF,
                isValid = false,
                normalizedContent = "",
                errorMessage = "ITF content cannot be empty."
            )
        }
        if (!DIGITS_ONLY_REGEX.matches(value)) {
            return ValidationResult(
                format = BarcodeFormat.ITF,
                isValid = false,
                normalizedContent = value,
                errorMessage = "ITF must contain digits (0–9) only."
            )
        }
        if (value.length % 2 != 0) {
            return ValidationResult(
                format = BarcodeFormat.ITF,
                isValid = false,
                normalizedContent = value,
                errorMessage = "ITF requires an even number of digits (got ${value.length})."
            )
        }
        return ValidationResult(
            format = BarcodeFormat.ITF,
            isValid = true,
            normalizedContent = value
        )
    }
}
