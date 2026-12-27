package me.abiad.baqala.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.abiad.baqala.data.ImageCompressor
import me.abiad.baqala.domain.ArabicSearch
import me.abiad.baqala.domain.Categories
import me.abiad.baqala.domain.PriceFormat
import me.abiad.baqala.domain.Product
import me.abiad.baqala.domain.ProductValidator
import me.abiad.baqala.domain.ShopState

/** حوار PIN: إنشاء أول مرة (مرتين للتأكيد) أو دخول. أرقام كبيرة وسهلة. */
@Composable
fun PinDialog(
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, (Boolean) -> Unit) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isCreating) "أنشئ رمز الإدارة" else "دخول الإدارة", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(
                    if (isCreating) {
                        "اختر رمزاً من ٤ أرقام على الأقل. هذا الرمز يفتح إدارة المحل، فاحفظه منيح."
                    } else {
                        "اكتب رمز الإدارة"
                    },
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("الرمز") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    textStyle = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isCreating) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("كرر الرمز") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        textStyle = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin.length < 4 -> error = "الرمز لازم ٤ أرقام على الأقل"
                        isCreating && pin != confirm -> error = "الرمزان مو متطابقين"
                        else -> onSubmit(pin) { ok ->
                            if (ok) onDismiss() else error = "الرمز غلط، جرّب مرة ثانية"
                        }
                    }
                },
                modifier = Modifier.heightIn(min = 52.dp),
            ) { Text(if (isCreating) "حفظ وفتح الإدارة" else "دخول", fontSize = 17.sp) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
fun AdminScreen(
    shop: ShopState,
    products: List<Product>,
    onBack: () -> Unit,
    onSaveShop: (ShopState) -> Unit,
    onAddProduct: () -> Unit,
    onEditProduct: (Product) -> Unit,
    onDeleteDemo: () -> Unit,
    onLogout: () -> Unit,
) {
    var shopName by remember(shop.name) { mutableStateOf(shop.name) }
    var message by remember(shop.message) { mutableStateOf(shop.message) }
    var confirmDeleteDemo by remember { mutableStateOf(false) }
    val hasDemo = products.any { it.isDemo }
    var query by remember { mutableStateOf("") }
    val visibleProducts = products.filter { ArabicSearch.matches(query, it.name, it.category) }
    val shopFieldsDirty = shopName.trim() != shop.name || message != shop.message

    Column(Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.primary) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = MaterialTheme.colorScheme.onPrimary)
                }
                Text(
                    "إدارة المحل",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onLogout) { Text("خروج", color = MaterialTheme.colorScheme.onPrimary) }
            }
        }

        LazyColumn(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                // مفتاح فاتح/مسكّر: أكبر عنصر بالشاشة، والصف كامل قابل للضغط
                val status = LocalBaqalaStatusColors.current
                val bg = if (shop.isOpen) status.open else status.closed
                val onBg = if (shop.isOpen) status.onOpen else status.onClosed
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        // تبديل الحالة يحفظ الاسم والرسالة الحاليين أيضاً حتى لا يضيعا
                        onSaveShop(
                            shop.copy(
                                isOpen = !shop.isOpen,
                                name = shopName.trim().ifEmpty { shop.name },
                                message = message,
                            ),
                        )
                    },
                ) {
                    Row(
                        Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (shop.isOpen) "المحل فاتح" else "المحل مسكّر",
                                color = onBg,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "اضغط هنا للتبديل — الزباين شايفين هذه الحالة بالتطبيق",
                                color = onBg,
                                fontSize = 14.sp,
                            )
                        }
                        Switch(
                            checked = shop.isOpen,
                            onCheckedChange = null,
                            modifier = Modifier.size(width = 72.dp, height = 48.dp),
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("رسالة للزباين (اختيارية)") },
                    placeholder = { Text("مثال: نفتح الساعة ٤") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    label = { Text("اسم المحل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onSaveShop(shop.copy(name = shopName.trim().ifEmpty { shop.name }, message = message)) },
                    enabled = shopFieldsDirty,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(
                        if (shopFieldsDirty) "حفظ الاسم والرسالة" else "الاسم والرسالة محفوظان",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (shopFieldsDirty) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "في تعديل لسا ما انحفظ — اضغط الزر فوق لحفظه",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            item {
                Button(
                    onClick = onAddProduct,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("إضافة منتج جديد", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (hasDemo) {
                item {
                    OutlinedButton(
                        onClick = { confirmDeleteDemo = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("حذف المنتجات التجريبية", fontSize = 16.sp)
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("دوّر على منتج لتعديله…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (query.isBlank()) {
                        "المنتجات (${products.size})"
                    } else {
                        "نتائج البحث (${visibleProducts.size} من ${products.size})"
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (visibleProducts.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "ما لقينا منتجاً بهذا الاسم",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 16.sp,
                    )
                }
            }
            items(visibleProducts, key = { it.id }) { product ->
                Card(
                    Modifier.fillMaxWidth().clickable { onEditProduct(product) },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProductImage(
                            product,
                            Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                buildString {
                                    append(PriceFormat.format(product.price))
                                    append(" • ")
                                    append(product.category)
                                    if (!product.available) append(" • غير متوفر")
                                    if (product.dirty && !product.isDemo) append(" • بانتظار المزامنة")
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                            )
                        }
                        Icon(Icons.Default.Edit, contentDescription = "تعديل")
                    }
                }
            }
        }
    }

    if (confirmDeleteDemo) {
        AlertDialog(
            onDismissRequest = { confirmDeleteDemo = false },
            title = { Text("حذف المنتجات التجريبية؟") },
            text = { Text("رح تنحذف المنتجات الموسومة «تجريبي» فقط، منتجاتك الحقيقية ما بتتأثر.") },
            confirmButton = {
                Button(onClick = { confirmDeleteDemo = false; onDeleteDemo() }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDemo = false }) { Text("إلغاء") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditProductScreen(
    existing: Product?,
    onBack: () -> Unit,
    onSave: (Product) -> Unit,
    onDelete: (Product) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var priceText by remember {
        mutableStateOf(existing?.price?.let { PriceFormat.editable(it) } ?: "")
    }
    var category by remember { mutableStateOf(existing?.category ?: Categories.ALL.first()) }
    var unit by remember { mutableStateOf(existing?.unit ?: "قطعة") }
    var available by remember { mutableStateOf(existing?.available ?: true) }
    var imageData by remember { mutableStateOf(existing?.imageData) }
    var imageUrl by remember { mutableStateOf(existing?.imageUrl) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) { ImageCompressor.fromUri(context, uri) }
                if (bytes != null) {
                    imageData = bytes
                    imageUrl = null
                } else {
                    error = "ما قدرنا نقرأ الصورة، جرّب صورة ثانية"
                }
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.Default) { ImageCompressor.fromBitmap(bitmap) }
                if (bytes != null) {
                    imageData = bytes
                    imageUrl = null
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.primary) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = MaterialTheme.colorScheme.onPrimary)
                }
                Text(
                    if (existing == null) "منتج جديد" else "تعديل المنتج",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // الصورة
            Box(
                Modifier.fillMaxWidth().height(200.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                val model: Any? = imageData ?: imageUrl
                var imageFailed by remember(model) { mutableStateOf(false) }
                if (model != null && !imageFailed) {
                    AsyncImage(
                        model = model,
                        contentDescription = "صورة المنتج",
                        contentScale = ContentScale.Crop,
                        onError = { imageFailed = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (name.isNotBlank()) {
                    LetterTile(name, Modifier.fillMaxSize())
                } else {
                    Text("بلا صورة بعد", fontSize = 17.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                ) { Text("صورة من المعرض", fontSize = 16.sp) }
                OutlinedButton(
                    onClick = { cameraLauncher.launch(null) },
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                ) { Text("تصوير بالكاميرا", fontSize = 16.sp) }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("اسم المنتج") },
                placeholder = { Text("مثال: سكر أبيض") },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("السعر بالليرة الجديدة (اختياري)") },
                    placeholder = { Text("مثال: 25 — فارغ = السعر عند المحل") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("الوحدة") },
                    placeholder = { Text("قطعة / كغ / علبة") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Text("التصنيف", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Categories.ALL.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat, fontSize = 15.sp) },
                        modifier = Modifier.heightIn(min = 44.dp),
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.clickable { available = !available }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (available) "متوفر بالمحل" else "غير متوفر حالياً",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = available,
                        onCheckedChange = null,
                        modifier = Modifier.size(width = 72.dp, height = 48.dp),
                    )
                }
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 16.sp) }

            Button(
                onClick = {
                    val price = PriceFormat.parse(priceText)
                    val priceInvalid = priceText.isNotBlank() && price == null
                    val validation = ProductValidator.validate(
                        name, price, category, unit, imageData?.size ?: 0,
                    )
                    when {
                        priceInvalid -> error = "السعر مو صحيح، اكتبه أرقاماً فقط"
                        validation != null -> error = validation
                        else -> onSave(
                            Product(
                                id = existing?.id ?: "",
                                name = name.trim(),
                                price = price,
                                category = category,
                                unit = unit.trim().ifEmpty { "قطعة" },
                                available = available,
                                imageUrl = imageUrl,
                                imageData = imageData,
                                updatedAt = System.currentTimeMillis(),
                                dirty = true,
                                deleted = false,
                                isDemo = existing?.isDemo ?: false,
                            ),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) { Text("حفظ المنتج", fontSize = 20.sp, fontWeight = FontWeight.Bold) }

            if (existing != null) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.size(8.dp))
                    Text("حذف هذا المنتج", color = MaterialTheme.colorScheme.error, fontSize = 17.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف المنتج؟") },
            text = { Text("رح ينحذف «${existing.name}» من التطبيق عند كل الزباين.") },
            confirmButton = {
                Button(onClick = { confirmDelete = false; onDelete(existing) }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") }
            },
        )
    }
}
