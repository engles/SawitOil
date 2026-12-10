package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Order
import com.example.data.model.Setoran
import com.example.ui.MainViewModel
import com.example.ui.components.DateRangeFilterDialog
import com.example.ui.components.ReceiptLinesPreviewDialog
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.DarkBannerSurface
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSelesai
import com.example.util.Formatters
import com.example.util.Receipt58mmPrinter

private val setoranMethods = listOf(
    "Tunai" to "Tunai ke Kasir",
    "Transfer BCA" to "Transfer BCA",
    "Transfer BRI" to "Transfer BRI",
    "QRIS" to "QRIS"
)

private val setoranPeriods = listOf(
    "hari_ini" to "Hari Ini",
    "minggu_ini" to "7 Hari",
    "bulan_ini" to "Bulan Ini",
    "semua" to "Semua"
)

private enum class SetoranViewFilter(val key: String, val label: String) {
    ALL("semua", "Semua"),
    PER_ORDER("per_order", "Per Order / Transaksi"),
    HISTORY("riwayat", "Riwayat Setoran")
}

private data class SetoranDraft(
    val amount: Int,
    val referenceNo: String = "",
    val notes: String = ""
)

private sealed interface SetoranPrintTarget {
    data class Deposit(val setoran: Setoran) : SetoranPrintTarget
    data class OrderStatus(val order: Order, val matchedSetorans: List<Setoran>) : SetoranPrintTarget
    data object Summary : SetoranPrintTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetoranScreen(
    viewModel: MainViewModel
) {
    val state by viewModel.setoranState.collectAsStateWithLifecycle()
    val isAdminLoggedIn by viewModel.isAdminLoggedIn.collectAsStateWithLifecycle()
    val printReportTitle by viewModel.printReportTitle.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var activeFilter by remember { mutableStateOf(SetoranViewFilter.ALL) }
    var draftToCreate by remember { mutableStateOf<SetoranDraft?>(null) }
    var setoranToDelete by remember { mutableStateOf<Setoran?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var printTarget by remember { mutableStateOf<SetoranPrintTarget?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val isCustomDate = state.startDateIso != null && state.endDateIso != null
    val customDateLabel = remember(state.startDateIso, state.endDateIso) {
        val start = state.startDateIso
        val end = state.endDateIso
        when {
            start == null || end == null -> "Pilih Tanggal"
            start == end -> Formatters.formatIsoDateIndonesian(start)
            else -> "${Formatters.formatIsoDateIndonesian(start)} - ${Formatters.formatIsoDateIndonesian(end)}"
        }
    }

    val orderMatchedSetorans = remember(state.completedOrders, state.list) {
        state.completedOrders.associate { order ->
            val matched = state.list.filter { s ->
                order.orderCode.isNotBlank() && (
                    s.referenceNo.contains(order.orderCode, ignoreCase = true) ||
                        s.notes.contains(order.orderCode, ignoreCase = true)
                    )
            }
            order.id to matched
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    draftToCreate = SetoranDraft(amount = state.belumDisetor)
                },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Buat Setoran") },
                modifier = Modifier.testTag("fab_create_setoran")
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.loadSetoran(isPullRefresh = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 90.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(setoranPeriods, key = { it.first }) { (key, label) ->
                                FilterChip(
                                    selected = !isCustomDate && state.period == key,
                                    onClick = { viewModel.selectSetoranPeriod(key) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("setoran_period_$key")
                                )
                            }
                            item(key = "custom_date") {
                                FilterChip(
                                    selected = isCustomDate,
                                    onClick = { showDatePicker = true },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.DateRange,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    label = { Text(if (isCustomDate) customDateLabel else "Pilih Tanggal") },
                                    modifier = Modifier.testTag("setoran_filter_date_button")
                                )
                            }
                        }
                    }

                    if (isCustomDate) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DateRange,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Tanggal: $customDateLabel (WIB)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    TextButton(
                                        onClick = { showDatePicker = true },
                                        modifier = Modifier.testTag("setoran_change_date_filter_button")
                                    ) {
                                        Text("Ubah")
                                    }
                                    IconButton(
                                        onClick = { viewModel.selectSetoranPeriod("semua") },
                                        modifier = Modifier.testTag("setoran_clear_date_filter_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Reset filter tanggal",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = DarkBannerSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Tagihan Setoran Belum Disetor (Basis Harga Beli)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = Formatters.formatRupiah(state.belumDisetor),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Total wajib setor order selesai: ${Formatters.formatRupiah(state.completedBuyAmount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.6f)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val totalSudahDisetor = state.totalSetoranVerified + state.totalSetoranPending
                                val sudahDisetorText = if (state.totalSetoranPending > 0) {
                                    "Total sudah disetor: ${Formatters.formatRupiah(totalSudahDisetor)} (Terverifikasi: ${Formatters.formatRupiah(state.totalSetoranVerified)})"
                                } else {
                                    "Total sudah disetor: ${Formatters.formatRupiah(totalSudahDisetor)}"
                                }
                                Text(
                                    text = sudahDisetorText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF86EFAC),
                                    modifier = Modifier.testTag("setoran_total_sudah_disetor")
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { printTarget = SetoranPrintTarget.Summary },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    modifier = Modifier.testTag("print_setoran_summary_58mm")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Print,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cetak Rekap 58mm")
                                }
                            }
                        }
                    }

                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            items(SetoranViewFilter.entries, key = { it.key }) { filter ->
                                val countSuffix = when (filter) {
                                    SetoranViewFilter.ALL -> ""
                                    SetoranViewFilter.PER_ORDER -> " (${state.completedOrders.size})"
                                    SetoranViewFilter.HISTORY -> " (${state.list.size})"
                                }
                                FilterChip(
                                    selected = activeFilter == filter,
                                    onClick = { activeFilter = filter },
                                    label = { Text("${filter.label}$countSuffix") },
                                    modifier = Modifier.testTag("setoran_filter_${filter.key}")
                                )
                            }
                        }
                    }

                    if (activeFilter == SetoranViewFilter.ALL || activeFilter == SetoranViewFilter.PER_ORDER) {
                        item {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Setoran per Order / Transaksi",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${state.completedOrders.size} Order Selesai",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (state.completedOrders.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Belum ada order selesai untuk disetor.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(state.completedOrders, key = { "order_${it.id}" }) { order ->
                                val matchedList = orderMatchedSetorans[order.id].orEmpty()
                                val sudahDisetor = matchedList.sumOf { it.amount }
                                val sisaBelumSetor = (order.totalBuyAmount - sudahDisetor).coerceAtLeast(0)
                                OrderSetoranCard(
                                    order = order,
                                    matchedSetorans = matchedList,
                                    onPrint58mm = {
                                        printTarget = SetoranPrintTarget.OrderStatus(order, matchedList)
                                    },
                                    onRecordSetoran = {
                                        draftToCreate = SetoranDraft(
                                            amount = if (sisaBelumSetor > 0) sisaBelumSetor else order.totalBuyAmount,
                                            referenceNo = order.orderCode,
                                            notes = "Setoran ${order.orderCode} - ${order.customerName}"
                                        )
                                    }
                                )
                            }
                        }
                    }

                    if (activeFilter == SetoranViewFilter.ALL || activeFilter == SetoranViewFilter.HISTORY) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Riwayat Setoran",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (isAdminLoggedIn && state.list.isNotEmpty()) {
                                    TextButton(
                                        onClick = { showClearAllDialog = true },
                                        modifier = Modifier.testTag("clear_all_setoran_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteSweep,
                                            contentDescription = null,
                                            tint = StatusDanger,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Bersihkan", color = StatusDanger)
                                    }
                                }
                            }
                        }

