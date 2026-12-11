package com.truewave.callerid

import com.truewave.callerid.util.PhoneNormalizer
import org.junit.Assert.*
import org.junit.Test

class PhoneNormalizerTest {

    @Test
    fun `normalizes indian mobile variations to identical E164 key`() {
        val expected = "+919876543210"
        assertEquals(expected, PhoneNormalizer.normalize("+91 98765-43210"))
        assertEquals(expected, PhoneNormalizer.normalize("09876543210"))
        assertEquals(expected, PhoneNormalizer.normalize("9876543210"))
        assertEquals(expected, PhoneNormalizer.normalize("0091 9876543210"))
        assertEquals(expected, PhoneNormalizer.normalize("+9109876543210"))
        assertEquals(expected, PhoneNormalizer.normalize("(91) 98765 43210"))
    }

    @Test
    fun `handles private hidden and null numbers cleanly`() {
        assertEquals("", PhoneNormalizer.normalize(null))
        assertEquals("", PhoneNormalizer.normalize(""))
        assertEquals("", PhoneNormalizer.normalize("   "))
        assertEquals("", PhoneNormalizer.normalize("Private"))
        assertEquals("", PhoneNormalizer.normalize("Unknown"))
        assertEquals("", PhoneNormalizer.normalize("-1"))
        assertEquals("Private / Hidden Number", PhoneNormalizer.formatDisplay(""))
    }

    @Test
    fun `normalizes TRAI 140 and 160 prefixes with or without country code`() {
        assertEquals("+911409876543", PhoneNormalizer.normalize("1409876543"))
        assertEquals("+911409876543", PhoneNormalizer.normalize("+911409876543"))
        assertEquals("+911600123456", PhoneNormalizer.normalize("1600123456"))
    }

    @Test
    fun `detects foreign numbers and neighbor spoofing`() {
        assertTrue(PhoneNormalizer.isForeignNumber("+14155551234", "+91"))
        assertFalse(PhoneNormalizer.isForeignNumber("+919876543210", "+91"))

        assertTrue(PhoneNormalizer.isNeighborSpoof("+919876540001", "+919876549999", "+91"))
        assertFalse(PhoneNormalizer.isNeighborSpoof("+919876540001", "+919876540001", "+91"))
        assertFalse(PhoneNormalizer.isNeighborSpoof("+917000112233", "+919876549999", "+91"))
    }
}
