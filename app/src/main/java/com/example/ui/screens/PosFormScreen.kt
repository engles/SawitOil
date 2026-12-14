package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.Order
import com.example.data.model.PosPriceMode
import com.example.data.model.PosSaleItemRequest
import com.example.data.model.PosSaleRequest
import com.example.data.model.PosSaleResponse
import com.example.data.model.Product
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSelesai
import com.example.util.Formatters
import kotlin.math.roundToInt

private val posPaymentMethods = listOf("Tunai", "Transfer BCA", "Transfer BRI", "QRIS", "COD", "Tempo")

private data class PosDraftLine(
    val key: String,
    val isCustom: Boolean,
    val stockLimit: Int?,
    val litersPerUnit: Double,
    val kodeBarang: String,
    val namaBarang: String,
    val displayLabel: String,
    val qtyText: String,
    val hargaStandardText: String,
    val priceMode: PosPriceMode,
    val lapanganText: String
) {
    val qty: Int
        get() = qtyText.toIntOrNull()?.coerceAtLeast(0) ?: 0

    val standardPrice: Int
        get() = hargaStandardText.toIntOrNull()?.coerceAtLeast(0) ?: 0

    val lapanganValue: Int
        get() = lapanganText.toIntOrNull()?.coerceAtLeast(0) ?: 0

    fun toRequestItem(): PosSaleItemRequest = PosSaleItemRequest(
        kodeBarang = kodeBarang.trim(),
        namaBarang = namaBarang.trim(),
        qty = qty,
        hargaJualStandard = standardPrice,
        feePerUnit = null,
        priceMode = priceMode,
        lapanganInputValue = lapanganValue
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosFormScreen(
    products: List<Product>,
    isProductsLoading: Boolean,
    defaultUserAt: String,
    onSaveDefaultCashier: (String) -> Unit,
    onRefreshProducts: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (
        request: PosSaleRequest,
        onResult: (Result<Pair<PosSaleResponse, Order>>) -> Unit
    ) -> Unit,
    onSuccess: (PosSaleResponse, Order) -> Unit
) {
    var namaToko by remember { mutableStateOf("") }
    var tanggal by remember { mutableStateOf(Formatters.todayIsoDate()) }
    var userAt by remember(defaultUserAt) { mutableStateOf(defaultUserAt.ifBlank { "API-Sales" }) }
    var paymentMethod by remember { mutableStateOf("Tunai") }
    var paymentExpanded by remember { mutableStateOf(false) }

    var showOptionalFields by remember { mutableStateOf(false) }
    var noTrx by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("-") }
    var address by remember { mutableStateOf("-") }
    var notes by remember { mutableStateOf("-") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showCatalogDialog by remember { mutableStateOf(false) }
    var customCounter by remember { mutableIntStateOf(1) }
    val cartLines = remember { mutableStateListOf<PosDraftLine>() }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var savedBannerMessage by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = !showCatalogDialog && !showDatePicker && !isSubmitting) {
        onDismiss()
    }

    fun addCatalogProduct(product: Product) {
        val existingIdx = cartLines.indexOfFirst { it.key == "prod_${product.id}" }
        if (existingIdx >= 0) {
            val existing = cartLines[existingIdx]
            val nextQty = existing.qty + 1
            cartLines[existingIdx] = existing.copy(qtyText = nextQty.toString())
        } else {
            cartLines.add(
                PosDraftLine(
                    key = "prod_${product.id}",
                    isCustom = false,
                    stockLimit = product.stock,
                    litersPerUnit = product.liters,
                    kodeBarang = product.sku,
                    namaBarang = product.name,
                    displayLabel = "${product.name} (${product.variant})",
                    qtyText = "1",
                    hargaStandardText = product.price.toString(),
                    priceMode = PosPriceMode.PER_UNIT,
                    lapanganText = product.price.toString()
                )
            )
        }
        errorMessage = null
        savedBannerMessage = null
    }

    fun decrementOrRemoveCatalogProduct(product: Product) {
        val existingIdx = cartLines.indexOfFirst { it.key == "prod_${product.id}" }
        if (existingIdx >= 0) {
            val existing = cartLines[existingIdx]
            val nextQty = existing.qty - 1
            if (nextQty <= 0) {
                cartLines.removeAt(existingIdx)
            } else {
                cartLines[existingIdx] = existing.copy(qtyText = nextQty.toString())
            }
        }
    }

    fun addCustomItem() {
        val id = customCounter++
        cartLines.add(
            PosDraftLine(
                key = "custom_$id",
                isCustom = true,
                stockLimit = null,
                litersPerUnit = 1.0,
                kodeBarang = "",
                namaBarang = "",
                displayLabel = "Item Manual #$id",
                qtyText = "1",
                hargaStandardText = "0",
                priceMode = PosPriceMode.PER_UNIT,
                lapanganText = "0"
            )
        )
        errorMessage = null
        savedBannerMessage = null
    }

    val totalQty = cartLines.sumOf { it.qty }
    val totalLiters = cartLines.sumOf { it.qty * it.litersPerUnit }
    val requestItemsPreview = cartLines.map { it.toRequestItem() }
    val totalStandard = requestItemsPreview.sumOf { it.totalStandard }
    val totalLapangan = requestItemsPreview.sumOf { it.totalLapangan }
    val totalSelisih = totalLapangan - totalStandard

    fun validateAndSubmit() {
        val cleanToko = namaToko.trim()
        if (cleanToko.isEmpty()) {
            errorMessage = "Nama toko / pelanggan wajib diisi."
            return
        }
        val cleanTanggal = tanggal.trim()
        if (cleanTanggal.isNotEmpty() && !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanTanggal)) {
            errorMessage = "Format tanggal harus YYYY-MM-DD (contoh: ${Formatters.todayIsoDate()})."
            return
        }
        if (cartLines.isEmpty()) {
            errorMessage = "Tambahkan minimal 1 item produk ke keranjang POS."
            return
        }
        for ((index, line) in cartLines.withIndex()) {
            val num = index + 1
            if (line.namaBarang.trim().isEmpty()) {
                errorMessage = "Nama barang pada item ke-$num wajib diisi."
                return
            }
            if (line.qty <= 0) {
                errorMessage = "Qty pada ${line.displayLabel} harus lebih dari 0."
                return
            }
            val parsedLap = line.lapanganText.trim().toIntOrNull()
            if (parsedLap == null || parsedLap < 0) {
                errorMessage = "Harga lapangan pada ${line.displayLabel} tidak valid."
                return
            }
        }

        errorMessage = null
        savedBannerMessage = null
        isSubmitting = true
        val req = PosSaleRequest(
            namaToko = cleanToko,
            tanggal = cleanTanggal,
            userAt = userAt.trim().ifEmpty { defaultUserAt.ifBlank { "API-Sales" } },
            noTrx = noTrx.trim(),
            phone = phone.trim().ifEmpty { "-" },
            address = address.trim().ifEmpty { "-" },
            paymentMethod = paymentMethod,
            notes = notes.trim().ifEmpty { "-" },
            items = cartLines.map { it.toRequestItem() }
        )

        onSubmit(req) { result ->
            isSubmitting = false
            result.fold(
                onSuccess = { (response, order) ->
                    namaToko = ""
                    noTrx = ""
                    phone = "-"
                    address = "-"
                    notes = "-"
                    showOptionalFields = false
                    cartLines.clear()
                    errorMessage = null
                    savedBannerMessage = response.message.ifBlank {
                        "Transaksi ${response.noTrx} berhasil disimpan."
                    }
                    onSuccess(response, order)
                },
                onFailure = { err ->
                    errorMessage = err.message ?: "Gagal menyimpan transaksi POS."
                }
            )
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pos_form_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp
                ) {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                scrolledContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.PointOfSale,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.pos_form_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(R.string.pos_form_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { if (!isSubmitting) onDismiss() },
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("pos_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.pos_close_desc)
                                    )
                                }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (savedBannerMessage != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = StatusSelesai.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, StatusSelesai.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = savedBannerMessage ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusSelesai,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("pos_saved_message")
                                        )
                                        IconButton(
                                            onClick = { savedBannerMessage = null },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Tutup info tersimpan",
                                                tint = StatusSelesai,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (errorMessage != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = StatusDanger.copy(alpha = 0.1f),
                                    border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = errorMessage ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusDanger,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("pos_error_message")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "TOTAL LAPANGAN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$totalQty unit · ${Formatters.formatLiters(totalLiters)} L",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.formatRupiah(totalLapangan),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Selisih: " + (if (totalSelisih > 0) "+" else "") + Formatters.formatRupiah(totalSelisih),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (totalSelisih >= 0) StatusSelesai else StatusDanger
                                    )
                                }
                            }
                            Button(
                                onClick = { validateAndSubmit() },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("pos_submit_button")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Menyimpan Transaksi...")
                                } else {
                                    Text(
                                        text = "Simpan Transaksi POS",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Section 1: Data Transaksi Form Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Data Transaksi",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedTextField(
                                value = namaToko,
                                onValueChange = {
                                    namaToko = it
                                    errorMessage = null
                                    savedBannerMessage = null
                                },
                                label = { Text("Nama Toko / Pelanggan *") },
                                placeholder = { Text("Contoh: Toko Berkah") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pos_nama_toko_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = tanggal,
                                    onValueChange = {
                                        tanggal = it
                                        errorMessage = null
                                    },
                                    label = { Text("Tanggal (YYYY-MM-DD)") },
                                    singleLine = true,
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showDatePicker = true },
                                            modifier = Modifier.testTag("pos_pick_date_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DateRange,
                                                contentDescription = "Pilih Tanggal"
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .testTag("pos_tanggal_input")
                                )
                                val isCashierChanged = userAt.trim().isNotEmpty() && userAt.trim() != defaultUserAt.trim()
                                OutlinedTextField(
                                    value = userAt,
                                    onValueChange = { userAt = it },
                                    label = { Text("Kasir / Sales") },
                                    singleLine = true,
                                    trailingIcon = if (isCashierChanged) {
                                        {
                                            IconButton(
                                                onClick = { onSaveDefaultCashier(userAt) },
                                                modifier = Modifier.testTag("pos_save_default_cashier_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Save,
                                                    contentDescription = "Simpan Kasir / Sales ke Pengaturan"
                                                )
                                            }
                                        }
                                    } else null,
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .testTag("pos_user_at_input")
                                )
                            }

                            ExposedDropdownMenuBox(
                                expanded = paymentExpanded,
                                onExpandedChange = { paymentExpanded = !paymentExpanded }
                            ) {
                                OutlinedTextField(
                                    value = paymentMethod,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Metode Pembayaran") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = paymentExpanded) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                        .testTag("pos_payment_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = paymentExpanded,
                                    onDismissRequest = { paymentExpanded = false }
                                ) {
                                    posPaymentMethods.forEach { method ->
                                        DropdownMenuItem(
                                            text = { Text(method) },
                                            onClick = {
                                                paymentMethod = method
                                                paymentExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showOptionalFields = !showOptionalFields }
                                    .testTag("pos_toggle_optional_fields")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Detail Opsional (No. TRX, HP, Alamat, Catatan)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (showOptionalFields) {
                                            Icons.Outlined.ExpandLess
                                        } else {
                                            Icons.Outlined.ExpandMore
                                        },
                                        contentDescription = if (showOptionalFields) "Tutup detail opsional" else "Buka detail opsional"
                                    )
                                }
                            }

                            AnimatedVisibility(visible = showOptionalFields) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = noTrx,
                                            onValueChange = { noTrx = it },
                                            label = { Text("No. TRX (Auto jika kosong)") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("pos_no_trx_input")
                                        )
                                        OutlinedTextField(
                                            value = phone,
                                            onValueChange = { phone = it },
                                            label = { Text("No. HP") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("pos_phone_input")
                                        )
                                    }
                                    OutlinedTextField(
                                        value = address,
                                        onValueChange = { address = it },
                                        label = { Text("Alamat") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("pos_address_input")
                                    )
                                    OutlinedTextField(
                                        value = notes,
                                        onValueChange = { notes = it },
                                        label = { Text("Catatan") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("pos_notes_input")
                                    )
                                }
                            }
                        }
                    }

                    // Section 2: Tambah Item (Katalog muncul saat diklik) & Keranjang
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Inventory2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Daftar Item (${cartLines.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = { addCustomItem() },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("pos_add_custom_item_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Item Manual",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            // Clickable selector that opens the product catalog dialog
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (products.isEmpty()) {
                                            onRefreshProducts()
                                        }
                                        showCatalogDialog = true
                                    }
                                    .testTag("pos_open_catalog_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Search,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.pos_catalog_open_label),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = when {
                                                isProductsLoading -> "Memuat katalog produk..."
                                                products.isEmpty() -> "Ketuk untuk memuat / lihat katalog produk"
                                                else -> "${products.size} produk tersedia · Ketuk untuk memilih"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        contentDescription = "Buka Katalog Produk",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }

                            if (cartLines.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Belum ada item di keranjang. Ketuk 'Pilih Produk Katalog' di atas atau tambah 'Item Manual'.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    cartLines.forEachIndexed { index, line ->
                                        PosCartItemCard(
                                            line = line,
                                            index = index,
                                            onChange = { updated -> cartLines[index] = updated },
                                            onRemove = { cartLines.removeAt(index) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section 3: Rincian Ringkasan Harga
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Total Qty (${Formatters.formatLiters(totalLiters)} L)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "$totalQty unit",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Total Harga Standar",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = Formatters.formatRupiah(totalStandard),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Selisih Lapangan",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = (if (totalSelisih > 0) "+" else "") + Formatters.formatRupiah(totalSelisih),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (totalSelisih >= 0) StatusSelesai else StatusDanger
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    if (showCatalogDialog) {
        PosCatalogPickerDialog(
            products = products,
            isLoading = isProductsLoading,
            selectedQtyProvider = { product ->
                cartLines.firstOrNull { it.key == "prod_${product.id}" }?.qty ?: 0
            },
            totalCartQty = totalQty,
            onRefreshProducts = onRefreshProducts,
            onAddProduct = { product -> addCatalogProduct(product) },
            onDecrementProduct = { product -> decrementOrRemoveCatalogProduct(product) },
            onAddCustomItem = {
                showCatalogDialog = false
                addCustomItem()
            },
            onDismiss = { showCatalogDialog = false }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            tanggal = Formatters.millisToIsoDateUtc(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun PosCatalogPickerDialog(
    products: List<Product>,
    isLoading: Boolean,
    selectedQtyProvider: (Product) -> Int,
    totalCartQty: Int,
    onRefreshProducts: () -> Unit,
    onAddProduct: (Product) -> Unit,
    onDecrementProduct: (Product) -> Unit,
    onAddCustomItem: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filteredProducts = remember(products, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            products
        } else {
            products.filter { product ->
                product.name.lowercase().contains(q) ||
                    product.variant.lowercase().contains(q) ||
                    product.sku.lowercase().contains(q)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .fillMaxHeight(0.84f)
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .testTag("pos_catalog_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.pos_catalog_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ketuk produk untuk menambahkan ke transaksi POS",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefreshProducts,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pos_catalog_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Muat Ulang Katalog"
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pos_catalog_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Tutup Katalog Produk"
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari nama produk, varian, atau SKU...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = "Hapus pencarian"
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("pos_catalog_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when {
                        isLoading && products.isEmpty() -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                        filteredProducts.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (products.isEmpty()) {
                                        "Katalog produk kosong."
                                    } else {
                                        "Produk \"$query\" tidak ditemukan."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(onClick = onAddCustomItem) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tambah Item Manual")
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filteredProducts, key = { it.id }) { product ->
                                    val activeQty = selectedQtyProvider(product)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (activeQty > 0) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (activeQty > 0) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onAddProduct(product) }
                                            .testTag("pos_catalog_product_${product.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${product.name} (${product.variant})",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                val skuLabel = product.sku.ifBlank { "-" }
                                                Text(
                                                    text = "SKU: $skuLabel · Stok: ${product.stock} · Std: ${Formatters.formatRupiah(product.price)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (product.stock <= 0) StatusDanger else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (activeQty > 0) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = { onDecrementProduct(product) },
                                                        modifier = Modifier.testTag("pos_catalog_dec_${product.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Remove,
                                                            contentDescription = "Kurangi produk"
                                                        )
                                                    }
                                                    Text(
                                                        text = "x$activeQty",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 2.dp)
                                                    )
                                                    IconButton(
                                                        onClick = { onAddProduct(product) },
                                                        modifier = Modifier.testTag("pos_add_product_${product.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Add,
                                                            contentDescription = "Tambah ke keranjang POS"
                                                        )
                                                    }
                                                }
                                            } else {
                                                IconButton(
                                                    onClick = { onAddProduct(product) },
                                                    modifier = Modifier.testTag("pos_add_product_${product.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Add,
                                                        contentDescription = "Tambah ke keranjang POS"
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (totalCartQty > 0) "$totalCartQty unit dipilih" else "Belum ada produk dipilih",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pos_catalog_done_button")
                    ) {
                        Text("Selesai")
                    }
                }
            }
        }
    }
}

@Composable
private fun PosCartItemCard(
    line: PosDraftLine,
    index: Int,
    onChange: (PosDraftLine) -> Unit,
    onRemove: () -> Unit
) {
    val reqItem = line.toRequestItem()
    val exceedsStock = line.stockLimit != null && line.qty > line.stockLimit

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (exceedsStock) StatusDanger else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pos_cart_item_$index")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (line.isCustom) {
                            line.namaBarang.ifBlank { line.displayLabel }
                        } else {
                            line.displayLabel
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (line.stockLimit != null) {
                        Text(
                            text = if (exceedsStock) {
                                "Peringatan: Qty (${line.qty}) melebihi stok (${line.stockLimit})"
                            } else {
                                "Stok tersedia: ${line.stockLimit} · Std: ${Formatters.formatRupiah(line.standardPrice)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (exceedsStock) StatusDanger else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("pos_remove_item_$index")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Hapus item",
                        tint = StatusDanger
                    )
                }
            }

            if (line.isCustom) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = line.namaBarang,
                        onValueChange = { onChange(line.copy(namaBarang = it)) },
                        label = { Text("Nama Barang *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("pos_custom_name_$index")
                    )
                    OutlinedTextField(
                        value = line.kodeBarang,
                        onValueChange = { onChange(line.copy(kodeBarang = it.uppercase())) },
                        label = { Text("SKU") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.7f)
                            .testTag("pos_custom_sku_$index")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val next = (line.qty - 1).coerceAtLeast(1)
                            onChange(line.copy(qtyText = next.toString()))
                        },
                        modifier = Modifier.testTag("pos_dec_qty_$index")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Remove,
                            contentDescription = "Kurangi qty"
                        )
                    }
                    OutlinedTextField(
                        value = line.qtyText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }
                            onChange(line.copy(qtyText = digits))
                        },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .width(72.dp)
                            .testTag("pos_qty_input_$index")
                    )
                    IconButton(
                        onClick = {
                            val next = line.qty + 1
                            onChange(line.copy(qtyText = next.toString()))
                        },
                        modifier = Modifier.testTag("pos_inc_qty_$index")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Tambah qty"
                        )
                    }
                }
                OutlinedTextField(
                    value = line.hargaStandardText,
                    onValueChange = { raw ->
                        onChange(line.copy(hargaStandardText = raw.filter { it.isDigit() }))
                    },
                    label = { Text("Harga Std") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pos_std_price_input_$index")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = line.priceMode == PosPriceMode.PER_UNIT,
                    onClick = {
                        if (line.priceMode != PosPriceMode.PER_UNIT) {
                            val qtySafe = line.qty.coerceAtLeast(1)
                            val convertedUnit = (line.lapanganValue.toDouble() / qtySafe).roundToInt()
                            onChange(
                                line.copy(
                                    priceMode = PosPriceMode.PER_UNIT,
                                    lapanganText = convertedUnit.toString()
                                )
                            )
                        }
                    },
                    label = { Text("Harga Satuan") },
                    modifier = Modifier.testTag("pos_mode_unit_$index")
                )
                FilterChip(
                    selected = line.priceMode == PosPriceMode.TOTAL_ITEM,
                    onClick = {
                        if (line.priceMode != PosPriceMode.TOTAL_ITEM) {
                            val qtySafe = line.qty.coerceAtLeast(1)
                            val convertedTotal = line.lapanganValue * qtySafe
                            onChange(
                                line.copy(
                                    priceMode = PosPriceMode.TOTAL_ITEM,
                                    lapanganText = convertedTotal.toString()
                                )
                            )
                        }
                    },
                    label = { Text("Total Item") },
                    modifier = Modifier.testTag("pos_mode_total_$index")
                )
            }

            OutlinedTextField(
                value = line.lapanganText,
                onValueChange = { raw ->
                    onChange(line.copy(lapanganText = raw.filter { it.isDigit() }))
                },
                label = {
                    Text(
                        if (line.priceMode == PosPriceMode.PER_UNIT) {
                            "Harga Jual Lapangan / Unit (Rp)"
                        } else {
                            "Total Harga Lapangan Item (Rp)"
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pos_lapangan_input_$index")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val unitDesc = "${Formatters.formatRupiah(reqItem.unitLapangan)}/unit · Total ${Formatters.formatRupiah(reqItem.totalLapangan)}"
                Text(
                    text = unitDesc,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Selisih: " + (if (reqItem.selisih > 0) "+" else "") + Formatters.formatRupiah(reqItem.selisih),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (reqItem.selisih >= 0) StatusSelesai else StatusDanger
                )
            }
        }
    }
}
