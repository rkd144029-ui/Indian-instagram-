package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.ProductItem
import com.example.data.model.UiState
import com.example.data.repository.MonetizationRepository
import com.example.data.storage.StorageRepository
import com.example.data.storage.UploadProgressState
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ChatBlue
import com.example.ui.theme.ChatPink
import com.example.ui.theme.ChatPurple
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StoryOrange
import com.example.ui.theme.StoryPink
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

internal fun formatIndianNumber(value: Long): String {
    val negative = value < 0L
    val digits = kotlin.math.abs(value).toString()
    if (digits.length <= 3) return if (negative) "-$digits" else digits
    val lastThree = digits.takeLast(3)
    val rest = digits.dropLast(3)
    val sb = StringBuilder()
    var count = 0
    for (i in rest.length - 1 downTo 0) {
        sb.append(rest[i])
        count++
        if (count == 2 && i != 0) {
            sb.append(',')
            count = 0
        }
    }
    val formatted = "${sb.reverse()},$lastThree"
    return if (negative) "-$formatted" else formatted
}

private val ProductCategories = listOf("Fashion", "Electronics", "Beauty", "Handmade", "Art", "Home", "General")

@Composable
internal fun MonetizationLockedDialog(
    featureName: String,
    followersCount: Long,
    validViews90d: Long,
    applicationStatus: String,
    onDismiss: () -> Unit
) {
    val remFollowers = (MonetizationRepository.REQUIRED_FOLLOWERS_90D - followersCount).coerceAtLeast(0L)
    val remViews = (MonetizationRepository.REQUIRED_VALID_VIEWS_90D - validViews90d).coerceAtLeast(0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(StoryOrange, StoryPink, ChatPurple))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        },
        title = {
            Text(
                text = "$featureName abhi Locked hai",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = when (applicationStatus) {
                        "pending" -> "Aapka Monetization Application submit ho chuka hai aur Admin Approval ke liye pending hai. Approval ke baad $featureName turant unlock hoga."
                        "rejected" -> "Aapka pichhla application reject hua tha. 90 dinon ke target poore karke aur valid views bana kar dubara apply karein."
                        else -> "$featureName unlock karne ke liye 90 dinon mein yeh dono lakshya poore karein aur Admin Approval paayein:"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                if (applicationStatus != "pending") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "• Followers: ${formatIndianNumber(followersCount)} / 1,000" +
                                    if (remFollowers > 0) " (${formatIndianNumber(remFollowers)} baaki)" else " ✓",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (remFollowers == 0L) EmeraldBright else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "• Valid Views (90d): ${formatIndianNumber(validViews90d)} / 5,00,000" +
                                    if (remViews > 0) " (${formatIndianNumber(remViews)} baaki)" else " ✓",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (remViews == 0L) EmeraldBright else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "• Admin Approval: Zaroori hai",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Text(
                    text = "Fake views ya self-views accept nahi kiye jaate.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                modifier = Modifier.testTag("locked_dialog_ok_button")
            ) {
                Text("Samajh gaya", color = Color.White)
            }
        }
    )
}

