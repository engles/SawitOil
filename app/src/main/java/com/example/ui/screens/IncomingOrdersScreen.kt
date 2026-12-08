package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Order
import com.example.ui.MainViewModel
import com.example.ui.theme.AmberDark
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.StatusBaru
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDikirim
import com.example.ui.theme.StatusDiproses
import com.example.ui.theme.StatusSelesai
import com.example.ui.theme.TextSecondary
import com.example.util.Formatters
import com.example.util.Receipt58mmPrinter
import com.example.util.ReceiptAlign

private val orderFilters = listOf(
    "semua" to "Semua",
    "baru" to "Baru",
    "diproses" to "Diproses",
    "dikirim" to "Dikirim",
    "selesai" to "Selesai"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomingOrdersScreen(
    viewModel: MainViewModel
) {
    val state by viewModel.ordersState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedOrder by remember { mutableStateOf<Order?>(null) }
    var receiptOrder by remember { mutableStateOf<Order?>(null) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(orderFilters, key = { it.first }) { (key, label) ->
                FilterChip(
                    selected = state.selectedStatus == key,
                    onClick = { viewModel.selectOrderStatus(key) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("order_filter_$key")
                )
            }
        }

        if (state.orders.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.orders.size} Order",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = { showDeleteAllDialog = true },
                    modifier = Modifier.testTag("delete_all_orders_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = null,
                        tint = StatusDanger,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Hapus Semua Order",
                        color = StatusDanger,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.loadOrders(isPullRefresh = true) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.error != null -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        item {
                            Text(
                                text = state.error ?: "",
                                textAlign = TextAlign.Center,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.loadOrders() },
                                modifier = Modifier.testTag("retry_orders_button")
                            ) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                }
                state.orders.isEmpty() -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        item {
                            Text(
                                text = "Belum ada orderan pada kategori ini.",
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.orders, key = { it.id }) { order ->
                            OrderCard(
                                order = order,
                                onClick = { selectedOrder = order }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedOrder?.let { order ->
        OrderDetailBottomSheet(
            order = order,
            onDismiss = { selectedOrder = null },
            onPrintReceipt = {
                selectedOrder = null
                receiptOrder = order
            },
            onChangeStatus = { nextStatus ->
                selectedOrder = null
                viewModel.changeOrderStatus(order, nextStatus)
            }
        )
    }

    receiptOrder?.let { order ->
        Receipt58mmPreviewDialog(
            order = order,
            onDismiss = { receiptOrder = null },
            onPrint58mm = {
                Receipt58mmPrinter.printOrderReceipt58mm(context, order)
            },
            onShareText = {
                Receipt58mmPrinter.shareOrderReceiptText(context, order)
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text("Hapus Semua Order?") },
            text = { Text("Seluruh data orderan masuk akan dihapus permanen. Lanjutkan?") },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    onClick = {
                        showDeleteAllDialog = false
                        viewModel.deleteAllOrders()
                    },
                    modifier = Modifier.testTag("confirm_delete_all_orders")
                ) {
                    Text(stringResource(R.string.action_delete_all))
                }
            }
        )
    }
}

@Composable
private fun OrderCard(
    order: Order,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("order_card_${order.id}"),
        shape = shape,
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = order.orderCode,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = order.status.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = orderStatusColor(order.status)
                )
            }
            val formattedDateTime = remember(order.createdAt) {
                Formatters.formatOrderDateTime(order.createdAt)
            }
            if (formattedDateTime.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formattedDateTime,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.testTag("order_datetime_${order.id}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (order.storeName.isNotEmpty()) {
                    "${order.customerName} (${order.storeName})"
                } else order.customerName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${Formatters.formatLiters(order.totalLiters)} Liter · ${order.paymentMethod}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.formatRupiah(order.totalAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Ketuk untuk proses →",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberDark
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun OrderDetailBottomSheet(
    order: Order,
    onDismiss: () -> Unit,
    onPrintReceipt: () -> Unit,
    onChangeStatus: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = order.orderCode,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = order.status.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = orderStatusColor(order.status)
                )
            }
            val detailDateTime = remember(order.createdAt) {
                Formatters.formatOrderDateTime(order.createdAt)
            }
            if (detailDateTime.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = detailDateTime,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.testTag("order_detail_datetime")
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = buildString {
                    append(order.customerName)
                    if (order.storeName.isNotEmpty()) append(" • ${order.storeName}")
                },
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "HP: ${order.phone} · ${order.paymentMethod}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = order.address,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            if (order.notes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Catatan: ${order.notes}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = CardBorder)
            Text(
                text = "Rincian Produk",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            order.items.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${item.productName} x${item.qty}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = Formatters.formatRupiah(item.subtotal),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = CardBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total (${Formatters.formatLiters(order.totalLiters)} L)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = Formatters.formatRupiah(order.totalAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (order.status) {
                    "baru" -> Button(
                        onClick = { onChangeStatus("diproses") },
                        modifier = Modifier.testTag("order_action_diproses")
                    ) {
                        Text("Proses Order")
                    }
                    "diproses" -> Button(
                        onClick = { onChangeStatus("dikirim") },
                        modifier = Modifier.testTag("order_action_dikirim")
                    ) {
                        Text("Kirim Sekarang")
                    }
                    "dikirim" -> Button(
                        onClick = { onChangeStatus("selesai") },
                        modifier = Modifier.testTag("order_action_selesai")
                    ) {
                        Text("Tandai Selesai")
                    }
                }
                if (order.status != "selesai" && order.status != "dibatalkan") {
                    OutlinedButton(
                        onClick = { onChangeStatus("dibatalkan") },
                        modifier = Modifier.testTag("order_action_dibatalkan")
                    ) {
                        Text("Batalkan")
                    }
                }
                OutlinedButton(
                    onClick = onPrintReceipt,
                    modifier = Modifier.testTag("order_action_print_58mm")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Print,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cetak Nota 58mm")
                }
            }
        }
    }
}

@Composable
private fun Receipt58mmPreviewDialog(
    order: Order,
    onDismiss: () -> Unit,
    onPrint58mm: () -> Unit,
    onShareText: () -> Unit
) {
    val lines = remember(order) { Receipt58mmPrinter.buildReceiptLines(order) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CardSurface,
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
                    Column {
                        Text(
                            text = "Pratinjau Nota 58mm",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ukuran kertas thermal 58mm (32 kolom)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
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
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        lines.forEach { line ->
                            Text(
                                text = line.text,
                                fontFamily = FontFamily.Monospace,
                                fontSize = if (line.large) 13.sp else 11.5.sp,
                                lineHeight = if (line.large) 17.sp else 15.sp,
                                fontWeight = if (line.bold) FontWeight.Bold else FontWeight.Normal,
                                textAlign = if (line.align == ReceiptAlign.CENTER) TextAlign.Center else TextAlign.Start,
                                color = Color(0xFF111827),
                                modifier = Modifier.fillMaxWidth()
                            )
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

private fun orderStatusColor(status: String): Color = when (status) {
    "baru" -> StatusBaru
    "diproses" -> StatusDiproses
    "dikirim" -> StatusDikirim
    "selesai" -> StatusSelesai
    else -> StatusDanger
}
