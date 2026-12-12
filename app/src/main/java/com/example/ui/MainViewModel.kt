package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ServerPreferences
import com.example.data.model.AppNotification
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.OrderReport
import com.example.data.model.PaymentBreakdown
import com.example.data.model.PosSaleRequest
import com.example.data.model.PosSaleResponse
import com.example.data.model.Product
import com.example.data.model.Setoran
import com.example.data.remote.SawitApiService
import com.example.service.OrderMonitorService
import com.example.service.OrderNotificationWorker
import com.example.util.Formatters
import com.example.util.NotificationHelper
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AdminTab(val index: Int) {
    ORDERS(0),
    REPORTS(1),
    SETORAN(2),
    PRODUCTS(3)
}

data class OrdersUiState(
    val selectedStatus: String = "semua",
    val orders: List<Order> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null
)

data class ShippedVariantSummary(
    val variantLabel: String,
    val totalQty: Int,
    val totalLiters: Double,
    val remainingStock: Int?
)

data class ReportsUiState(
    val period: String = "semua",
    val startDateIso: String? = null,
    val endDateIso: String? = null,
    val report: OrderReport? = null,
    val shippedVariants: List<ShippedVariantSummary> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null
)

data class SetoranUiState(
    val period: String = "semua",
    val startDateIso: String? = null,
    val endDateIso: String? = null,
    val list: List<Setoran> = emptyList(),
    val completedOrders: List<Order> = emptyList(),
    val belumDisetor: Int = 0,
    val completedBuyAmount: Int = 0,
    val totalSetoranVerified: Int = 0,
    val totalSetoranPending: Int = 0,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null
)

