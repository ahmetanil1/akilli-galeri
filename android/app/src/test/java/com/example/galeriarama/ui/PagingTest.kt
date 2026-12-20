package com.example.galeriarama.ui

import org.junit.Assert.assertEquals
import org.junit.Test

// Sayfa başına kaç fotoğraf olduğu (Paging.PER_PAGE) değişebilir; testler bu sabite göre yazıldı.
class PagingTest {
    private val n = Paging.PER_PAGE

    @Test fun sayfaSayisi() {
        assertEquals(1, Paging.pageCount(0))
        assertEquals(1, Paging.pageCount(n))
        assertEquals(2, Paging.pageCount(n + 1))
        assertEquals(3, Paging.pageCount(2 * n + 1))
    }

    @Test fun dilimler() {
        val l = (1..(2 * n + 8)).toList()
        assertEquals(l.take(n), Paging.slice(l, 0))
        assertEquals(l.drop(2 * n), Paging.slice(l, 2))   // son sayfa kısmi (8 öğe)
        assertEquals(l.drop(2 * n), Paging.slice(l, 99))  // sayfa numarası taşarsa son sayfaya sıkıştırılır
    }

    @Test fun numaraPenceresi() {
        assertEquals(listOf(0, 1, 2, 3, 4), Paging.window(0, 18))
        assertEquals(listOf(5, 6, 7, 8, 9), Paging.window(7, 18))
        assertEquals(listOf(13, 14, 15, 16, 17), Paging.window(17, 18))
        assertEquals(listOf(0, 1), Paging.window(0, 2))
        assertEquals(listOf(0), Paging.window(0, 1))
    }
}
