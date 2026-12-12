package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.Order
import com.example.service.OrderMonitorService
import com.example.service.OrderNotificationWorker
import com.example.ui.components.OrderFormBottomSheet
import com.example.ui.components.Receipt58mmPreviewDialog
import com.example.ui.screens.IncomingOrdersScreen
import com.example.ui.screens.OrderReportScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.SetoranScreen
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSelesai
import com.example.util.Receipt58mmPrinter

private data class NavTabItem(
    val tab: AdminTab,
    val labelRes: Int,
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navItems = listOf(
    NavTabItem(
        tab = AdminTab.ORDERS,
        labelRes = R.string.tab_orders,
        titleRes = R.string.title_orders,
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_orders"
    ),
    NavTabItem(
        tab = AdminTab.REPORTS,
        labelRes = R.string.tab_reports,
        titleRes = R.string.title_reports,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_reports"
    ),
    NavTabItem(
        tab = AdminTab.SETORAN,
        labelRes = R.string.tab_setoran,
        titleRes = R.string.title_setoran,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_setoran"
    ),
    NavTabItem(
        tab = AdminTab.PRODUCTS,
        labelRes = R.string.tab_products,
        titleRes = R.string.title_products,
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_products"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SawitNiagaApp(
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val baseUrl by viewModel.baseUrl.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val isAdminLoggedIn by viewModel.isAdminLoggedIn.collectAsStateWithLifecycle()
    val adminUsername by viewModel.adminUsername.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val printReportTitle by viewModel.printReportTitle.collectAsStateWithLifecycle()
    val orderReceiptHeader by viewModel.orderReceiptHeader.collectAsStateWithLifecycle()
    val orderReceiptFooter by viewModel.orderReceiptFooter.collectAsStateWithLifecycle()
    val isRealtimeMonitorEnabled by viewModel.isRealtimeMonitorEnabled.collectAsStateWithLifecycle()
    val openNotificationsRequest by viewModel.openNotificationsRequest.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    var showEditPrintTitleDialog by remember { mutableStateOf(false) }
    var showEditOrderHeaderDialog by remember { mutableStateOf(false) }
    var showEditOrderFooterDialog by remember { mutableStateOf(false) }
    var showLoginDialog by remember { mutableStateOf(false) }
    var showOptionMenu by remember { mutableStateOf(false) }
    var showOrderFormSheet by remember { mutableStateOf(false) }
    var menuReceiptOrder by remember { mutableStateOf<Order?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            OrderNotificationWorker.schedule(context)
            if (isRealtimeMonitorEnabled) {
                OrderMonitorService.start(context)
            }
        }
    }

    LaunchedEffect(Unit) {
        OrderNotificationWorker.schedule(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (isRealtimeMonitorEnabled) {
                OrderMonitorService.start(context)
            }
        } else if (isRealtimeMonitorEnabled) {
            OrderMonitorService.start(context)
        }
    }

    LaunchedEffect(openNotificationsRequest) {
        if (openNotificationsRequest) {
            showNotificationsSheet = true
            viewModel.consumeOpenNotificationsRequest()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = activeTab != AdminTab.ORDERS) {
        viewModel.selectTab(AdminTab.ORDERS)
    }

    val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
    val currentTitle = stringResource(navItems.first { it.tab == activeTab }.titleRes)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    navItems.forEach { item ->
                        val selected = activeTab == item.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(item.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes)
                                )
                            },
                            label = { Text(stringResource(item.labelRes)) },
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = currentTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            scrolledContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        actions = {
                            IconButton(
                                onClick = { showNotificationsSheet = true },
                                modifier = Modifier.testTag("notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadCount > 0) {
                                            Badge {
                                                Text("$unreadCount")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Notifications,
                                        contentDescription = "Notifikasi Orderan"
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showServerDialog = true },
                                modifier = Modifier.testTag("server_config_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Dns,
                                    contentDescription = "Pengaturan Server Flask"
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showOptionMenu = true },
                                    modifier = Modifier.testTag("option_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.MoreVert,
                                        contentDescription = "Menu Opsi",
                                        tint = if (isAdminLoggedIn) StatusSelesai else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                DropdownMenu(
                                    expanded = showOptionMenu,
                                    onDismissRequest = { showOptionMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Form Order") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.PostAdd,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showOptionMenu = false
                                            if (productsState.products.isEmpty()) {
                                                viewModel.loadProducts(silent = true)
                                            }
                                            showOrderFormSheet = true
                                        },
                                        modifier = Modifier.testTag("menu_item_form_order")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Edit Judul Nota")
                                                Text(
                                                    text = printReportTitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showOptionMenu = false
                                            showEditPrintTitleDialog = true
                                        },
                                        modifier = Modifier.testTag("menu_item_edit_print_title")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Edit Header Nota Order")
                                                Text(
                                                    text = orderReceiptHeader,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showOptionMenu = false
                                            showEditOrderHeaderDialog = true
                                        },
                                        modifier = Modifier.testTag("menu_item_edit_order_header")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text("Edit Footer Nota Order")
                                                Text(
                                                    text = orderReceiptFooter,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showOptionMenu = false
                                            showEditOrderFooterDialog = true
                                        },
                                        modifier = Modifier.testTag("menu_item_edit_order_footer")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (isDarkTheme) "Tema Gelap" else "Tema Terang")
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isDarkTheme) {
                                                    Icons.Outlined.DarkMode
                                                } else {
                                                    Icons.Outlined.LightMode
                                                },
                                                contentDescription = null
                                            )
                                        },
                                        trailingIcon = {
                                            Switch(
                                                checked = isDarkTheme,
                                                onCheckedChange = null
                                            )
                                        },
                                        onClick = {
                                            viewModel.toggleTheme()
                                        },
                                        modifier = Modifier.testTag("menu_item_toggle_theme")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text("Notif Latar Belakang")
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.NotificationsActive,
                                                contentDescription = null
                                            )
                                        },
                                        trailingIcon = {
                                            Switch(
                                                checked = isRealtimeMonitorEnabled,
                                                onCheckedChange = null
                                            )
                                        },
                                        onClick = {
                                            viewModel.toggleRealtimeMonitor()
                                        },
                                        modifier = Modifier.testTag("menu_item_toggle_bg_notif")
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (isAdminLoggedIn) {
                                                    "Admin: ${adminUsername ?: "admin"} (Logout)"
                                                } else {
                                                    "Login Admin"
                                                },
                                                color = if (isAdminLoggedIn) StatusSelesai else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isAdminLoggedIn) {
                                                    Icons.AutoMirrored.Outlined.Logout
                                                } else {
                                                    Icons.AutoMirrored.Outlined.Login
                                                },
                                                contentDescription = null,
                                                tint = if (isAdminLoggedIn) StatusSelesai else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            showOptionMenu = false
                                            showLoginDialog = true
                                        },
                                        modifier = Modifier.testTag("menu_item_admin_login")
                                    )
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            navItems.forEach { item ->
                                val selected = activeTab == item.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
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
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        when (activeTab) {
                            AdminTab.ORDERS -> IncomingOrdersScreen(viewModel = viewModel)
                            AdminTab.REPORTS -> OrderReportScreen(viewModel = viewModel)
                            AdminTab.SETORAN -> SetoranScreen(viewModel = viewModel)
                            AdminTab.PRODUCTS -> ProductsScreen(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        NotificationsBottomSheet(
            notifications = notifications,
            onDismiss = { showNotificationsSheet = false },
            onNotificationClick = { notification ->
                viewModel.markNotificationRead(notification)
            },
            onMarkAllRead = {
                viewModel.markAllNotificationsRead()
                showNotificationsSheet = false
            }
        )
    }

    if (showServerDialog) {
        ServerConfigDialog(
            currentUrl = baseUrl,
            onDismiss = { showServerDialog = false },
            onSave = { newUrl ->
                viewModel.updateServerUrl(newUrl)
                showServerDialog = false
            }
        )
    }

    if (showEditPrintTitleDialog) {
        EditReceiptTextDialog(
            dialogTitle = "Edit Judul Nota Cetak",
            description = "Judul ini ditampilkan di bagian paling atas semua nota 58mm dan hasil cetak PDF. Kosongkan untuk kembali ke default (${Receipt58mmPrinter.DEFAULT_REPORT_TITLE}).",
            fieldLabel = "Judul Nota",
            defaultValue = Receipt58mmPrinter.DEFAULT_REPORT_TITLE,
            currentValue = printReportTitle,
            singleLine = true,
            inputTag = "print_report_title_input",
            saveTag = "save_print_report_title_button",
            onDismiss = { showEditPrintTitleDialog = false },
            onSave = { newTitle ->
                viewModel.updatePrintReportTitle(newTitle)
                showEditPrintTitleDialog = false
            }
        )
    }

    if (showEditOrderHeaderDialog) {
        EditReceiptTextDialog(
            dialogTitle = "Edit Header Nota Order",
            description = "Header ini ditampilkan di bawah judul pada nota order 58mm. Kosongkan untuk kembali ke default (${Receipt58mmPrinter.DEFAULT_ORDER_HEADER}).",
            fieldLabel = "Header Nota Order",
            defaultValue = Receipt58mmPrinter.DEFAULT_ORDER_HEADER,
            currentValue = orderReceiptHeader,
            singleLine = false,
            inputTag = "order_receipt_header_input",
            saveTag = "save_order_receipt_header_button",
            onDismiss = { showEditOrderHeaderDialog = false },
            onSave = { newHeader ->
                viewModel.updateOrderReceiptHeader(newHeader)
                showEditOrderHeaderDialog = false
            }
        )
    }

    if (showEditOrderFooterDialog) {
        EditReceiptTextDialog(
            dialogTitle = "Edit Footer Nota Order",
            description = "Footer ini ditampilkan di bagian bawah nota order 58mm. Kosongkan untuk kembali ke default (${Receipt58mmPrinter.DEFAULT_ORDER_FOOTER}).",
            fieldLabel = "Footer Nota Order",
            defaultValue = Receipt58mmPrinter.DEFAULT_ORDER_FOOTER,
            currentValue = orderReceiptFooter,
            singleLine = false,
            inputTag = "order_receipt_footer_input",
            saveTag = "save_order_receipt_footer_button",
            onDismiss = { showEditOrderFooterDialog = false },
            onSave = { newFooter ->
                viewModel.updateOrderReceiptFooter(newFooter)
                showEditOrderFooterDialog = false
            }
        )
    }

    if (showLoginDialog) {
        if (isAdminLoggedIn) {
            AdminSessionDialog(
                username = adminUsername ?: "admin",
                onDismiss = { showLoginDialog = false },
                onLogout = {
                    viewModel.logoutAdmin()
                    showLoginDialog = false
                }
            )
        } else {
            AdminLoginDialog(
                onDismiss = { showLoginDialog = false },
                onLogin = { username, password ->
                    val success = viewModel.loginAdmin(username, password)
                    if (success) {
                        showLoginDialog = false
                    }
                    success
                }
            )
        }
    }
    if (showOrderFormSheet) {
        OrderFormBottomSheet(
            products = productsState.products,
            onDismiss = { showOrderFormSheet = false },
            onPrintDraft = { draftOrder ->
                showOrderFormSheet = false
                menuReceiptOrder = draftOrder
            },
            onSaveAndPrint = { draftOrder ->
                showOrderFormSheet = false
                viewModel.createOrder(draftOrder) { createdOrder ->
                    menuReceiptOrder = createdOrder
                }
            }
        )
    }

    menuReceiptOrder?.let { order ->
        Receipt58mmPreviewDialog(
            order = order,
            reportTitle = printReportTitle,
            orderHeader = orderReceiptHeader,
            orderFooter = orderReceiptFooter,
            onDismiss = { menuReceiptOrder = null },
            onPrint58mm = {
                Receipt58mmPrinter.printOrderReceipt58mm(
                    context = context,
                    order = order,
                    reportTitle = printReportTitle,
                    orderHeader = orderReceiptHeader,
                    orderFooter = orderReceiptFooter
                )
            },
            onShareText = {
                Receipt58mmPrinter.shareOrderReceiptText(
                    context = context,
                    order = order,
                    reportTitle = printReportTitle,
                    orderHeader = orderReceiptHeader,
                    orderFooter = orderReceiptFooter
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationsBottomSheet(
    notifications: List<AppNotification>,
    onDismiss: () -> Unit,
    onNotificationClick: (AppNotification) -> Unit,
    onMarkAllRead: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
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
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.notif_sheet_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onMarkAllRead,
                    modifier = Modifier.testTag("mark_all_notifications_read")
                ) {
                    Text(stringResource(R.string.notif_mark_read))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.notif_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notifications, key = { it.id }) { n ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNotificationClick(n) }
                                .testTag("notification_item_${n.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (n.isRead) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            border = BorderStroke(
                                1.dp,
                                if (n.isRead) {
                                    MaterialTheme.colorScheme.outline
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                }
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = n.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (n.isRead) "Dibaca" else "BARU",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (n.isRead) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = n.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerConfigDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var urlInput by remember(currentUrl) { mutableStateOf(currentUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.server_dialog_title)) },
        text = {
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text(stringResource(R.string.server_url_label)) },
                placeholder = { Text(stringResource(R.string.server_url_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("server_url_input")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(urlInput) },
                modifier = Modifier.testTag("save_server_url_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    )
}

@Composable
private fun EditReceiptTextDialog(
    dialogTitle: String,
    description: String,
    fieldLabel: String,
    defaultValue: String,
    currentValue: String,
    singleLine: Boolean,
    inputTag: String,
    saveTag: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var textInput by remember(currentValue) { mutableStateOf(currentValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    label = { Text(fieldLabel) },
                    placeholder = { Text(defaultValue) },
                    singleLine = singleLine,
                    maxLines = if (singleLine) 1 else 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(inputTag)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(textInput) },
                modifier = Modifier.testTag(saveTag)
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    )
}

@Composable
private fun AdminLoginDialog(
    onDismiss: () -> Unit,
    onLogin: (username: String, password: String) -> Boolean
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Login Admin") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Masuk sebagai admin untuk mengaktifkan tombol hapus semua order, bersihkan setoran, dan hapus semua produk.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        errorMessage = null
                    },
                    label = { Text("Username") },
                    placeholder = { Text("admin") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_username_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = { Text("Password") },
                    placeholder = { Text("admin") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (passwordVisible) {
                                    "Sembunyikan password"
                                } else {
                                    "Tampilkan password"
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_password_input")
                )
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusDanger,
                        modifier = Modifier.testTag("admin_login_error")
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ok = onLogin(username, password)
                    if (!ok) {
                        errorMessage = "Username atau password salah. (Default: admin / admin)"
                    }
                },
                modifier = Modifier.testTag("submit_admin_login_button")
            ) {
                Text("Login")
            }
        }
    )
}

@Composable
private fun AdminSessionDialog(
    username: String,
    onDismiss: () -> Unit,
    onLogout: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sesi Admin Aktif") },
        text = {
            Text(
                text = "Anda sedang login sebagai \"$username\". Fitur Hapus Semua Order, Bersihkan Riwayat Setoran, dan Hapus Semua Produk sedang aktif.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                onClick = onLogout,
                modifier = Modifier.testTag("admin_logout_button")
            ) {
                Text("Logout")
            }
        }
    )
}
