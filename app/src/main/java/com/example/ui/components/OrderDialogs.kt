package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.Product
import com.example.ui.theme.RobotoMonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.util.Formatters
import com.example.util.Receipt58mmPrinter
import com.example.util.ReceiptAlign
import com.example.util.ReceiptLine

private val paymentOptions = listOf("COD", "Tunai", "Transfer BCA", "Transfer BRI", "QRIS")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderFormBottomSheet(
    products: List<Product>,
    onDismiss: () -> Unit,
    onPrintDraft: (Order) -> Unit,
    onSaveAndPrint: (Order) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customerName by remember { mutableStateOf("") }
    var storeName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("COD") }
    var paymentExpanded by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val quantities = remember { mutableStateMapOf<Int, Int>() }

    val selectedItems = products.mapNotNull { product ->
        val qty = quantities[product.id] ?: 0
        if (qty > 0) {
            OrderItem(
                id = product.id,
                productId = product.id,
                productName = "${product.name} (${product.variant})",
                qty = qty,
                unitPrice = product.price,
                unitBuyPrice = product.buyPrice,
                litersPerUnit = product.liters,
                subtotal = qty * product.price,
                buySubtotal = qty * product.buyPrice
            )
        } else null
    }
    val totalLiters = selectedItems.sumOf { it.qty * it.litersPerUnit }
    val totalAmount = selectedItems.sumOf { it.subtotal }
    val totalBuyAmount = selectedItems.sumOf { it.buySubtotal }

    fun buildDraftOrder(): Order? {
        val cleanName = customerName.trim()
        if (cleanName.isEmpty()) {
            validationError = "Nama pelanggan wajib diisi."
            return null
        }
        if (selectedItems.isEmpty()) {
            validationError = "Pilih minimal 1 produk minyak goreng."
            return null
        }
        validationError = null
        return Order(
            id = 0,
            orderCode = "ORD-${Formatters.todayIsoDate().replace("-", "").takeLast(6)}",
            customerName = cleanName,
            storeName = storeName.trim(),
            phone = phone.trim(),
            address = address.trim(),
            paymentMethod = paymentMethod,
            notes = notes.trim(),
            totalLiters = totalLiters,
            totalAmount = totalAmount,
            totalBuyAmount = totalBuyAmount,
            status = "baru",
            createdAt = Formatters.nowUtcTimestamp(),
            items = selectedItems
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Text(
                text = "Form Order Minyak Goreng",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Isi pesanan lalu simpan atau langsung cetak nota 58mm.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = customerName,
                onValueChange = { customerName = it },
                label = { Text("Nama Pelanggan *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_order_customer_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text("Nama Toko") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("form_order_store_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("No. HP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("form_order_phone_input")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Alamat Pengiriman") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_order_address_input")
            )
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
                        .testTag("form_order_payment_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = paymentExpanded,
                    onDismissRequest = { paymentExpanded = false }
                ) {
                    paymentOptions.forEach { method ->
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
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan (Opsional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_order_notes_input")
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Pilih Produk *",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (products.isEmpty()) {
                Text(
                    text = "Daftar produk kosong. Tambahkan produk di tab Produk terlebih dahulu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    products.forEach { product ->
                        val qty = quantities[product.id] ?: 0
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (qty > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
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
                                    Text(
                                        text = "${Formatters.formatLiters(product.liters)} L · ${Formatters.formatRupiah(product.price)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (qty > 0) quantities[product.id] = qty - 1
                                        },
                                        modifier = Modifier.testTag("form_order_dec_${product.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Remove,
                                            contentDescription = "Kurangi jumlah"
                                        )
                                    }
                                    Text(
                                        text = "$qty",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    IconButton(
                                        onClick = { quantities[product.id] = qty + 1 },
                                        modifier = Modifier.testTag("form_order_inc_${product.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = "Tambah jumlah"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total (${Formatters.formatLiters(totalLiters)} L)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = Formatters.formatRupiah(totalAmount),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            if (validationError != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusDanger
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        buildDraftOrder()?.let { onPrintDraft(it) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("form_order_print_58mm_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Print,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nota 58mm")
                }
                Button(
                    onClick = {
                        buildDraftOrder()?.let { onSaveAndPrint(it) }
                    },
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("form_order_save_and_print_button")
                ) {
                    Text("Simpan & Cetak")
                }
            }
        }
    }
}

@Composable
fun Receipt58mmPreviewDialog(
    order: Order,
    reportTitle: String = Receipt58mmPrinter.DEFAULT_REPORT_TITLE,
    orderHeader: String = Receipt58mmPrinter.DEFAULT_ORDER_HEADER,
    orderFooter: String = Receipt58mmPrinter.DEFAULT_ORDER_FOOTER,
    onDismiss: () -> Unit,
    onPrint58mm: () -> Unit,
    onShareText: () -> Unit
) {
    val lines = remember(order, reportTitle, orderHeader, orderFooter) {
        Receipt58mmPrinter.buildReceiptLines(order, reportTitle, orderHeader, orderFooter)
    }
    ReceiptLinesPreviewDialog(
        lines = lines,
        title = "Preview Nota 58mm",
        onDismiss = onDismiss,
        onPrint58mm = onPrint58mm,
        onShareText = onShareText
    )
}

@Composable
fun ReceiptLinesPreviewDialog(
    lines: List<ReceiptLine>,
    title: String = "Preview Nota 58mm",
    subtitle: String = "Ukuran kertas thermal 58mm (32 kolom)",
    onDismiss: () -> Unit,
    onPrint58mm: () -> Unit,
    onShareText: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Tutup")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFFFFDF9),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        lines.forEach { line ->
                            when {
                                line.isDoubleDivider -> {
                                    DashedReceiptDivider(
                                        isDouble = true,
                                        color = Color(0xFF374151),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                    )
                                }
                                line.isDivider -> {
                                    DashedReceiptDivider(
                                        isDouble = false,
                                        color = Color(0xFF6B7280),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                    )
                                }
                                line.leftText != null && line.rightText != null -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = line.leftText,
                                            fontFamily = RobotoMonoFontFamily,
                                            fontSize = if (line.large) 11.5.sp else 10.5.sp,
                                            lineHeight = if (line.large) 15.sp else 14.sp,
                                            fontWeight = if (line.bold) FontWeight.Bold else FontWeight.Normal,
                                            color = Color(0xFF111827),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        )
                                        Text(
                                            text = line.rightText,
                                            fontFamily = RobotoMonoFontFamily,
                                            fontSize = if (line.large) 11.5.sp else 10.5.sp,
                                            lineHeight = if (line.large) 15.sp else 14.sp,
                                            fontWeight = if (line.bold) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = TextAlign.End,
                                            color = Color(0xFF111827),
                                            softWrap = false,
                                            maxLines = 1
                                        )
                                    }
                                }
                                else -> {
                                    Text(
                                        text = line.text,
                                        fontFamily = RobotoMonoFontFamily,
                                        fontSize = if (line.large) 12.sp else 10.5.sp,
                                        lineHeight = if (line.large) 15.5.sp else 14.sp,
                                        fontWeight = if (line.bold) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = if (line.align == ReceiptAlign.CENTER) TextAlign.Center else TextAlign.Start,
                                        color = Color(0xFF111827),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onShareText,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_receipt_text_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan")
                    }
                    Button(
                        onClick = onPrint58mm,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("print_receipt_58mm_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Print,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cetak 58mm")
                    }
                }
            }
        }
    }
}

@Composable
private fun DashedReceiptDivider(
    isDouble: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.height(if (isDouble) 6.dp else 2.dp)
    ) {
        val strokePx = 1.dp.toPx()
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
        if (isDouble) {
            drawLine(
                color = color,
                start = Offset(0f, strokePx),
                end = Offset(size.width, strokePx),
                strokeWidth = strokePx,
                pathEffect = dashEffect
            )
            val bottomY = size.height - strokePx
            drawLine(
                color = color,
                start = Offset(0f, bottomY),
                end = Offset(size.width, bottomY),
                strokeWidth = strokePx,
                pathEffect = dashEffect
            )
        } else {
            val midY = size.height / 2f
            drawLine(
                color = color,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = strokePx,
                pathEffect = dashEffect
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeFilterDialog(
    title: String,
    confirmTag: String = "confirm_filter_date_button",
    onDismiss: () -> Unit,
    onConfirm: (startIso: String, endIso: String) -> Unit
) {
    val dateRangePickerState = rememberDateRangePickerState()

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = dateRangePickerState.selectedStartDateMillis != null,
                onClick = {
                    val startMillis = dateRangePickerState.selectedStartDateMillis ?: return@TextButton
                    val endMillis = dateRangePickerState.selectedEndDateMillis ?: startMillis
                    val startIso = Formatters.millisToIsoDateUtc(startMillis)
                    val endIso = Formatters.millisToIsoDateUtc(endMillis)
                    onConfirm(startIso, endIso)
                },
                modifier = Modifier.testTag(confirmTag)
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    ) {
        DateRangePicker(
            state = dateRangePickerState,
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp)
                )
            },
            headline = {
                val startMillis = dateRangePickerState.selectedStartDateMillis
                val endMillis = dateRangePickerState.selectedEndDateMillis
                val text = when {
                    startMillis == null -> "Pilih 1 tanggal atau rentang tanggal"
                    endMillis == null -> Formatters.formatIsoDateIndonesian(Formatters.millisToIsoDateUtc(startMillis))
                    else -> "${Formatters.formatIsoDateIndonesian(Formatters.millisToIsoDateUtc(startMillis))} - ${Formatters.formatIsoDateIndonesian(Formatters.millisToIsoDateUtc(endMillis))}"
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp)
                )
            },
            showModeToggle = true,
            modifier = Modifier.height(460.dp)
        )
    }
}
