package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.OrderReport
import com.example.ui.MainViewModel
import com.example.ui.ShippedVariantSummary
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSelesai
import com.example.util.Formatters

private val reportPeriods = listOf(
    "hari_ini" to "Hari Ini",
    "minggu_ini" to "7 Hari",
    "bulan_ini" to "Bulan Ini",
    "semua" to "Semua"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderReportScreen(
    viewModel: MainViewModel
) {
    val state by viewModel.reportsState.collectAsStateWithLifecycle()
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

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.loadReports(isPullRefresh = true) },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(reportPeriods, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = !isCustomDate && state.period == key,
                            onClick = { viewModel.selectReportPeriod(key) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("report_period_$key")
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
                            modifier = Modifier.testTag("report_filter_date_button")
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
                                modifier = Modifier.testTag("change_date_filter_button")
                            ) {
                                Text("Ubah")
                            }
                            IconButton(
                                onClick = { viewModel.selectReportPeriod("semua") },
                                modifier = Modifier.testTag("clear_date_filter_button")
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

            when {
                state.isLoading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                state.error != null -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = state.error ?: "",
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { viewModel.loadReports() },
                                modifier = Modifier.testTag("retry_reports_button")
                            ) {
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                }
                state.report != null -> {
                    val report = state.report!!
                    item { ReportMetricsGrid(report) }
                    item { ProfitSummaryCard(report) }
                    item { ShippedVariantCard(state.shippedVariants) }
                    item { PaymentBreakdownCard(report) }
                    item { SetoranRecapCard(report) }
                }
            }
        }
    }

    if (showDatePicker) {
        ReportDateRangePickerDialog(
            onDismiss = { showDatePicker = false },
            onConfirm = { startIso, endIso ->
                showDatePicker = false
                viewModel.selectReportDateRange(startIso, endIso)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportDateRangePickerDialog(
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
                modifier = Modifier.testTag("confirm_report_date_button")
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
                    text = "Filter Tanggal Laporan",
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

@Composable
private fun ReportMetricsGrid(report: OrderReport) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                title = "Total Omzet (Harga Jual)",
                value = Formatters.formatRupiah(report.totalRevenue),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                title = "Total Volume",
                value = "${Formatters.formatLiters(report.totalLiters)} Liter",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                title = "Jumlah Order",
                value = "${report.totalOrders} Transaksi",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                title = "Belum Disetor (Harga Beli)",
                value = Formatters.formatRupiah(report.belumDisetor),
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun ProfitSummaryCard(report: OrderReport) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Laba Order Selesai (Jual - Beli)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = Formatters.formatRupiah(report.completedProfit),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (report.completedProfit >= 0) StatusSelesai else StatusDanger
            )
        }
    }
}

@Composable
private fun ShippedVariantCard(variants: List<ShippedVariantSummary>) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_shipped_variants_card"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Stok Barang Terkirim per Varian Kemasan",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Rekap order berstatus Dikirim & Selesai",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (variants.isEmpty()) {
                Text(
                    text = "Belum ada barang terkirim pada periode ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                variants.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.variantLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (item.remainingStock != null) {
                                Text(
                                    text = "Sisa stok katalog: ${item.remainingStock} unit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${item.totalQty} Unit",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${Formatters.formatLiters(item.totalLiters)} Liter",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outline
                )
                val totalQty = variants.sumOf { it.totalQty }
                val totalLiters = variants.sumOf { it.totalLiters }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Terkirim",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$totalQty Unit · ${Formatters.formatLiters(totalLiters)} Liter",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentBreakdownCard(report: OrderReport) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Rincian Metode Pembayaran",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (report.paymentBreakdown.isEmpty()) {
                Text(
                    text = "Belum ada transaksi pada periode ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                report.paymentBreakdown.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.method,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = Formatters.formatRupiah(item.amount),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetoranRecapCard(report: OrderReport) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Rekapitulasi Setoran Kas",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            RecapRow(
                label = "Omzet Order Selesai (Harga Jual)",
                value = Formatters.formatRupiah(report.completedRevenue)
            )
            RecapRow(
                label = "Wajib Setor (Harga Beli)",
                value = Formatters.formatRupiah(report.completedBuyAmount)
            )
            RecapRow(
                label = "Laba (Jual - Beli)",
                value = Formatters.formatRupiah(report.completedProfit),
                valueColor = if (report.completedProfit >= 0) StatusSelesai else StatusDanger,
                boldValue = true
            )
            RecapRow(
                label = "Setoran Terverifikasi",
                value = Formatters.formatRupiah(report.totalSetoranVerified),
                valueColor = StatusSelesai
            )
            RecapRow(
                label = "Menunggu Verifikasi",
                value = Formatters.formatRupiah(report.totalSetoranPending),
                valueColor = AmberPrimary
            )
        }
    }
}

@Composable
private fun RecapRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    boldValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}
