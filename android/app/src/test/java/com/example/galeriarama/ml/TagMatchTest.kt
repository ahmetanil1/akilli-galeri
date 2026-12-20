package com.example.galeriarama.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagMatchTest {
    @Test fun yazdikca_daralir() {
        val tag = "muz kabuğu"
        for (q in listOf("m", "mu", "muz", "muz ", "muz k", "muz kab", "muz kabuğu", "uz", "kabu", "ğu"))
            assertTrue("'$q' eşleşmeli", TagMatch.matches(q, tag))
    }

    @Test fun sirasi_bozuk_ya_da_olmayan_eslesmez() {
        assertFalse(TagMatch.matches("kabuğu muz", "muz kabuğu"))
        assertFalse(TagMatch.matches("muz kırmızı", "muz kabuğu"))
        assertFalse(TagMatch.matches("x", "muz kabuğu"))
        assertFalse(TagMatch.matches("", "muz kabuğu"))
    }

    @Test fun buyuk_kucuk_ve_turkce_karakter_farki_gozetilmez() {
        assertTrue(TagMatch.matches("KIRMIZI", "kırmızı otobüs"))
        assertTrue(TagMatch.matches("kirmizi otobus", "kırmızı otobüs"))
        assertTrue(TagMatch.matches("Kırmızı  Otobüs", "kırmızı otobüs")) // fazla boşluk
    }

    @Test fun birden_cok_etiketten_biri_yeter_ve_sira_verir() {
        val tags = listOf("kedi", "kanepe", "oturma odası")
        assertTrue(TagMatch.matchesAny("oturma", tags))
        assertEquals(1, TagMatch.rank("kan", tags))
        assertEquals(0, TagMatch.rank("k", tags))
        assertNull(TagMatch.rank("zzz", tags))
    }
}
