package com.example.galeriarama.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.galeriarama.data.IndexedPhoto
import com.example.galeriarama.ml.Suggestions.tagsFor
import com.example.galeriarama.ml.TagMatch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.galeriarama.data.IndexDb
import com.example.galeriarama.data.Photo
import com.example.galeriarama.ml.Indexer
import com.example.galeriarama.ml.QueryPrompt
import com.example.galeriarama.ml.ResultFilter
import com.example.galeriarama.ml.Hit
import com.example.galeriarama.ml.Search
import com.example.galeriarama.ml.Suggestions
import com.example.galeriarama.ml.TextEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun SearchScreen(
    photos: List<Photo>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val db = remember { IndexDb(context) }

    var indexedCount by remember {
        mutableIntStateOf(db.count())
    }

    var progress by remember {
        mutableStateOf<Pair<Int, Int>?>(null)
    }

    // Arama kutusunun içeriği + imleç konumu (Türkçe harf düğmeleri imlecin olduğu yere harf ekler).
    var field by remember {
        mutableStateOf(TextFieldValue(""))
    }
    val query = field.text
    fun setQuery(text: String) {
        field = TextFieldValue(text, TextRange(text.length))
    }

    // İndeksteki tüm kayıtlar (bellekte). null = indeks henüz hazır değil.
    var items by remember { mutableStateOf<List<IndexedPhoto>?>(null) }
    var tagMap by remember { mutableStateOf<Map<Long, List<String>>>(emptyMap()) } // fotoğraf -> etiketleri
    var page by remember { mutableIntStateOf(0) }          // 0'dan başlar
    var viewerId by remember { mutableStateOf<Long?>(null) } // büyük görünümde açık fotoğraf

    var searched by remember {
        mutableStateOf<String?>(null)
    }

    var outcome by remember {
        mutableStateOf<ResultFilter.Outcome>(
            ResultFilter.Outcome.None
        )
    }

    var didYouMean by remember {
        mutableStateOf<List<String>>(emptyList())
    }

    var encoder by remember {
        mutableStateOf<TextEncoder?>(null)
    }

    var vocab by remember {
        mutableStateOf<Suggestions.Vocab?>(null)
    }

    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        encoder = withContext(Dispatchers.IO) {
            TextEncoder(context)
        }
    }

    // Galeri okununca: eksik fotoğrafları indeksle (silinenleri temizle), sonra tüm indeksi belleğe al.
    LaunchedEffect(photos) {
        if (photos.isEmpty()) return@LaunchedEffect

        Indexer.indexAll(context, db, photos) { done, total ->
            progress = done to total
        }
        progress = null
        indexedCount = db.count()
        items = withContext(Dispatchers.IO) { db.loadAll() }
    }

    // Model + indeks hazırsa: ifade dağarcığını kur (öneriler, kıyaslama ve fotoğraf etiketleri için).
    LaunchedEffect(encoder, items) {
        val enc = encoder ?: return@LaunchedEffect
        val list = items ?: return@LaunchedEffect

        val built = withContext(Dispatchers.Default) {
            Suggestions.build(enc, list)
        }
        // 20'den az fotoğraflı galeride z-skoru istatistiği anlamsız: etiket üretme (arama anlam yoluyla sürer)
        tagMap = if (list.size < ResultFilter.MIN_GALLERY) emptyMap() else withContext(Dispatchers.Default) { list.associate { it.id to with(Suggestions) { built.tagsFor(it, k = 12) } } }
        vocab = built
    }

    LaunchedEffect(query, encoder, vocab, items) {
        val text = query.trim()

        if (text.isEmpty()) {
            searched = null
            page = 0
            return@LaunchedEffect
        }

        val enc = encoder ?: return@LaunchedEffect
        val v = vocab ?: return@LaunchedEffect
        val all = items ?: return@LaunchedEffect

        delay(120) // her harfte hemen güncellensin; çok hızlı yazarken gereksiz aramayı önler

        val (result, tips) = withContext(Dispatchers.Default) {
            // 1) ETİKET ARAMASI: yazılan metin bir etiketin içinde art arda geçiyorsa o fotoğrafların HEPSİ gelir
            //    ("m" -> içinde m olan her etiket, "mu" -> "muz"..., "muz k" -> "muz kabuğu").
            val tagHits = all.filter { TagMatch.matchesAny(text, tagMap[it.id].orEmpty()) }.map { it.id }.toSet()

            // Son kelime 1-2 harfse yazı henüz yarım: anlam aramasına hiç girme, yalnızca etiketler.
            val partial = text.split(" ").last().length < 3 && text.length < 12
            if (partial) {
                val hits = all.filter { it.id in tagHits }.map { Hit(it.id, it.name, 0f) }
                return@withContext (if (hits.isEmpty()) ResultFilter.Outcome.None else ResultFilter.Outcome.Found(hits)) to emptyList<String>()
            }

            // 2) ANLAM ARAMASI (tam kelime/cümle): "muz", "düz yolda giden insan"
            val queryVector = enc.encode(
                QueryPrompt.build(text)
            )

            val ranked = Search.rank(
                queryVector,
                all,
                top = Int.MAX_VALUE
            )

            // Kıyaslama: puanı veren vektör (bütün ya da en iyi parça) üzerinden
            val contrast = v.contrast(
                text,
                ranked.take(3).map { it.score to it.best!! }
            )

            val result = ResultFilter.decide(
                ranked,
                contrast
            )

            // Birleştirme: önce ikisinde de çıkanlar, sonra yalnızca anlamla bulunanlar, en sonda yalnızca etikete uyanlar.
            val semantic = if (result is ResultFilter.Outcome.Found) result.hits else emptyList()
            val semanticIds = semantic.map { it.id }.toSet()
            val byId = ranked.associateBy { it.id }
            val both = semantic.filter { it.id in tagHits }
            val onlySemantic = semantic.filter { it.id !in tagHits }
            val onlyTag = tagHits.filter { it !in semanticIds }.mapNotNull { byId[it] }.sortedByDescending { it.score }
            val merged = both + onlySemantic + onlyTag
            if (merged.isNotEmpty()) {
                return@withContext ResultFilter.Outcome.Found(merged) to emptyList<String>()
            }

            val tips = Suggestions.didYouMean(
                queryVector,
                text,
                v.supported
            )
            result to tips
        }

        outcome = result
        didYouMean = tips
        searched = text
        page = 0
    }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = 16.dp,
                    bottom = 4.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Akıllı Galeri",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "${photos.size} fotoğraf",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(
                        horizontal = 12.dp,
                        vertical = 4.dp
                    )
                )
            }
        }

        OutlinedTextField(
            value = field,
            onValueChange = { field = it },

            placeholder = {
                Text(
                    text = "Kırmızı otobüs, pizza, deniz...",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme
                        .onSurfaceVariant.copy(alpha = 0.7f)
                )
            },

            leadingIcon = {
                Text(
                    text = "🔍",
                    modifier = Modifier.padding(start = 8.dp)
                )
            },

            trailingIcon = {
                AnimatedVisibility(
                    visible = query.isNotEmpty()
                ) {
                    IconButton(
                        onClick = { setQuery("") }
                    ) {
                        Text(
                            text = "✕",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },

            singleLine = true,
            shape = RoundedCornerShape(28.dp),

            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme
                    .surfaceVariant.copy(alpha = 0.4f),

                unfocusedContainerColor = MaterialTheme.colorScheme
                    .surfaceVariant.copy(alpha = 0.4f),

                unfocusedBorderColor = Color.Transparent,

                focusedBorderColor = MaterialTheme.colorScheme
                    .primary.copy(alpha = 0.5f)
            ),

            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Search
            ),

            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                }
            ),

            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 16.dp,
                    vertical = 8.dp
                )
        )

        val p = progress
        val s = searched
        val currentOutcome = outcome

        val byId = remember(photos) {
            photos.associateBy { it.id }
        }

        when {
            p != null -> {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = 4.dp
                        ),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme
                        .surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Fotoğraflar taranıyor: ${p.first} / ${p.second}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(
                            modifier = Modifier.height(8.dp)
                        )

                        LinearProgressIndicator(
                            progress = {
                                if (p.second == 0) {
                                    0f
                                } else {
                                    p.first.toFloat() / p.second
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }

            encoder == null || vocab == null -> {
                Text(
                    text = "Arama motoru hazırlanıyor…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        horizontal = 20.dp,
                        vertical = 8.dp
                    )
                )
            }

            s == null -> {
                val starters = Suggestions.starters(
                    vocab?.supported.orEmpty()
                )

                if (starters.isNotEmpty()) {
                    Text(
                        text = "Hızlı aramalar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = 20.dp,
                            top = 8.dp,
                            bottom = 2.dp
                        )
                    )

                    ChipRow(starters) {
                        setQuery(it)
                    }
                }
            }

            currentOutcome is ResultFilter.Outcome.Found -> {
                Text(
                    text = "“$s” için ${currentOutcome.hits.size} fotoğraf bulundu",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(
                        horizontal = 20.dp,
                        vertical = 6.dp
                    )
                )
            }

            currentOutcome is ResultFilter.Outcome.Near -> {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = 4.dp
                        ),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme
                        .secondaryContainer.copy(alpha = 0.35f)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 12.dp)
                    ) {
                        Text(
                            text = "“$s” ile tam eşleşen etiket ya da fotoğraf bulunamadı. En yakın sonuçlar gösteriliyor",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        if (didYouMean.isNotEmpty()) {
                            Text(
                                text = "Bunu mu demek istediniz?",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    start = 16.dp,
                                    top = 8.dp
                                )
                            )

                            ChipRow(didYouMean) {
                                setQuery(it)
                            }
                        }
                    }
                }
            }

            else -> {
                NotFound(
                    query = s,
                    didYouMean = didYouMean,
                    starters = Suggestions.starters(
                        vocab?.supported.orEmpty()
                    ),
                    onClick = {
                        setQuery(it)
                    }
                )
            }
        }

        val shown: List<Photo> = if (searched == null) {
            photos
        } else {
            currentOutcome.hits.mapNotNull {
                byId[it.id]
            }
        }

        val pages = Paging.pageCount(shown.size)
        val safePage = page.coerceIn(0, pages - 1)
        val gridState = rememberLazyGridState()
        LaunchedEffect(safePage, searched) { gridState.scrollToItem(0) }

        // 3 sütun x 7 satır = sayfa başına 21 fotoğraf
        LazyVerticalGrid(
            columns = GridCells.Fixed(Paging.COLUMNS),
            state = gridState,

            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),

            contentPadding = PaddingValues(
                horizontal = 16.dp,
                vertical = 12.dp
            ),

            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            gridItems(
                Paging.slice(shown, safePage),
                key = { it.id }
            ) { photo ->
                Surface(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clickable { viewerId = photo.id },
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 2.dp,

                    border = BorderStroke(
                        0.5.dp,
                        MaterialTheme.colorScheme
                            .outlineVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Thumbnail(photo)
                }
            }
        }

        if (pages > 1) {
            PageBar(page = safePage, pages = pages, total = shown.size, onPage = { page = it })
        }

        // Büyük görünüm: açık fotoğraf, "shown" listesindeki sırasıyla (önceki/sonraki için)
        val vid = viewerId
        val vIndex = if (vid == null) -1 else shown.indexOfFirst { it.id == vid }
        if (vIndex >= 0) {
            val photo = shown[vIndex]
            // Gösterilen etiketler = aranabilen etiketler (tagMap); her fotoğrafın en az 3 etiketi vardır (galeri >= 20 foto ise).
            val tags = remember(photo.id, vocab, items, tagMap) {
                val strong = tagMap[photo.id].orEmpty()
                if (strong.isNotEmpty() || (items?.size ?: 0) < ResultFilter.MIN_GALLERY) strong else {
                    val rec = items?.firstOrNull { it.id == photo.id }
                    val v = vocab
                    if (rec == null || v == null) emptyList() else v.tagsFor(rec)
                }
            }
            PhotoViewer(
                photo = photo,
                position = "${vIndex + 1} / ${shown.size}",
                tags = tags,
                onTag = { viewerId = null; setQuery(it) },
                onPrev = if (vIndex > 0) { { viewerId = shown[vIndex - 1].id; page = (vIndex - 1) / Paging.PER_PAGE } } else null,
                onNext = if (vIndex < shown.size - 1) { { viewerId = shown[vIndex + 1].id; page = (vIndex + 1) / Paging.PER_PAGE } } else null,
                onClose = { viewerId = null },
            )
        }
    }
}

