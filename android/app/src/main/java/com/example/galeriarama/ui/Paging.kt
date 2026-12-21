package com.example.galeriarama.ui

import kotlin.math.max
import kotlin.math.min

// Sayfalama hesabı (ekrandan bağımsız, saf Kotlin; birim testi var). Bir sayfada 3 sütun x 15 satır = 45 fotoğraf.
object Paging {
    const val COLUMNS = 3
    const val ROWS = 15
    const val PER_PAGE = COLUMNS * ROWS

    fun pageCount(total: Int): Int = max(1, (total + PER_PAGE - 1) / PER_PAGE)

    // page (0'dan başlar) sayfasındaki öğeler.
    fun <T> slice(items: List<T>, page: Int): List<T> {
        val p = page.coerceIn(0, pageCount(items.size) - 1)
        return items.drop(p * PER_PAGE).take(PER_PAGE)
    }

    // Alt çubukta gösterilecek sayfa numaraları: bulunulan sayfanın etrafında en çok "size" tane.
    fun window(page: Int, pages: Int, size: Int = 5): List<Int> {
        val n = min(size, pages)
        val start = (page - n / 2).coerceIn(0, pages - n)
        return List(n) { start + it }
    }
}