                        if (state.list.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "Belum ada data setoran.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(state.list, key = { "setoran_${it.id}" }) { setoran ->
                                SetoranCard(
                                    setoran = setoran,
                                    canDelete = isAdminLoggedIn,
                                    onPrint58mm = { printTarget = SetoranPrintTarget.Deposit(setoran) },
                                    onVerify = { viewModel.verifySetoran(setoran) },
                                    onDelete = { setoranToDelete = setoran }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    draftToCreate?.let { draft ->
        CreateSetoranBottomSheet(
            draft = draft,
            onDismiss = { draftToCreate = null },
            onSubmit = { amount, method, depositorName, referenceNo, notes ->
                draftToCreate = null
                viewModel.createSetoran(amount, method, depositorName, referenceNo, notes)
            }
        )
    }

    setoranToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { setoranToDelete = null },
            title = { Text("Hapus Setoran?") },
            text = {
                Text("Hapus catatan setoran ${item.depositCode} sebesar ${Formatters.formatRupiah(item.amount)}?")
            },
            dismissButton = {
                TextButton(onClick = { setoranToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    onClick = {
                        val target = item
                        setoranToDelete = null
                        viewModel.deleteSetoran(target)
                    },
                    modifier = Modifier.testTag("confirm_delete_setoran")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            }
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Bersihkan Semua Setoran?") },
            text = { Text("Seluruh riwayat setoran akan dihapus permanen. Lanjutkan?") },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    onClick = {
                        showClearAllDialog = false
                        viewModel.clearAllSetoran()
                    },
                    modifier = Modifier.testTag("confirm_clear_all_setoran")
                ) {
                    Text("Bersihkan Semua")
                }
            }
        )
    }
    printTarget?.let { target ->
        val previewTitle = when (target) {
            is SetoranPrintTarget.Deposit -> "Preview Bukti Setoran 58mm"
            is SetoranPrintTarget.OrderStatus -> "Preview Setoran Order 58mm"
            SetoranPrintTarget.Summary -> "Preview Rekap Setoran 58mm"
        }
        val lines = remember(target, state, printReportTitle) {
            when (target) {
                is SetoranPrintTarget.Deposit ->
                    Receipt58mmPrinter.buildSetoranReceiptLines(target.setoran, printReportTitle)
                is SetoranPrintTarget.OrderStatus ->
                    Receipt58mmPrinter.buildOrderSetoranReceiptLines(
                        target.order,
                        target.matchedSetorans,
                        printReportTitle
                    )
                SetoranPrintTarget.Summary ->
                    Receipt58mmPrinter.buildSetoranSummaryReceiptLines(state, printReportTitle)
            }
        }
        val jobName = when (target) {
            is SetoranPrintTarget.Deposit -> "Setoran_${target.setoran.depositCode}_58mm"
            is SetoranPrintTarget.OrderStatus -> "Setoran_${target.order.orderCode}_58mm"
            SetoranPrintTarget.Summary -> "Rekap_Setoran_58mm"
        }
        val shareSubject = when (target) {
            is SetoranPrintTarget.Deposit -> "Bukti Setoran ${target.setoran.depositCode}"
            is SetoranPrintTarget.OrderStatus -> "Setoran Order ${target.order.orderCode}"
            SetoranPrintTarget.Summary -> "Rekap Setoran ${Formatters.todayIsoDate()}"
        }
        ReceiptLinesPreviewDialog(
            lines = lines,
            title = previewTitle,
            onDismiss = { printTarget = null },
            onPrint58mm = {
                Receipt58mmPrinter.printLines58mm(context, lines, jobName)
            },
            onShareText = {
                Receipt58mmPrinter.shareLinesText(context, lines, shareSubject)
            }
        )
    }

