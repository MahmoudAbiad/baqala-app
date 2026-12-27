package me.abiad.baqala.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.flow.distinctUntilChanged
import me.abiad.baqala.domain.ArabicSearch
import me.abiad.baqala.domain.Categories
import me.abiad.baqala.domain.PriceFormat
import me.abiad.baqala.domain.Product
import me.abiad.baqala.domain.ShopState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerScreen(
    shop: ShopState,
    products: List<Product>,
    syncing: Boolean,
    online: Boolean?,
    onRefresh: () -> Unit,
    onAdminClick: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }

    val selected = products.firstOrNull { it.id == selectedId }
    // آخر منتج فُتح يبقى مرسوماً أثناء حركة الخروج حتى لا تختفي الصفحة فجأة
    var lastSelected by remember { mutableStateOf<Product?>(null) }
    if (selected != null) lastSelected = selected

    val visible = products.filter { p ->
        (category == null || p.category == category) &&
            ArabicSearch.matches(query, p.name, p.category)
    }

    // تحميل تدريجي: نعرض دفعة أولى ثم نزيد كلما اقترب الزبون من آخر المعروض،
    // حتى لا تُرسم كل البطاقات والصور دفعة واحدة على هاتف ضعيف.
    val pageSize = 24
    var shownCount by remember(query, category) { mutableIntStateOf(pageSize) }
    val gridState = rememberLazyGridState()
    LaunchedEffect(gridState, visible.size) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (lastVisible >= shownCount - 6 && shownCount < visible.size) {
                    shownCount = (shownCount + pageSize).coerceAtMost(visible.size)
                }
            }
    }
    val paged = visible.take(shownCount)

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        // رأس المحل + حالة فاتح/مسكّر
        Surface(color = MaterialTheme.colorScheme.primary) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        shop.name,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "تحديث", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    TextButton(onClick = onAdminClick) {
                        Text("إدارة المحل", color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                ShopStatusBanner(shop)
            }
        }

        // بلا اتصال لكن في كاش: شريط هادئ يطمئن الزبون أن المعروض آخر نسخة
        if (online == false && products.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "بلا اتصال — عم نعرض آخر نسخة محفوظة",
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("دوّر على منتج…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = category == null,
                    onClick = { category = null },
                    label = { Text("الكل") },
                )
            }
            items(Categories.ALL) { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = if (category == cat) null else cat },
                    label = { Text(cat) },
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = syncing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (visible.isEmpty()) {
                // حالات منفصلة: تحميل أولي ≠ بلا نت وبلا كاش ≠ بحث بلا نتائج
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        when {
                            products.isEmpty() && online == null -> {
                                CircularProgressIndicator(Modifier.size(44.dp))
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    "عم نجيب المنتجات من المحل…",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            products.isEmpty() && online == false -> {
                                Text(
                                    "ما في اتصال بالإنترنت",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "المنتجات بتجي من المحل عبر النت، وما في نسخة محفوظة على هاتفك بعد.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 15.sp,
                                )
                                Spacer(Modifier.height(20.dp))
                                Button(
                                    onClick = onRefresh,
                                    enabled = !syncing,
                                    modifier = Modifier.fillMaxWidth().height(56.dp),
                                ) {
                                    Text(
                                        if (syncing) "عم نحاول…" else "حاول مرة ثانية",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            products.isEmpty() -> {
                                Text(
                                    "لسا ما في منتجات معروضة",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "اسحب الشاشة لتحت للتحديث",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            else -> {
                                Text(
                                    "ما لقينا شي بهذا البحث",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "جرّب كلمة ثانية أو تصنيفاً ثانياً",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(16.dp))
                                Button(onClick = { query = ""; category = null }) {
                                    Text("مسح البحث والتصنيف", fontSize = 16.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    state = gridState,
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(paged, key = { it.id }) { product ->
                        ProductCard(
                            product,
                            onClick = { selectedId = product.id },
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(220),
                                placementSpec = spring(stiffness = 380f),
                                fadeOutSpec = tween(150),
                            ),
                        )
                    }
                    if (shownCount < visible.size) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(Modifier.size(28.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // صفحة المنتج تنزلق فوق الشبكة (من اليسار في RTL) والشبكة تحتها تحتفظ بموضعها وبحثها
    AnimatedVisibility(
        visible = selected != null,
        enter = slideInHorizontally(tween(300)) { -it } + fadeIn(tween(220)),
        exit = slideOutHorizontally(tween(260)) { -it } + fadeOut(tween(180)),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            lastSelected?.let { product ->
                ProductDetailScreen(product = product, onBack = { selectedId = null })
            }
        }
    }
    }
}

@Composable
fun ShopStatusBanner(shop: ShopState) {
    val status = LocalBaqalaStatusColors.current
    val bg = if (shop.isOpen) status.open else status.closed
    val onBg = if (shop.isOpen) status.onOpen else status.onClosed
    val ago = PriceFormat.timeAgo(shop.updatedAt, System.currentTimeMillis())
    Surface(color = bg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(onBg),
            )
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (shop.isOpen) "فاتح الآن" else "مسكّر حالياً",
                    color = onBg,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                val details = listOf(shop.message.trim(), ago).filter { it.isNotEmpty() }
                if (details.isNotEmpty()) {
                    Text(
                        details.joinToString(" • "),
                        color = onBg,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun ProductCard(product: Product, onClick: () -> Unit = {}, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "pressScale",
    )
    Card(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .scale(pressScale)
            .alpha(if (product.available) 1f else 0.65f),
    ) {
        Column {
            Box {
                ProductImage(product, Modifier.fillMaxWidth().aspectRatio(1.15f))
                if (!product.available) {
                    Surface(
                        color = MaterialTheme.colorScheme.error,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    ) {
                        Text(
                            "غير متوفر",
                            color = MaterialTheme.colorScheme.onError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            Column(Modifier.padding(12.dp)) {
                Text(
                    product.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        PriceFormat.format(product.price),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                    if (product.unit.isNotBlank()) {
                        Text(
                            " / ${product.unit}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                        )
                    }
                }
                Text(
                    product.category,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
fun ProductImage(product: Product, modifier: Modifier = Modifier, thumbSize: Int = 480) {
    val model: Any? = product.imageUrl ?: product.imageData
    // رابط موجود لكنه مكسور/بلا نت: نرجع لبلاطة الحرف بدل صندوق فارغ
    var failed by remember(model) { mutableStateOf(false) }
    if (model != null && !failed) {
        // مصغّرة خفيفة للشبكة مع ظهور تدريجي؛ الصورة الكاملة بصفحة المنتج والمستعرض
        val request = ImageRequest.Builder(LocalContext.current)
            .data(model)
            .size(thumbSize)
            .crossfade(true)
            .build()
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = ColorPainter(MaterialTheme.colorScheme.primaryContainer),
            onError = { failed = true },
            modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer),
        )
    } else {
        LetterTile(product.name, modifier)
    }
}

/** بلاطة حرف أول الاسم: بديل الصورة الغائبة أو الفاشلة. */
@Composable
fun LetterTile(name: String, modifier: Modifier = Modifier, fontSize: Int = 44) {
    Box(
        modifier.background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().firstOrNull()?.toString() ?: "؟",
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
