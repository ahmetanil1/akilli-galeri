package com.example.galeriarama.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EnglishQueryTest {
    @Test fun tek_kelime_ve_renkli_nesne() {
        assertEquals("dog", EnglishQuery.translate("köpek"))
        assertEquals("red bus", EnglishQuery.translate("kırmızı otobüs"))
    }

    @Test fun ifadeler_sozcuk_sozcuk_degil_bir_butun_cevrilir() {
        assertEquals("teddy bear", EnglishQuery.translate("oyuncak ayı"))
        assertEquals("stop sign", EnglishQuery.translate("dur levhası"))
        assertEquals("person riding a horse", EnglishQuery.translate("ata binen insan"))
    }

    @Test fun turkce_karaktersiz_yazim_ve_buyuk_harf() {
        assertEquals("red bus", EnglishQuery.translate("KIRMIZI otobus"))
    }

    @Test fun bilinmeyen_sorgu_null() = assertNull(EnglishQuery.translate("asdf qwer"))

    @Test fun kismen_bilinen_sorguda_bilinmeyen_sozcuk_kalir() {
        assertEquals("red xyz", EnglishQuery.translate("kırmızı xyz"))
    }
}
