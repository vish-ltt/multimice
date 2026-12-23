package com.multimice.app.transport

import org.junit.Assert.*
import org.junit.Test

class PairingQrTest {
    @Test fun acceptsOnlyPairingUri() {
        assertEquals(PairingQr("192.168.1.2", 47800, "ABC", "Desk"), PairingQrParser.parse("multimice://pair?h=192.168.1.2&p=47800&s=ABC&n=Desk"))
        assertNull(PairingQrParser.parse("https://pair?h=192.168.1.2&p=47800&s=ABC&n=Desk"))
        assertNull(PairingQrParser.parse("multimice://other?h=192.168.1.2&p=47800&s=ABC&n=Desk"))
    }

    @Test fun mapsTopLevelStatusText() {
        assertEquals("Not paired yet", pairingStatus(null, false))
        assertEquals("Looking for your laptop\u2026", pairingStatus(null, true))
        assertEquals("Connected to Desk", pairingStatus("Desk", true))
    }
}