data class ProductsUiState(
    val products: List<Product> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = ServerPreferences(application)
    private val api = SawitApiService()

    private val _activeTab = MutableStateFlow(AdminTab.ORDERS)
    val activeTab: StateFlow<AdminTab> = _activeTab.asStateFlow()

    private val _baseUrl = MutableStateFlow(SawitApiService.DEFAULT_BASE_URL)
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    private val _salesApiKey = MutableStateFlow("")
    val salesApiKey: StateFlow<String> = _salesApiKey.asStateFlow()

    private val _posCashierName = MutableStateFlow(ServerPreferences.DEFAULT_POS_CASHIER)
    val posCashierName: StateFlow<String> = _posCashierName.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    private val _ordersState = MutableStateFlow(OrdersUiState())
    val ordersState: StateFlow<OrdersUiState> = _ordersState.asStateFlow()

    private val _reportsState = MutableStateFlow(ReportsUiState())
    val reportsState: StateFlow<ReportsUiState> = _reportsState.asStateFlow()

    private val _setoranState = MutableStateFlow(SetoranUiState())
    val setoranState: StateFlow<SetoranUiState> = _setoranState.asStateFlow()

    private val _productsState = MutableStateFlow(ProductsUiState())
    val productsState: StateFlow<ProductsUiState> = _productsState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _isAdminLoggedIn = MutableStateFlow(false)
    val isAdminLoggedIn: StateFlow<Boolean> = _isAdminLoggedIn.asStateFlow()

    private val _adminUsername = MutableStateFlow<String?>(null)
    val adminUsername: StateFlow<String?> = _adminUsername.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(false)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _printReportTitle = MutableStateFlow(ServerPreferences.DEFAULT_PRINT_TITLE)
    val printReportTitle: StateFlow<String> = _printReportTitle.asStateFlow()

    private val _orderReceiptHeader = MutableStateFlow(ServerPreferences.DEFAULT_ORDER_HEADER)
    val orderReceiptHeader: StateFlow<String> = _orderReceiptHeader.asStateFlow()

    private val _orderReceiptFooter = MutableStateFlow(ServerPreferences.DEFAULT_ORDER_FOOTER)
    val orderReceiptFooter: StateFlow<String> = _orderReceiptFooter.asStateFlow()

    private val _isRealtimeMonitorEnabled = MutableStateFlow(true)
    val isRealtimeMonitorEnabled: StateFlow<Boolean> = _isRealtimeMonitorEnabled.asStateFlow()

    private val _openNotificationsRequest = MutableStateFlow(false)
    val openNotificationsRequest: StateFlow<Boolean> = _openNotificationsRequest.asStateFlow()

    private var lastSeenNotifId = 0
    private var locallyReadNotifIds: Set<Int> = emptySet()
    private var cachedSetoranList: List<Setoran> = emptyList()
    private var cachedCompletedOrders: List<Order> = emptyList()
    private var cachedSetoranAllReport: OrderReport? = null
    private var hasLoadedSetoranOnce = false

    companion object {
        private const val DEFAULT_ADMIN_USER = "admin"
        private const val DEFAULT_ADMIN_PASS = "admin"
    }

    fun loginAdmin(username: String, password: String): Boolean {
        val cleanUser = username.trim()
        return if (cleanUser == DEFAULT_ADMIN_USER && password == DEFAULT_ADMIN_PASS) {
            _isAdminLoggedIn.value = true
            _adminUsername.value = cleanUser
            _snackbarEvents.tryEmit("Login admin berhasil ($cleanUser)")
            true
        } else {
            false
        }
    }

    fun logoutAdmin() {
        _isAdminLoggedIn.value = false
        _adminUsername.value = null
        _snackbarEvents.tryEmit("Anda telah keluar dari sesi admin")
    }

    init {
        viewModelScope.launch {
            val savedDark = preferences.isDarkThemeFlow.first()
            _isDarkTheme.value = savedDark

            val savedTitle = preferences.printReportTitleFlow.first()
            _printReportTitle.value = savedTitle

            val savedOrderHeader = preferences.orderReceiptHeaderFlow.first()
            _orderReceiptHeader.value = savedOrderHeader

            val savedOrderFooter = preferences.orderReceiptFooterFlow.first()
            _orderReceiptFooter.value = savedOrderFooter

            locallyReadNotifIds = preferences.readNotificationIdsFlow.first()
            lastSeenNotifId = preferences.lastNotifiedIdFlow.first()

            val savedMonitor = preferences.isRealtimeMonitorEnabledFlow.first()
            _isRealtimeMonitorEnabled.value = savedMonitor

            val savedUrl = preferences.baseUrlFlow.first()
            _baseUrl.value = savedUrl
            api.updateBaseUrl(savedUrl)

            val savedSalesApiKey = preferences.salesApiKeyFlow.first()
            _salesApiKey.value = savedSalesApiKey

            val savedCashierName = preferences.posCashierNameFlow.first()
            _posCashierName.value = savedCashierName

            OrderNotificationWorker.schedule(getApplication())
            if (savedMonitor && NotificationHelper.hasNotificationPermission(getApplication())) {
                OrderMonitorService.start(getApplication())
            }

            pollNotifications(initial = lastSeenNotifId == 0)
            loadOrders()
            loadReports()
            loadSetoran()
            loadProducts()

            launch {
                while (isActive) {
                    delay(8_000)
                    pollNotifications(initial = false)
                }
            }

            launch {
                while (isActive) {
                    delay(10_000)
                    loadOrders(silent = true)
                }
            }
        }
    }

    fun toggleTheme() {
        val next = !_isDarkTheme.value
        _isDarkTheme.value = next
        viewModelScope.launch {
            preferences.saveDarkTheme(next)
        }
    }

    fun toggleRealtimeMonitor() {
        val next = !_isRealtimeMonitorEnabled.value
        _isRealtimeMonitorEnabled.value = next
        viewModelScope.launch {
            preferences.saveRealtimeMonitorEnabled(next)
        }
        if (next) {
            OrderNotificationWorker.schedule(getApplication())
            OrderMonitorService.start(getApplication())
            _snackbarEvents.tryEmit("Notifikasi latar belakang aktif")
        } else {
            OrderMonitorService.stop(getApplication())
            _snackbarEvents.tryEmit("Monitor real-time dimatikan (cek berkala tetap aktif)")
        }
    }

    fun requestOpenNotificationsSheet() {
        _openNotificationsRequest.value = true
        pollNotifications(initial = false)
    }

    fun consumeOpenNotificationsRequest() {
        _openNotificationsRequest.value = false
    }

    fun updateReceiptSettings(rawTitle: String, rawHeader: String, rawFooter: String) {
        val cleanTitle = rawTitle.trim().ifEmpty { ServerPreferences.DEFAULT_PRINT_TITLE }
        val cleanHeader = rawHeader.trim().ifEmpty { ServerPreferences.DEFAULT_ORDER_HEADER }
        val cleanFooter = rawFooter.trim().ifEmpty { ServerPreferences.DEFAULT_ORDER_FOOTER }
        _printReportTitle.value = cleanTitle
        _orderReceiptHeader.value = cleanHeader
        _orderReceiptFooter.value = cleanFooter
        viewModelScope.launch {
            preferences.saveReceiptSettings(
                title = cleanTitle,
                header = cleanHeader,
                footer = cleanFooter
            )
            _snackbarEvents.tryEmit("Pengaturan judul, header, dan footer nota disimpan")
        }
    }

    fun updatePosCashierName(rawName: String) {
        val clean = rawName.trim().ifEmpty { ServerPreferences.DEFAULT_POS_CASHIER }
        _posCashierName.value = clean
        viewModelScope.launch {
            preferences.savePosCashierName(clean)
            _snackbarEvents.tryEmit("Kasir / Sales POS disimpan: $clean")
        }
    }

    fun selectTab(tab: AdminTab) {
        _activeTab.value = tab
        when (tab) {
            AdminTab.ORDERS -> loadOrders(silent = _ordersState.value.orders.isNotEmpty())
            AdminTab.REPORTS -> loadReports(silent = _reportsState.value.report != null)
            AdminTab.SETORAN -> loadSetoran(silent = _setoranState.value.list.isNotEmpty())
            AdminTab.PRODUCTS -> loadProducts(silent = _productsState.value.products.isNotEmpty())
        }
    }

    fun updateServerUrl(rawUrl: String, rawSalesApiKey: String = _salesApiKey.value) {
        viewModelScope.launch {
            val clean = SawitApiService.sanitizeUrl(rawUrl)
            val cleanKey = rawSalesApiKey.trim()
            preferences.saveBaseUrl(clean)
            preferences.saveSalesApiKey(cleanKey)
            preferences.resetLastNotifiedId()
            api.updateBaseUrl(clean)
            _baseUrl.value = clean
            _salesApiKey.value = cleanKey
            lastSeenNotifId = 0
            pollNotifications(initial = true)
            loadOrders()
            loadReports()
            loadSetoran()
            loadProducts()
            _snackbarEvents.tryEmit("Pengaturan server disimpan: $clean")
        }
    }

    fun pollNotifications(initial: Boolean = false) {
        viewModelScope.launch {
            try {
                val rawList = api.fetchNotifications()
                val list = rawList.map { n ->
                    if (locallyReadNotifIds.contains(n.id)) n.copy(isRead = true) else n
                }
                if (!initial && list.isNotEmpty()) {
                    val newer = list.filter { it.id > lastSeenNotifId && !it.isRead }
                    newer.forEach { n ->
                        NotificationHelper.showOrderAlert(
                            context = getApplication(),
                            id = n.id,
                            title = n.title,
                            body = n.message
                        )
                    }
                }
                _notifications.value = list
                if (list.isNotEmpty()) {
                    val maxId = list.maxOf { it.id }
                    if (maxId > lastSeenNotifId) {
                        lastSeenNotifId = maxId
                        preferences.saveLastNotifiedId(maxId)
                    }
                }
            } catch (_: Exception) {
                // Abaikan error jaringan sementara saat polling latar belakang
            }
        }
    }

    fun markNotificationRead(notification: AppNotification) {
        if (notification.isRead) return
        locallyReadNotifIds = locallyReadNotifIds + notification.id
        _notifications.update { current ->
            current.map { item ->
                if (item.id == notification.id) item.copy(isRead = true) else item
            }
        }
        viewModelScope.launch {
            preferences.addReadNotificationIds(listOf(notification.id))
            runCatching { api.markNotificationRead(notification.id) }
        }
    }

    fun markAllNotificationsRead() {
        val allIds = _notifications.value.map { it.id }
        if (allIds.isNotEmpty()) {
            locallyReadNotifIds = locallyReadNotifIds + allIds
            _notifications.update { current -> current.map { it.copy(isRead = true) } }
        }
        viewModelScope.launch {
            preferences.addReadNotificationIds(allIds)
            try {
                api.markAllNotificationsRead()
                pollNotifications(initial = true)
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal memperbarui notifikasi")
            }
        }
    }

    // --- ORDERS ---
    fun selectOrderStatus(status: String) {
        _ordersState.update { it.copy(selectedStatus = status) }
        loadOrders()
    }

    fun loadOrders(silent: Boolean = false, isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            val status = _ordersState.value.selectedStatus
            if (!silent) {
                _ordersState.update {
                    it.copy(
                        isLoading = !isPullRefresh,
                        isRefreshing = isPullRefresh,
                        error = null
                    )
                }
            }
            try {
                val data = api.fetchOrders(status)
                _ordersState.update {
                    it.copy(
                        orders = data,
                        isLoading = false,
                        isRefreshing = false,
                        error = null
                    )
                }
            } catch (e: Exception) {
                _ordersState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = if (silent && it.orders.isNotEmpty()) it.error else (e.message ?: "Gagal memuat orderan")
                    )
                }
            }
        }
    }

    fun createOrder(
        draftOrder: Order,
        onSuccess: (Order) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val created = api.createOrder(
                    customerName = draftOrder.customerName,
                    storeName = draftOrder.storeName,
                    phone = draftOrder.phone,
                    address = draftOrder.address,
                    paymentMethod = draftOrder.paymentMethod,
                    notes = draftOrder.notes,
                    items = draftOrder.items,
                    totalLiters = draftOrder.totalLiters,
                    totalAmount = draftOrder.totalAmount,
                    totalBuyAmount = draftOrder.totalBuyAmount
                )
                val resolved = if (created.createdAt.isBlank()) {
                    created.copy(createdAt = draftOrder.createdAt)
                } else created
                _snackbarEvents.tryEmit("Order ${resolved.orderCode} berhasil dibuat")
                loadOrders()
                loadReports(silent = true)
                loadProducts(silent = true)
                onSuccess(resolved)
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal menyimpan order")
            }
        }
    }

    fun submitPosSale(
        request: PosSaleRequest,
        onResult: (Result<Pair<PosSaleResponse, Order>>) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val response = api.addPosSale(request, _salesApiKey.value)
                val productsBySku = _productsState.value.products
                    .filter { it.sku.isNotBlank() }
                    .associateBy { it.sku.trim().uppercase() }
                val productsByName = _productsState.value.products
                    .associateBy { it.name.trim().lowercase() }

                val orderItems = response.items.mapIndexed { idx, respItem ->
                    val matchedProduct = productsBySku[respItem.kodeBarang.trim().uppercase()]
                        ?: productsByName[respItem.namaBarang.trim().lowercase()]
                    val litersUnit = matchedProduct?.liters ?: 1.0
                    val buyUnit = matchedProduct?.buyPrice?.takeIf { it > 0 } ?: respItem.hargaJualStandard
                    val displayName = if (matchedProduct != null) {
                        "${matchedProduct.name} (${matchedProduct.variant})"
                    } else {
                        respItem.namaBarang
                    }
                    OrderItem(
                        id = respItem.saleId.takeIf { it > 0 } ?: (idx + 1),
                        productId = matchedProduct?.id ?: 0,
                        productName = displayName,
                        qty = respItem.qty,
                        unitPrice = respItem.hargaJualLapangan,
                        unitBuyPrice = buyUnit,
                        litersPerUnit = litersUnit,
                        subtotal = respItem.hargaLapangan,
                        buySubtotal = buyUnit * respItem.qty
                    )
                }

                val totalLiters = orderItems.sumOf { it.qty * it.litersPerUnit }
                val totalBuyAmount = orderItems.sumOf { it.buySubtotal }
                val receiptOrder = Order(
                    id = response.orderId,
                    orderCode = response.noTrx,
                    customerName = request.namaToko.trim(),
                    storeName = request.namaToko.trim(),
                    phone = request.phone.trim().ifEmpty { "-" },
                    address = request.address.trim().ifEmpty { "-" },
                    paymentMethod = request.paymentMethod.trim().ifEmpty { "Tunai" },
                    notes = request.notes.trim().ifEmpty { "-" },
                    totalLiters = totalLiters,
                    totalAmount = response.totalHargaLapangan,
                    totalBuyAmount = totalBuyAmount,
                    status = response.orderStatus.ifBlank { "selesai" },
                    createdAt = request.tanggal.trim().ifEmpty { Formatters.todayIsoDate() } + "T" +
                        Formatters.nowUtcTimestamp().substringAfter("T"),
                    items = orderItems
                )

                _snackbarEvents.tryEmit(
                    response.message.ifBlank { "Transaksi ${response.noTrx} berhasil disimpan" }
                )
                loadOrders(silent = true)
                loadReports(silent = true)
                loadSetoran(silent = true)
                loadProducts(silent = true)
                onResult(Result.success(response to receiptOrder))
            } catch (e: Exception) {
                onResult(Result.failure(e))
            }
        }
    }

    fun changeOrderStatus(order: Order, nextStatus: String) {
        viewModelScope.launch {
            try {
                api.updateOrderStatus(order.id, nextStatus)
                _snackbarEvents.tryEmit("${order.orderCode} diubah menjadi $nextStatus")
                loadOrders()
                loadReports(silent = true)
                loadSetoran(silent = true)
            } catch (e: Exception) {
                _snackbarEvents.tryEmit("Error: ${e.message}")
            }
        }
    }

    fun deleteOrder(order: Order) {
        if (!_isAdminLoggedIn.value) {
            _snackbarEvents.tryEmit("Login admin diperlukan untuk menghapus order")
            return
        }
        viewModelScope.launch {
            try {
                api.deleteOrder(order.id)
                _snackbarEvents.tryEmit("Order ${order.orderCode} dihapus")
                loadOrders()
                loadReports(silent = true)
                loadSetoran(silent = true)
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal menghapus order")
            }
        }
    }

    fun deleteAllOrders() {
        if (!_isAdminLoggedIn.value) {
            _snackbarEvents.tryEmit("Login admin diperlukan untuk menghapus semua order")
            return
        }
        viewModelScope.launch {
            try {
                api.deleteAllOrders()
                _snackbarEvents.tryEmit("Semua order berhasil dihapus")
                loadOrders()
                loadReports(silent = true)
                loadSetoran(silent = true)
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal menghapus semua order")
            }
        }
    }

    // --- REPORTS ---
    fun selectReportPeriod(period: String) {
        _reportsState.update {
            it.copy(period = period, startDateIso = null, endDateIso = null)
        }
        loadReports()
    }

    fun selectReportDateRange(startDateIso: String, endDateIso: String) {
        val (start, end) = if (startDateIso <= endDateIso) {
            startDateIso to endDateIso
        } else {
            endDateIso to startDateIso
        }
        _reportsState.update {
            it.copy(period = "custom", startDateIso = start, endDateIso = end)
        }
        loadReports()
    }

    fun loadReports(silent: Boolean = false, isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            val currentState = _reportsState.value
            val period = currentState.period
            val startIso = currentState.startDateIso
            val endIso = currentState.endDateIso
            if (!silent) {
                _reportsState.update {
                    it.copy(
                        isLoading = !isPullRefresh,
                        isRefreshing = isPullRefresh,
                        error = null
                    )
                }
            }
            try {
                val (report, allOrders, products) = coroutineScope {
                    val ordersDeferred = async { api.fetchOrders("semua") }
                    val setoranDeferred = async { api.fetchSetoran() }
                    val productsDeferred = async {
                        runCatching { api.fetchProducts() }.getOrElse { _productsState.value.products }
                    }
                    if (startIso != null && endIso != null) {
                        val orders = ordersDeferred.await()
                        val setoranList = setoranDeferred.await()
                        val built = buildDateFilteredReport(orders, setoranList, startIso, endIso)
                        Triple(built, orders, productsDeferred.await())
                    } else {
                        val reportDeferred = async { api.fetchReports(period) }
                        val baseReport = reportDeferred.await()
                        val setoranList = setoranDeferred.await()
                        val filteredSetoran = if (period == "semua") {
                            setoranList
                        } else {
                            setoranList.filter { s ->
                                matchesPeriodDate(setoranDateIso(s), period, null, null)
                            }
                        }
                        val verifiedAmount = filteredSetoran
                            .filter { it.status == "terverifikasi" }
                            .sumOf { it.amount }
                        val pendingAmount = filteredSetoran
                            .filter { it.status != "terverifikasi" }
                            .sumOf { it.amount }
                        val syncedReport = baseReport.copy(
                            totalSetoranVerified = verifiedAmount,
                            totalSetoranPending = pendingAmount,
                            belumDisetor = maxOf(0, baseReport.completedBuyAmount - verifiedAmount)
                        )
                        Triple(syncedReport, ordersDeferred.await(), productsDeferred.await())
                    }
                }
                val shippedVariants = buildShippedVariantSummaries(
                    allOrders = allOrders,
                    products = products,
                    period = period,
                    startIso = startIso,
                    endIso = endIso
                )
                _reportsState.update {
                    it.copy(
                        report = report,
                        shippedVariants = shippedVariants,
                        isLoading = false,
                        isRefreshing = false,
                        error = null
                    )
                }
            } catch (e: Exception) {
                _reportsState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = if (silent && it.report != null) it.error else (e.message ?: "Gagal memuat laporan")
                    )
                }
            }
        }
    }

    private fun buildShippedVariantSummaries(
        allOrders: List<Order>,
        products: List<Product>,
        period: String,
        startIso: String?,
        endIso: String?
    ): List<ShippedVariantSummary> {
        val todayIso = Formatters.todayIsoDate()
        val weekStartIso = Formatters.isoDateDaysAgoUtc7(6)
        val monthPrefix = todayIso.take(7)

        val shippedOrders = allOrders.filter { order ->
            if (order.status != "dikirim" && order.status != "selesai") return@filter false
            val orderDate = Formatters.orderDateIsoUtc7(order.createdAt)
            when {
                startIso != null && endIso != null -> orderDate != null && orderDate in startIso..endIso
                period == "hari_ini" -> orderDate == todayIso
                period == "minggu_ini" -> orderDate != null && orderDate in weekStartIso..todayIso
                period == "bulan_ini" -> orderDate != null && orderDate.startsWith(monthPrefix)
                else -> true
            }
        }

        val productsById = products.associateBy { it.id }
        val stockByVariantKey = products
            .filter { it.variant.isNotBlank() }
            .groupBy { it.variant.trim().lowercase() }
            .mapValues { (_, list) -> list.sumOf { it.stock } }

        data class Accumulator(
            val displayLabel: String,
            var qty: Int = 0,
            var liters: Double = 0.0
        )

        val grouped = linkedMapOf<String, Accumulator>()
        for (order in shippedOrders) {
            for (item in order.items) {
                val product = productsById[item.productId]
                val rawLabel = when {
                    product != null && product.variant.isNotBlank() -> product.variant.trim()
                    item.litersPerUnit > 0.0 -> "Kemasan ${Formatters.formatLiters(item.litersPerUnit)} Liter"
                    else -> item.productName.ifBlank { "Lainnya" }
                }
                val key = rawLabel.lowercase()
                val acc = grouped.getOrPut(key) { Accumulator(displayLabel = rawLabel) }
                acc.qty += item.qty
                acc.liters += item.qty * item.litersPerUnit
            }
        }

        return grouped.entries
            .map { (key, acc) ->
                ShippedVariantSummary(
                    variantLabel = acc.displayLabel,
                    totalQty = acc.qty,
                    totalLiters = acc.liters,
                    remainingStock = stockByVariantKey[key]
                )
            }
            .sortedByDescending { it.totalQty }
    }

    private fun buildDateFilteredReport(
        allOrders: List<Order>,
        allSetoran: List<Setoran>,
        startIso: String,
        endIso: String
    ): OrderReport {
        val ordersInRange = allOrders.filter { order ->
            val orderDate = Formatters.orderDateIsoUtc7(order.createdAt) ?: return@filter false
            orderDate in startIso..endIso && order.status != "dibatalkan"
        }
        val completedOrders = ordersInRange.filter { it.status == "selesai" }

        val setoranInRange = allSetoran.filter { s ->
            val dateStr = setoranDateIso(s)
            dateStr != null && dateStr in startIso..endIso
        }

        val totalRevenue = ordersInRange.sumOf { it.totalAmount }
        val totalBuyAmount = ordersInRange.sumOf { it.totalBuyAmount }
        val totalLiters = ordersInRange.sumOf { it.totalLiters }
        val completedRevenue = completedOrders.sumOf { it.totalAmount }
        val completedBuyAmount = completedOrders.sumOf { it.totalBuyAmount }
        val completedProfit = completedRevenue - completedBuyAmount
        val totalSetoranVerified = setoranInRange
            .filter { it.status == "terverifikasi" }
            .sumOf { it.amount }
        val totalSetoranPending = setoranInRange
            .filter { it.status != "terverifikasi" }
            .sumOf { it.amount }
        val belumDisetor = maxOf(0, completedBuyAmount - totalSetoranVerified)

        val paymentBreakdown = ordersInRange
            .groupBy { it.paymentMethod.ifBlank { "Lainnya" } }
            .map { (method, list) -> PaymentBreakdown(method = method, amount = list.sumOf { it.totalAmount }) }
            .sortedByDescending { it.amount }

        return OrderReport(
            period = "custom",
            totalOrders = ordersInRange.size,
            totalRevenue = totalRevenue,
            totalBuyAmount = totalBuyAmount,
            totalLiters = totalLiters,
            completedRevenue = completedRevenue,
            completedBuyAmount = completedBuyAmount,
            completedProfit = completedProfit,
            belumDisetor = belumDisetor,
            totalSetoranVerified = totalSetoranVerified,
            totalSetoranPending = totalSetoranPending,
            paymentBreakdown = paymentBreakdown
        )
    }

    // --- SETORAN ---
    fun selectSetoranPeriod(period: String) {
        _setoranState.update {
            it.copy(period = period, startDateIso = null, endDateIso = null)
        }
        if (hasLoadedSetoranOnce) {
            applySetoranFilterToState()
            loadSetoran(silent = true)
        } else {
            loadSetoran()
        }
    }

    fun selectSetoranDateRange(startIso: String, endIso: String) {
        val (start, end) = if (startIso <= endIso) startIso to endIso else endIso to startIso
        _setoranState.update {
            it.copy(period = "custom", startDateIso = start, endDateIso = end)
        }
        if (hasLoadedSetoranOnce) {
            applySetoranFilterToState()
            loadSetoran(silent = true)
        } else {
            loadSetoran()
        }
    }

    fun loadSetoran(silent: Boolean = false, isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _setoranState.update {
                    it.copy(
                        isLoading = !isPullRefresh,
                        isRefreshing = isPullRefresh,
                        error = null
                    )
                }
            }
            try {
                val (list, report, completedOrders) = coroutineScope {
                    val setoranDeferred = async { api.fetchSetoran() }
                    val reportDeferred = async { api.fetchReports("semua") }
                    val ordersDeferred = async { api.fetchOrders("selesai") }
                    Triple(
                        setoranDeferred.await(),
                        reportDeferred.await(),
                        ordersDeferred.await()
                    )
                }
                cachedSetoranList = list
                cachedCompletedOrders = completedOrders
                cachedSetoranAllReport = report
                hasLoadedSetoranOnce = true
                applySetoranFilterToState()
            } catch (e: Exception) {
                _setoranState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = if (silent && (it.list.isNotEmpty() || it.completedOrders.isNotEmpty())) {
                            it.error
                        } else {
                            (e.message ?: "Error memuat setoran")
                        }
                    )
                }
                if (!silent) {
                    _snackbarEvents.tryEmit("Error: ${e.message}")
                }
            }
        }
    }

    private fun applySetoranFilterToState() {
        val current = _setoranState.value
        val period = current.period
        val startIso = current.startDateIso
        val endIso = current.endDateIso
        val isUnfiltered = period == "semua" && startIso == null && endIso == null

        val filteredSetoran = if (isUnfiltered) {
            cachedSetoranList
        } else {
            cachedSetoranList.filter { s ->
                matchesPeriodDate(setoranDateIso(s), period, startIso, endIso)
            }
        }
        val filteredCompletedOrders = if (isUnfiltered) {
            cachedCompletedOrders
        } else {
            cachedCompletedOrders.filter { order ->
                matchesPeriodDate(Formatters.orderDateIsoUtc7(order.createdAt), period, startIso, endIso)
            }
        }

        val allReport = cachedSetoranAllReport
        val completedBuyAmount: Int
        val totalSetoranVerified: Int
        val totalSetoranPending: Int
        val belumDisetor: Int

        if (isUnfiltered && allReport != null) {
            completedBuyAmount = allReport.completedBuyAmount
            totalSetoranVerified = allReport.totalSetoranVerified
            totalSetoranPending = allReport.totalSetoranPending
            belumDisetor = allReport.belumDisetor
        } else {
            completedBuyAmount = filteredCompletedOrders.sumOf { it.totalBuyAmount }
            totalSetoranVerified = filteredSetoran
                .filter { it.status == "terverifikasi" }
                .sumOf { it.amount }
            totalSetoranPending = filteredSetoran
                .filter { it.status != "terverifikasi" }
                .sumOf { it.amount }
            belumDisetor = maxOf(0, completedBuyAmount - totalSetoranVerified)
        }

        _setoranState.update {
            it.copy(
                list = filteredSetoran,
                completedOrders = filteredCompletedOrders,
                belumDisetor = belumDisetor,
                completedBuyAmount = completedBuyAmount,
                totalSetoranVerified = totalSetoranVerified,
                totalSetoranPending = totalSetoranPending,
                isLoading = false,
                isRefreshing = false,
                error = null
            )
        }
    }

    private fun setoranDateIso(setoran: Setoran): String? {
        return setoran.depositDate.trim().take(10).takeIf {
            Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it)
        } ?: Formatters.orderDateIsoUtc7(setoran.createdAt)
    }

    private fun matchesPeriodDate(
        dateIso: String?,
        period: String,
        startIso: String?,
        endIso: String?
    ): Boolean {
        val todayIso = Formatters.todayIsoDate()
        val weekStartIso = Formatters.isoDateDaysAgoUtc7(6)
        val monthPrefix = todayIso.take(7)
        return when {
            startIso != null && endIso != null -> dateIso != null && dateIso in startIso..endIso
            period == "hari_ini" -> dateIso == todayIso
            period == "minggu_ini" -> dateIso != null && dateIso in weekStartIso..todayIso
            period == "bulan_ini" -> dateIso != null && dateIso.startsWith(monthPrefix)
            else -> true
        }
    }

    fun createSetoran(
        amount: Int,
        method: String,
        depositorName: String,
        referenceNo: String,
        notes: String
    ) {
        viewModelScope.launch {
            try {
                api.createSetoran(
                    amount = amount,
                    method = method,
                    depositorName = depositorName,
                    depositDate = Formatters.todayIsoDate(),
                    referenceNo = referenceNo,
                    notes = notes
                )
                _snackbarEvents.tryEmit("Setoran berhasil disimpan")
                loadSetoran()
                loadReports(silent = true)
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal menyimpan setoran")
            }
        }
    }

    fun verifySetoran(setoran: Setoran) {
        viewModelScope.launch {
            try {
                api.verifySetoran(setoran.id)
                _snackbarEvents.tryEmit("${setoran.depositCode} terverifikasi")
                loadSetoran()
                loadReports(silent = true)
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal memverifikasi setoran")
            }
        }
    }

    fun deleteSetoran(setoran: Setoran) {
        if (!_isAdminLoggedIn.value) {
            _snackbarEvents.tryEmit("Login admin diperlukan untuk menghapus setoran")
            return
        }
        viewModelScope.launch {
            try {
                api.deleteSetoran(setoran.id)
                _snackbarEvents.tryEmit("Setoran ${setoran.depositCode} dihapus")
                loadSetoran()
                loadReports(silent = true)
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal menghapus setoran")
            }
        }
    }

    fun clearAllSetoran() {
        if (!_isAdminLoggedIn.value) {
            _snackbarEvents.tryEmit("Login admin diperlukan untuk membersihkan riwayat setoran")
            return
        }
        viewModelScope.launch {
            try {
                api.clearAllSetoran()
                _snackbarEvents.tryEmit("Semua data setoran berhasil dibersihkan")
                loadSetoran()
                loadReports(silent = true)
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal membersihkan semua setoran")
            }
        }
    }

    // --- PRODUCTS ---
    fun loadProducts(silent: Boolean = false, isPullRefresh: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _productsState.update {
                    it.copy(
                        isLoading = !isPullRefresh,
                        isRefreshing = isPullRefresh,
                        error = null
                    )
                }
            }
            try {
                val list = api.fetchProducts()
                _productsState.update {
                    it.copy(
                        products = list,
                        isLoading = false,
                        isRefreshing = false,
                        error = null
                    )
                }
            } catch (e: Exception) {
                _productsState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = if (silent && it.products.isNotEmpty()) it.error else (e.message ?: "Error memuat produk")
                    )
                }
                if (!silent) {
                    _snackbarEvents.tryEmit("Error memuat produk: ${e.message}")
                }
            }
        }
    }

    fun saveProduct(
        existingId: Int?,
        name: String,
        variant: String,
        liters: Double,
        buyPrice: Int,
        price: Int,
        stock: Int,
        category: String,
        sku: String
    ) {
        viewModelScope.launch {
            try {
                if (existingId != null) {
                    api.updateProduct(
                        productId = existingId,
                        name = name,
                        variant = variant,
                        liters = liters,
                        buyPrice = buyPrice,
                        price = price,
                        stock = stock,
                        category = category,
                        sku = sku
                    )
                    _snackbarEvents.tryEmit("$name ($variant) diperbarui")
                } else {
                    api.createProduct(
                        name = name,
                        variant = variant,
                        liters = liters,
                        buyPrice = buyPrice,
                        price = price,
                        stock = stock,
                        category = category,
                        sku = sku
                    )
                    _snackbarEvents.tryEmit("$name ($variant) ditambahkan ke form order")
                }
                loadProducts()
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal menyimpan produk")
            }
        }
    }

    fun deleteProduct(product: Product) {
        if (!_isAdminLoggedIn.value) {
            _snackbarEvents.tryEmit("Login admin diperlukan untuk menghapus produk")
            return
        }
        viewModelScope.launch {
            try {
                api.deleteProduct(product.id)
                _snackbarEvents.tryEmit("${product.name} dihapus")
                loadProducts()
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal menghapus produk")
            }
        }
    }

    fun deleteAllProducts() {
        if (!_isAdminLoggedIn.value) {
            _snackbarEvents.tryEmit("Login admin diperlukan untuk menghapus semua produk")
            return
        }
        viewModelScope.launch {
            try {
                api.deleteAllProducts()
                _snackbarEvents.tryEmit("Semua produk berhasil dihapus")
                loadProducts()
            } catch (e: Exception) {
                _snackbarEvents.tryEmit(e.message ?: "Gagal menghapus semua produk")
            }
        }
    }
}
