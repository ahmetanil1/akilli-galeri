package com.example.galeriarama.ml

import org.junit.Assert.assertEquals
import org.junit.Test

class QueryPromptTest {
    @Test fun kisa_sorgu_sablona_girer() = assertEquals("bir pizza fotoğrafı", QueryPrompt.build("pizza"))
    @Test fun bosluk_ve_buyuk_harf_duzeltilir() = assertEquals("bir kırmızı otobüs fotoğrafı", QueryPrompt.build("  Kırmızı Otobüs "))
    @Test fun turkce_buyuk_I_ve_noktali_I() = assertEquals("bir ışık istanbul fotoğrafı", QueryPrompt.build("IŞIK İSTANBUL"))
    @Test fun zayif_ifade_esanlamlisina_cevrilir() {
        assertEquals("bir stop tabelası fotoğrafı", QueryPrompt.build("Dur Levhası"))
        assertEquals("bir kırmızı stop tabelası fotoğrafı", QueryPrompt.build("kırmızı dur levhası"))
        assertEquals("bir trafik tabelası fotoğrafı", QueryPrompt.build("trafik levhası"))
    }
    @Test fun turkce_karaktersiz_yazim_duzeltilir() {
        assertEquals("bir kırmızı otobüs fotoğrafı", QueryPrompt.build("kirmizi otobus"))
        assertEquals("bir stop tabelası fotoğrafı", QueryPrompt.build("dur levhasi"))
        assertEquals("bir şemsiye fotoğrafı", QueryPrompt.build("semsiye"))
    }
    @Test fun bilinen_ya_da_bilinmeyen_kelimeye_dokunulmaz() {
        assertEquals("bir otobüs fotoğrafı", QueryPrompt.build("otobüs"))
        assertEquals("bir zxqw fotoğrafı", QueryPrompt.build("zxqw"))
    }
}