    if (showDatePicker) {
        DateRangeFilterDialog(
            title = "Filter Tanggal Setoran",
            confirmTag = "confirm_setoran_date_button",
            onDismiss = { showDatePicker = false },
            onConfirm = { startIso, endIso ->
                showDatePicker = false
                viewModel.selectSetoranDateRange(startIso, endIso)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderSetoranCard(
    order: Order,
    matchedSetorans: List<Setoran>,
    onPrint58mm: () -> Unit,
    onRecordSetoran: () -> Unit
) {
    val profit = order.totalAmount - order.totalBuyAmount
    val sudahDisetor = matchedSetorans.sumOf { it.amount }
    val pendingAmount = matchedSetorans.filter { it.status != "terverifikasi" }.sumOf { it.amount }
    val sisaBelumSetor = (order.totalBuyAmount - sudahDisetor).coerceAtLeast(0)
    val allVerified = matchedSetorans.isNotEmpty() && matchedSetorans.all { it.status == "terverifikasi" }

    val formattedDateTime = remember(order.createdAt) {
        Formatters.formatOrderDateTime(order.createdAt)
    }
    val statusText = when {
        matchedSetorans.isEmpty() -> "BELUM DISETOR"
        sisaBelumSetor == 0 && allVerified -> "TERVERIFIKASI (LUNAS)"
        sisaBelumSetor == 0 -> "MENUNGGU VERIFIKASI"
        else -> "SEBAGIAN DISETOR"
    }
    val statusColor = when {
        matchedSetorans.isEmpty() -> MaterialTheme.colorScheme.onSurfaceVariant
        sisaBelumSetor == 0 && allVerified -> StatusSelesai
        else -> AmberPrimary
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_setoran_card_${order.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor
                )
            }
            if (formattedDateTime.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formattedDateTime,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (order.storeName.isNotEmpty()) {
                    "${order.customerName} (${order.storeName})"
                } else {
                    order.customerName
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${Formatters.formatLiters(order.totalLiters)} Liter · ${order.paymentMethod}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Wajib Setor (Harga Beli)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatRupiah(order.totalBuyAmount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Jual: ${Formatters.formatRupiah(order.totalAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Laba: ${Formatters.formatRupiah(profit)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (profit >= 0) StatusSelesai else StatusDanger
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Sudah Disetor",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatRupiah(sudahDisetor),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (sudahDisetor > 0) StatusSelesai else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("order_setoran_paid_${order.id}")
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Sisa Belum Setor",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatRupiah(sisaBelumSetor),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (sisaBelumSetor > 0) StatusDanger else StatusSelesai,
                                modifier = Modifier.testTag("order_setoran_remaining_${order.id}")
                            )
                        }
                    }
                    if (pendingAmount > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Menunggu verifikasi: ${Formatters.formatRupiah(pendingAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberPrimary
                        )
                    }
                }
            }
            if (matchedSetorans.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Ref: ${matchedSetorans.joinToString(", ") { it.depositCode }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPrint58mm,
                    modifier = Modifier.testTag("print_order_setoran_58mm_${order.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Print,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cetak 58mm")
                }
                if (sisaBelumSetor > 0) {
                    OutlinedButton(
                        onClick = onRecordSetoran,
                        modifier = Modifier.testTag("record_order_setoran_${order.id}")
                    ) {
                        Text(if (sudahDisetor > 0) "Catat Sisa" else "Catat Setoran")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetoranCard(
    setoran: Setoran,
    canDelete: Boolean,
    onPrint58mm: () -> Unit,
    onVerify: () -> Unit,
    onDelete: () -> Unit
) {
    val isVerified = setoran.status == "terverifikasi"
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setoran_card_${setoran.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${setoran.depositCode} · ${setoran.depositDate}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isVerified) "TERVERIFIKASI" else "MENUNGGU",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isVerified) StatusSelesai else AmberPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = Formatters.formatRupiah(setoran.amount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${setoran.depositorName} · ${setoran.method}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (setoran.referenceNo.isNotEmpty()) {
                Text(
                    text = "Ref: ${setoran.referenceNo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (setoran.notes.isNotEmpty()) {
                Text(
                    text = setoran.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPrint58mm,
                    modifier = Modifier.testTag("print_setoran_58mm_${setoran.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Print,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cetak 58mm")
                }
                if (!isVerified) {
                    OutlinedButton(
                        onClick = onVerify,
                        modifier = Modifier.testTag("verify_setoran_${setoran.id}")
                    ) {
                        Text("Verifikasi")
                    }
                }
                if (canDelete) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_setoran_${setoran.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = StatusDanger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_delete), color = StatusDanger)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateSetoranBottomSheet(
    draft: SetoranDraft,
    onDismiss: () -> Unit,
    onSubmit: (amount: Int, method: String, depositorName: String, referenceNo: String, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember(draft) {
        mutableStateOf(if (draft.amount > 0) draft.amount.toString() else "")
    }
    var method by remember { mutableStateOf("Transfer BCA") }
    var methodExpanded by remember { mutableStateOf(false) }
    var depositorName by remember { mutableStateOf("") }
    var referenceNo by remember(draft) { mutableStateOf(draft.referenceNo) }
    var notes by remember(draft) { mutableStateOf(draft.notes) }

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
                text = "Catat Setoran Baru",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Nominal diambil dari harga beli order selesai",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Nominal Setoran - Harga Beli (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setoran_amount_input")
            )
            Spacer(modifier = Modifier.height(12.dp))
            ExposedDropdownMenuBox(
                expanded = methodExpanded,
                onExpandedChange = { methodExpanded = !methodExpanded }
            ) {
                val selectedLabel = setoranMethods.firstOrNull { it.first == method }?.second ?: method
                OutlinedTextField(
                    value = selectedLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Metode Setoran") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                        .testTag("setoran_method_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = methodExpanded,
                    onDismissRequest = { methodExpanded = false }
                ) {
                    setoranMethods.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                method = value
                                methodExpanded = false
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = depositorName,
                onValueChange = { depositorName = it },
                label = { Text("Nama Penyetor / Kurir") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setoran_depositor_input")
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = referenceNo,
                onValueChange = { referenceNo = it },
                label = { Text("No. Referensi / Bukti (Opsional)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setoran_reference_input")
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan Setoran") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setoran_notes_input")
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    val amount = amountText.trim().toIntOrNull() ?: 0
                    val name = depositorName.trim()
                    if (amount > 0 && name.isNotEmpty()) {
                        onSubmit(amount, method, name, referenceNo.trim(), notes.trim())
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_setoran_button")
            ) {
                Text("Simpan Setoran")
            }
        }
    }
}
