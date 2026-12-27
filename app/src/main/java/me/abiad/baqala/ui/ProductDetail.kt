package me.abiad.baqala.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import me.abiad.baqala.domain.PriceFormat
import me.abiad.baqala.domain.Product

/** صفحة منتج خاصة: صورة كبيرة قابلة للضغط، الاسم والسعر والتصنيف والتوفر. */
@Composable
fun ProductDetailScreen(product: Product, onBack: () -> Unit) {
    var viewerOpen by remember { mutableStateOf(false) }
    BackHandler { if (viewerOpen) viewerOpen = false else onBack() }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "رجوع")
            }
            Text("تفاصيل المنتج", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable { viewerOpen = true },
        ) {
            ProductImage(product, Modifier.fillMaxWidth().aspectRatio(1f), thumbSize = 1080)
            if (!product.available) {
                Surface(
                    color = MaterialTheme.colorScheme.error,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                ) {
                    Text(
                        "غير متوفر حالياً",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            ) {
                Text(
                    "اضغط على الصورة للتكبير",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Column(Modifier.padding(20.dp)) {
            Text(product.name, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    PriceFormat.format(product.price),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                )
                if (product.unit.isNotBlank()) {
                    Text(
                        " / ${product.unit}",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontSize = 16.sp,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            DetailRow("التصنيف", product.category)
            DetailRow("التوفر", if (product.available) "متوفر بالمحل" else "غير متوفر حالياً")
            if (product.unit.isNotBlank()) DetailRow("الوحدة", product.unit)
        }
    }

    // المستعرض يكبر من الصورة بتلاشي وتكبير تدريجي، ويرجع بعكسه
    AnimatedVisibility(
        visible = viewerOpen,
        enter = fadeIn(tween(220)) + scaleIn(tween(280), initialScale = 0.85f),
        exit = fadeOut(tween(200)) + scaleOut(tween(240), targetScale = 0.85f),
    ) {
        FullscreenImageViewer(product = product, onClose = { viewerOpen = false })
    }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), fontSize = 15.sp)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/**
 * مستعرض صورة بملء الشاشة مثل استوديو سامسونغ:
 * قرص بإصبعين للتكبير، سحب للتحريك عند التكبير، نقرة مزدوجة تكبير/تصغير.
 */
@Composable
fun FullscreenImageViewer(product: Product, onClose: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(candidate: Offset, forScale: Float): Offset {
        val maxX = (boxSize.width * (forScale - 1f) / 2f).coerceAtLeast(0f)
        val maxY = (boxSize.height * (forScale - 1f) / 2f).coerceAtLeast(0f)
        return Offset(
            candidate.x.coerceIn(-maxX, maxX),
            candidate.y.coerceIn(-maxY, maxY),
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { boxSize = it },
    ) {
        val model: Any? = product.imageData ?: product.imageUrl
        val gestureModifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            // قرّب نقطة النقر نحو المركز
                            val center = Offset(boxSize.width / 2f, boxSize.height / 2f)
                            offset = clampOffset((center - tap) * (scale - 1f), scale)
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    scale = newScale
                    offset = if (newScale <= 1f) Offset.Zero else clampOffset(offset + pan, newScale)
                }
            }
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x,
                translationY = offset.y,
            )

        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = product.name,
                contentScale = ContentScale.Fit,
                modifier = gestureModifier,
            )
        } else {
            Box(gestureModifier, contentAlignment = Alignment.Center) {
                Text(
                    product.name.trim().firstOrNull()?.toString() ?: "؟",
                    fontSize = 96.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }

        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
        ) {
            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
        }
        Text(
            product.name,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomCenter).padding(20.dp),
        )
    }
}
