package `in`.satishyadav.sanket.util

import `in`.satishyadav.sanket.data.HistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PayloadParserTest {

    @Test
    fun `parses HTTPS and suspicious URLs`() {
        val safe = PayloadParser.parse("https://example.org/docs") as ParsedPayload.Url
        assertTrue(safe.isHttps)
        assertFalse(safe.isSuspicious)
        assertTrue(safe.isAllowedForLaunch)

        val http = PayloadParser.parse("http://example.org") as ParsedPayload.Url
        assertFalse(http.isHttps)
        assertTrue(http.hasWarning)

        val js = PayloadParser.parse("javascript:alert(1)") as ParsedPayload.Url
        assertTrue(js.isSuspicious)
        assertFalse(js.isAllowedForLaunch)
    }

    @Test
    fun `parses WiFi payload with escaped delimiters`() {
        val raw = "WIFI:T:WPA;S:My\\;Cafe\\:Net;P:pass\\\\word;H:true;;"
        val wifi = PayloadParser.parse(raw) as ParsedPayload.Wifi
        assertEquals("WPA", wifi.authType)
        assertEquals("My;Cafe:Net", wifi.ssid)
        assertEquals("pass\\word", wifi.password)
        assertTrue(wifi.isHidden)
    }

    @Test
    fun `parses UPI payload`() {
        val raw = "upi://pay?pa=coffee@upi&pn=Coffee%20Shop&am=150.00&cu=INR&tn=Latte"
        val upi = PayloadParser.parse(raw) as ParsedPayload.Upi
        assertEquals("coffee@upi", upi.payeeAddress)
        assertEquals("Coffee Shop", upi.payeeName)
        assertEquals("150.00", upi.amount)
        assertEquals("INR", upi.currency)
        assertEquals("Latte", upi.transactionNote)
    }

    @Test
    fun `parses vCard payload with structured properties`() {
        val raw = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Satish Yadav
            ORG:Sanket Labs
            TITLE:Developer
            TEL;TYPE=CELL:+919876543210
            EMAIL:hello@example.com
            URL:https://satishyadav.in
            ADR:;;123 MG Road;Pune;MH;411001;India
            END:VCARD
        """.trimIndent()
        val card = PayloadParser.parse(raw) as ParsedPayload.VCard
        assertEquals("Satish Yadav", card.fullName)
        assertEquals("Sanket Labs", card.organization)
        assertEquals("Developer", card.title)
        assertEquals(listOf("+919876543210"), card.phones)
        assertEquals(listOf("hello@example.com"), card.emails)
        assertEquals(listOf("https://satishyadav.in"), card.websites)
        assertTrue(card.address!!.contains("Pune"))
    }

    @Test
    fun `parses mailto smsto and tel payloads`() {
        val email = PayloadParser.parse(
            "mailto:a@example.com,b@example.com?cc=c@example.com&subject=Hello&body=Hi%20there"
        ) as ParsedPayload.Email
        assertEquals(listOf("a@example.com", "b@example.com"), email.recipients)
        assertEquals(listOf("c@example.com"), email.cc)
        assertEquals("Hello", email.subject)
        assertEquals("Hi there", email.body)

        val sms = PayloadParser.parse("smsto:+919876543210:Meet at 6") as ParsedPayload.Sms
        assertEquals(listOf("+919876543210"), sms.recipients)
        assertEquals("Meet at 6", sms.body)

        val phone = PayloadParser.parse("tel:+919876543210") as ParsedPayload.Phone
        assertEquals("+919876543210", phone.phoneNumber)
    }

    @Test
    fun `parses 1D barcodes with hint and auto-detects valid GS1 EAN-13`() {
        val hinted = PayloadParser.parse("ABC-123", barcodeFormatHint = HistoryEntry.FORMAT_CODE_39)
            as ParsedPayload.Barcode
        assertEquals(HistoryEntry.FORMAT_CODE_39, hinted.format)
        assertTrue(hinted.isValidFormat)

        val autoEan = PayloadParser.parse("4006381333931") as ParsedPayload.Barcode
        assertEquals(HistoryEntry.FORMAT_EAN_13, autoEan.format)
        assertTrue(autoEan.isValidFormat)

        val plain = PayloadParser.parse("Just a normal note")
        assertTrue(plain is ParsedPayload.Text)
    }

    @Test
    fun `parses open WiFi sms query format and vCard N fallback`() {
        val openWifi = PayloadParser.parse("WIFI:T:nopass;S:GuestWiFi;;") as ParsedPayload.Wifi
        assertEquals("GuestWiFi", openWifi.ssid)
        assertEquals("nopass", openWifi.authType)
        assertEquals("", openWifi.password)

        val smsQuery = PayloadParser.parse("sms:+919876543210?body=See%20you%20soon") as ParsedPayload.Sms
        assertEquals(listOf("+919876543210"), smsQuery.recipients)
        assertEquals("See you soon", smsQuery.body)

        val vCardWithNOnly = """
            BEGIN:VCARD
            VERSION:3.0
            N:Yadav;Satish;;;
            TEL:+919876543210
            END:VCARD
        """.trimIndent()
        val card = PayloadParser.parse(vCardWithNOnly) as ParsedPayload.VCard
        assertEquals("Satish Yadav", card.fullName)
    }
}