@Composable
internal fun ShoppingMarketplaceView(
    myUserId: String,
    productsState: UiState<List<ProductItem>>,
    onBack: () -> Unit,
    onOpenSell: () -> Unit,
    onBuyInquiry: (ProductItem) -> Unit,
    onShareProduct: (ProductItem) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val pageBg = if (isDark) MaterialTheme.colorScheme.background else Color.White
    val onBg = if (isDark) MaterialTheme.colorScheme.onBackground else Color(0xFF0E1210)
    val muted = if (isDark) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF6B7280)
    var selectedCategory by remember { mutableStateOf("All") }

    Column(modifier = Modifier.fillMaxSize().background(pageBg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("shopping_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = onBg)
                }
                Column {
                    Text("Shopping", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = onBg)
                    Text("Monetized Creator Store", style = MaterialTheme.typography.labelSmall, color = muted)
                }
            }
            Button(
                onClick = onOpenSell,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.padding(end = 6.dp).testTag("shopping_sell_button")
            ) {
                Text("+ Sell", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("All") + ProductCategories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) }
                )
            }
        }

        when (productsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = StoryPink)
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(productsState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val filtered = productsState.data.filter {
                    selectedCategory == "All" || it.category.equals(selectedCategory, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = StoryPink, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Abhi koi product listed nahi hai", style = MaterialTheme.typography.titleMedium, color = onBg)
                        Spacer(Modifier.height(4.dp))
                        Text("Apna pehla product list karke bechna shuru karein!", style = MaterialTheme.typography.bodySmall, color = muted)
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = onOpenSell, colors = ButtonDefaults.buttonColors(containerColor = StoryPink)) {
                            Text("Sell a Product", color = Color.White)
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { product ->
                            val isMine = product.sellerId == myUserId
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White,
                                shadowElevation = if (isDark) 0.dp else 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(0.8.dp, if (isDark) Color(0xFF2B3137) else Color(0xFFEAECEF), RoundedCornerShape(18.dp))
                                    .testTag("product_card_${product.id}")
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 10f)
                                            .background(Brush.linearGradient(listOf(StoryOrange, StoryPink, ChatPurple)))
                                    ) {
                                        if (product.imageUrl.startsWith("https://")) {
                                            AsyncImage(
                                                model = product.imageUrl,
                                                contentDescription = product.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Icon(
                                                Icons.Rounded.ShoppingBag,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.align(Alignment.Center).size(52.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color.Black.copy(alpha = 0.65f),
                                            modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                                        ) {
                                            Text(
                                                text = product.category,
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = EmeraldBright,
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                                        ) {
                                            Text(
                                                text = "₹${formatIndianNumber(product.priceInr)}",
                                                color = Color.White,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                            )
                                        }
                                    }

                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            UserAvatar(product.sellerAvatarUrl, product.sellerDisplayName, size = 28.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "@${product.sellerUsername}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = muted
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Icon(Icons.Rounded.Verified, contentDescription = "Monetized", tint = ChatBlue, modifier = Modifier.size(14.dp))
                                        }

                                        Text(
                                            text = product.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = onBg,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (product.description.isNotBlank()) {
                                            Text(
                                                text = product.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = muted,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (isMine) {
                                                OutlinedButton(
                                                    onClick = { onDeleteProduct(product.id) },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Remove")
                                                }
                                            } else {
                                                Button(
                                                    onClick = { onBuyInquiry(product) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                                                    modifier = Modifier.weight(1f).testTag("buy_product_button_${product.id}")
                                                ) {
                                                    Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Order Inquiry", color = Color.White, maxLines = 1)
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    onShareProduct(product)
                                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(
                                                            Intent.EXTRA_TEXT,
                                                            "${product.title} — ₹${formatIndianNumber(product.priceInr)} by @${product.sellerUsername} on Indian Instagram!"
                                                        )
                                                    }
                                                    runCatching { context.startActivity(Intent.createChooser(intent, "Share Product")) }
                                                },
                                                modifier = Modifier.testTag("share_product_button_${product.id}")
                                            ) {
                                                Icon(Icons.Rounded.Share, contentDescription = "Share product", tint = onBg)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(72.dp)) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SellProductBottomSheet(
    onDismiss: () -> Unit,
    onCreateProduct: (title: String, description: String, priceInr: Long, category: String, imageUrl: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storageRepo = remember(context) { StorageRepository(context.applicationContext) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("General") }
    var imageUrl by remember { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var uploadState by remember { mutableStateOf<UploadProgressState>(UploadProgressState.Idle) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            uploadState = UploadProgressState.Idle
            errorMsg = null
            scope.launch {
                storageRepo.uploadMediaResumable(uri, folder = "products", isVideo = false).collect { st ->
                    uploadState = st
                    if (st is UploadProgressState.Success) {
                        imageUrl = st.downloadUrl
                    }
                }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sell a Product", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Product photo upload box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .clickable {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    .testTag("sell_pick_photo_button"),
                contentAlignment = Alignment.Center
            ) {
                val previewModel: Any? = imageUrl.takeIf { it.startsWith("https://") } ?: pickedUri
                if (previewModel != null) {
                    AsyncImage(
                        model = previewModel,
                        contentDescription = "Product preview",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = StoryPink, modifier = Modifier.size(34.dp))
                        Text("Gallery se Product Photo chunein", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            when (val up = uploadState) {
                is UploadProgressState.Uploading -> {
                    Column {
                        LinearProgressIndicator(progress = { up.percent / 100f }, modifier = Modifier.fillMaxWidth())
                        Text("Uploading photo... ${up.percent}%", style = MaterialTheme.typography.labelSmall)
                    }
                }
                is UploadProgressState.Error -> {
                    Text(up.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
                is UploadProgressState.Success -> {
                    Text("Photo uploaded!", color = EmeraldBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
                UploadProgressState.Idle -> {}
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("Product Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("sell_title_input")
            )

            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it.filter(Char::isDigit).take(8); errorMsg = null },
                label = { Text("Price (₹ INR)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("sell_price_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(400) },
                label = { Text("Description") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("sell_description_input")
            )

            Text("Category", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ProductCategories) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            errorMsg?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
            }

            val isUploading = uploadState is UploadProgressState.Uploading
            Button(
                onClick = {
                    val price = priceText.toLongOrNull() ?: 0L
                    when {
                        title.trim().length < 2 -> errorMsg = "Kam se kam 2 akshar ka Product Name daalein."
                        price < 1L -> errorMsg = "Valid keemat (₹) daalein."
                        isUploading -> errorMsg = "Photo upload poora hone dein."
                        else -> {
                            onCreateProduct(title.trim(), description.trim(), price, category, imageUrl)
                            onDismiss()
                        }
                    }
                },
                enabled = !isUploading,
                colors = ButtonDefaults.buttonColors(containerColor = StoryPink),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sell_submit_button")
            ) {
                Text("List Product for Sale", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