// Alt çubuk: ‹ 1 2 [3] 4 5 ›  + "Sayfa 3 / 18"
@Composable
private fun PageBar(page: Int, pages: Int, total: Int, onPage: (Int) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PageButton("‹", enabled = page > 0) { onPage(page - 1) }
                Paging.window(page, pages).forEach { n ->
                    PageButton("${n + 1}", selected = n == page) { onPage(n) }
                }
                PageButton("›", enabled = page < pages - 1) { onPage(page + 1) }
            }
            Text(
                text = "Sayfa ${page + 1} / $pages · $total fotoğraf",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun PageButton(label: String, selected: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .width(44.dp)
            .then(if (enabled) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(12.dp),
        color = when {
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.6f else 0.2f)
        }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            color = when {
                selected -> MaterialTheme.colorScheme.onPrimary
                enabled -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            },
            modifier = Modifier.padding(vertical = 10.dp)
        )
    }
}

@Composable
private fun ChipRow(
    texts: List<String>,
    onClick: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(
            horizontal = 16.dp,
            vertical = 4.dp
        ),

        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(texts) { t ->
            SuggestionChip(
                onClick = {
                    onClick(t)
                },

                shape = CircleShape,

                colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),

                label = {
                    Text(
                        text = t,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            )
        }
    }
}

@Composable
private fun NotFound(
    query: String,
    didYouMean: List<String>,
    starters: List<String>,
    onClick: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = 8.dp
            ),

        shape = RoundedCornerShape(16.dp),

        color = MaterialTheme.colorScheme
            .errorContainer.copy(alpha = 0.25f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp)
        ) {
            Text(
                text = "“$query” ile eşleşen fotoğraf bulunamadı",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            val tips = didYouMean.ifEmpty {
                starters.take(5)
            }

            if (tips.isNotEmpty()) {
                Text(
                    text = if (didYouMean.isNotEmpty()) {
                        "Bunu mu demek istediniz?"
                    } else {
                        "Bunları deneyebilirsiniz:"
                    },

                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,

                    modifier = Modifier.padding(
                        start = 16.dp,
                        top = 8.dp
                    )
                )

                ChipRow(tips, onClick)
            }
        }
    }
}