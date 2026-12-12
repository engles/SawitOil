package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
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
fun PosFormBottomSheet(
    products: List<Product>,
    defaultUserAt: String,
    currentApiKey: String,
    onDismiss: () -> Unit,
    onSubmit: (
        request: PosSaleRequest,
        overrideApiKey: String?,
        onResult: (Result<Pair<PosSaleResponse, Order>>) -> Unit
    ) -> Unit,
    onSuccess: (PosSaleResponse, Order) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var namaToko by remember { mutableStateOf("") }
    var tanggal by remember { mutableStateOf(Formatters.todayIsoDate()) }
    var userAt by remember { mutableStateOf(defaultUserAt.ifBlank { "API-Sales" }) }
    var paymentMethod by remember { mutableStateOf("Tunai") }
    var paymentExpanded by remember { mutableStateOf(false) }

    var showOptionalFields by remember { mutableStateOf(false) }
    var noTrx by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var apiKeyInput by remember(currentApiKey) { mutableStateOf(currentApiKey) }
    var apiKeyVisible by remember { mutableStateOf(false) }

    var showDatePicker by remember { mutableStateOf(false) }
    var customCounter by remember { mutableIntStateOf(1) }
    val cartLines = remember { mutableStateListOf<PosDraftLine>() }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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
        isSubmitting = true
        val req = PosSaleRequest(
            namaToko = cleanToko,
            tanggal = cleanTanggal,
            userAt = userAt.trim().ifEmpty { "API-Sales" },
            noTrx = noTrx.trim(),
            phone = phone.trim(),
            address = address.trim(),
            paymentMethod = paymentMethod,
            notes = notes.trim(),
            items = cartLines.map { it.toRequestItem() }
        )

        onSubmit(req, apiKeyInput) { result ->
            isSubmitting = false
            result.fold(
                onSuccess = { (response, order) ->
                    onSuccess(response, order)
                },
                onFailure = { err ->
                    errorMessage = err.message ?: "Gagal mengirim transaksi POS."
                    if (err.message?.contains("401") == true || err.message?.contains("API Key", ignoreCase = true) == true) {
                        showOptionalFields = true
                    }
                }
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.PointOfSale,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Form POS Penjualan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Kirim langsung ke REST API & otomatis tercatat selesai.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = namaToko,
                onValueChange = {
                    namaToko = it
                    errorMessage = null
                },
                label = { Text("Nama Toko / Pelanggan *") },
                placeholder = { Text("Contoh: Toko Berkah") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pos_nama_toko_input")
            )
            Spacer(modifier = Modifier.height(10.dp))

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
                OutlinedTextField(
                    value = userAt,
                    onValueChange = { userAt = it },
                    label = { Text("Kasir / Sales") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("pos_user_at_input")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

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

            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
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
                        text = "Detail Opsional (No. TRX, HP, Alamat, Catatan, API Key)",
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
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
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("API Key POS (X-API-KEY Opsional)") },
                        placeholder = { Text("Isi jika server mengaktifkan SALES_API_KEY") },
                        singleLine = true,
                        visualTransformation = if (apiKeyVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                                Icon(
                                    imageVector = if (apiKeyVisible) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = if (apiKeyVisible) "Sembunyikan API Key" else "Tampilkan API Key"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_api_key_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pilih Produk Katalog",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = { addCustomItem() },
                    modifier = Modifier.testTag("pos_add_custom_item_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Item Manual")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            if (products.isEmpty()) {
                Text(
                    text = "Katalog produk kosong. Gunakan tombol Item Manual di atas untuk input item.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    products.forEach { product ->
                        val activeQty = cartLines.firstOrNull { it.key == "prod_${product.id}" }?.qty ?: 0
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (activeQty > 0) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { addCatalogProduct(product) }
                                .testTag("pos_catalog_product_${product.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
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
                                    Text(
                                        text = "x$activeQty",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { addCatalogProduct(product) },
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

            if (cartLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Keranjang POS & Harga Lapangan (${cartLines.size} item)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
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

            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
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
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTAL LAPANGAN",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = Formatters.formatRupiah(totalLapangan),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusDanger,
                    modifier = Modifier.testTag("pos_error_message")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .weight(0.9f)
                        .height(48.dp)
                        .testTag("pos_cancel_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = { validateAndSubmit() },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .weight(1.4f)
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
                        Text("Mengirim...")
                    } else {
                        Text("Kirim Transaksi POS")
                    }
                }
            }
        }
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
                            val convertedUnit = kotlin.math.round(line.lapanganValue.toDouble() / qtySafe).toInt()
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
