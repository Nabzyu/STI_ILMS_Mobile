package com.example.stismartlib.ui.dashboard

import com.composables.icons.lucide.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.stismartlib.R
import com.example.stismartlib.data.LiveRefresh
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.data.models.TransactionFilter
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.ui.components.ElmsCountBadge
import com.example.stismartlib.ui.components.ShapeXl
import com.example.stismartlib.ui.components.StiMarkTile
import com.example.stismartlib.ui.components.linkInk
import com.example.stismartlib.ui.dashboard.account.ClearanceScreen
import com.example.stismartlib.ui.dashboard.account.FinesScreen
import com.example.stismartlib.ui.dashboard.account.ProfileScreen
import com.example.stismartlib.ui.dashboard.borrow.BorrowProcessScreen
import com.example.stismartlib.ui.dashboard.catalog.BookCartScreen
import com.example.stismartlib.ui.dashboard.catalog.BookCatalogScreen
import com.example.stismartlib.ui.dashboard.catalog.BookDetailScreen
import com.example.stismartlib.ui.dashboard.floorplan.FloorPlanScreen
import com.example.stismartlib.ui.dashboard.history.BorrowingHistoryScreen
import com.example.stismartlib.ui.dashboard.notifications.NotificationsScreen
import com.example.stismartlib.ui.dashboard.overview.DashboardOverviewScreen
import com.example.stismartlib.ui.dashboard.payments.PaymentResultScreen
import com.example.stismartlib.ui.dashboard.payments.TransactionsScreen
import com.example.stismartlib.ui.dashboard.printing.PrintingHistoryScreen
import com.example.stismartlib.ui.dashboard.printing.PrintingServiceScreen
import com.example.stismartlib.ui.dashboard.qr.AttendanceScreen
import com.example.stismartlib.ui.dashboard.schedule.LibraryScheduleScreen
import com.example.stismartlib.ui.dashboard.schedule.LibraryViewOnlyBanner
import com.example.stismartlib.ui.dashboard.schedule.rememberLibraryOpenStatus
import com.example.stismartlib.ui.dashboard.reserve.ReserveBookScreen
import com.example.stismartlib.ui.dashboard.research.ResearchCatalogScreen
import com.example.stismartlib.ui.dashboard.research.ResearchDetailScreen
import com.example.stismartlib.ui.dashboard.search.GlobalSearchScreen
import com.example.stismartlib.ui.theme.DarkSemanticColors
import com.example.stismartlib.ui.theme.LocalThemeController
import com.example.stismartlib.ui.theme.StiBrandBlue
import com.example.stismartlib.ui.theme.StiMarkBlue
import com.example.stismartlib.ui.theme.StiYellow
import com.example.stismartlib.ui.theme.ThemeMode
import com.example.stismartlib.ui.theme.isAppDarkTheme
import com.example.stismartlib.ui.theme.webPalette
import kotlinx.coroutines.launch

private data class BottomDest(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val opensDrawer: Boolean = false
)

/**
 * Bottom-bar / drawer navigation that does not get stuck on stacked screens
 * (e.g. Notifications on top of Dashboard). Prefer popping back to an existing
 * destination before using restoreState navigate.
 */
private fun NavController.navigateDashboardRoute(route: String) {
    if (currentDestination?.route == route) return
    if (popBackStack(route, inclusive = false)) return
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavController.openStackedRoute(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) {
        launchSingleTop = true
    }
}

/** Back to [route] if it is on the stack, else open it; [fallback] is opened when [route] is not stacked. */
private fun NavController.backToOrOpen(route: String, fallback: String = route) {
    if (!popBackStack(route, inclusive = false) && !popBackStack(fallback, inclusive = false)) openStackedRoute(fallback)
}

@Composable
fun DashboardScreen(
    userType: UserType,
    onLogout: () -> Unit,
    onChangePassword: () -> Unit = {}
) {
    val repository = rememberLibraryRepository()
    repository.setUserType(userType)
    LaunchedEffect(repository.session.accountId) {
        if (repository.session.isAuthenticated) {
            runCatching { repository.refreshStudentData() }
        }
    }
    // The web re-reads the schedule every 30 s while visible (useLiveQuery).
    LiveRefresh(
        accountId = repository.session.accountId,
        everyMs = 30_000L,
        enabled = repository.session.isAuthenticated,
    ) { repository.loadLibrarySchedule() }
    val openStatus = rememberLibraryOpenStatus(repository.librarySchedule)
    val dashboardNavController = rememberNavController()
    PushOpenEffect { dashboardNavController.openStackedRoute(DashboardRoute.Notifications.route) }
    val navBackStackEntry by dashboardNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val items = drawerItems(userType)
    val current = items.find { item ->
        currentRoute == item.route ||
            (item.route == DashboardRoute.BookCatalog.route && currentRoute?.startsWith("book_detail") == true) ||
            (item.route == DashboardRoute.ResearchCatalog.route && currentRoute?.startsWith("research_detail") == true) ||
            (item.route == DashboardRoute.PrintingService.route && currentRoute == DashboardRoute.PrintingHistory.route) ||
            (currentRoute?.startsWith("payment_result") == true &&
                item.route == paymentResultParentRoute(dashboardNavController.previousBackStackEntry?.destination?.route))
    }
    val unreadCount = repository.notifications.count { !it.isRead }
    val themeController = LocalThemeController.current
    val darkTheme = isAppDarkTheme()
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val bottomItems = listOf(
        BottomDest(DashboardRoute.Overview.route, "Home", Lucide.LayoutDashboard),
        BottomDest(DashboardRoute.BookCatalog.route, "Books", Lucide.BookOpen),
        BottomDest(DashboardRoute.ReserveBook.route, "Reservation", Lucide.BookMarked),
        BottomDest(DashboardRoute.BorrowingHistory.route, "Activity", Lucide.CalendarClock),
        BottomDest("__more__", "More", Lucide.Menu, opensDrawer = true)
    )

    val rootTabRoutes = remember {
        setOf(
            DashboardRoute.Overview.route,
            DashboardRoute.BookCatalog.route,
            DashboardRoute.ReserveBook.route,
            DashboardRoute.BorrowingHistory.route,
        )
    }
    val showTopBackButton = currentRoute != null && currentRoute !in rootTabRoutes

    val selectedBottom = when {
        currentRoute == DashboardRoute.Overview.route -> DashboardRoute.Overview.route
        currentRoute == DashboardRoute.BookCatalog.route ||
            currentRoute?.startsWith("book_detail") == true ||
            currentRoute == DashboardRoute.BookCart.route -> DashboardRoute.BookCatalog.route
        currentRoute == DashboardRoute.ReserveBook.route -> DashboardRoute.ReserveBook.route
        currentRoute == DashboardRoute.BorrowingHistory.route ||
            currentRoute == DashboardRoute.BorrowProcess.route -> DashboardRoute.BorrowingHistory.route
        else -> null
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Sign out?") },
            text = { Text("You will need to sign in again to access your library account.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    }
                ) { Text("Sign out", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel") }
            }
        )
    }

    val webPalette = MaterialTheme.webPalette
    val sidebarDivider = Color.White.copy(alpha = 0.10f)
    val sidebarMuted = Color.White.copy(alpha = 0.60f)
    val sidebarItemTint = Color.White.copy(alpha = 0.78f)
    val sidebarActiveBg = if (darkTheme) StiYellow else Color.White

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = webPalette.sidebarBg,
                drawerContentColor = Color.White,
                modifier = Modifier.width(300.dp)
            ) {
                Column(modifier = Modifier.fillMaxHeight()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 72.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StiMarkTile(
                            size = 40.dp,
                            contentDescription = stringResource(R.string.system_full_name),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.system_identity_line),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.system_full_descriptor),
                                color = Color.White.copy(alpha = 0.70f),
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        HeaderIconButton(
                            onClick = { scope.launch { drawerState.close() } },
                            contentDescription = "Close navigation"
                        ) {
                            Icon(
                                Lucide.X,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.70f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = sidebarDivider)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                    ) {
                        items.forEach { item ->
                            if (item.section != null) {
                                Text(
                                    text = item.section.uppercase(),
                                    color = sidebarMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp,
                                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp)
                                )
                            }
                            val selected = current?.route == item.route
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .clip(ShapeXl)
                                    .background(if (selected) sidebarActiveBg else Color.Transparent)
                                    .clickable {
                                        // Secondary screens stack over tabs so the top-left Back button returns cleanly.
                                        if (item.route in rootTabRoutes) {
                                            dashboardNavController.navigateDashboardRoute(item.route)
                                        } else {
                                            dashboardNavController.openStackedRoute(item.route)
                                        }
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = item.label,
                                    tint = if (selected) StiBrandBlue else sidebarItemTint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    item.label,
                                    color = if (selected) StiBrandBlue else sidebarItemTint,
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = sidebarDivider)
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 48.dp)
                                .clip(ShapeXl)
                                .clickable {
                                    themeController.themeMode =
                                        if (darkTheme) ThemeMode.LIGHT else ThemeMode.DARK
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (darkTheme) Lucide.Sun else Lucide.Moon,
                                contentDescription = if (darkTheme) "Switch to light mode" else "Switch to dark mode",
                                tint = sidebarItemTint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                if (darkTheme) "Light mode" else "Dark mode",
                                color = sidebarItemTint,
                                fontSize = 15.sp
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 48.dp)
                                .clip(ShapeXl)
                                .clickable { showLogoutConfirm = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Lucide.LogOut,
                                contentDescription = "Sign out",
                                tint = DarkSemanticColors.error.ink,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Log out", color = DarkSemanticColors.error.ink, fontSize = 15.sp)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 48.dp)
                                .clip(ShapeXl)
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(1.dp, sidebarDivider, ShapeXl)
                                .clickable {
                                    dashboardNavController.openStackedRoute(DashboardRoute.Profile.route)
                                    scope.launch { drawerState.close() }
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(StiYellow),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    userType.displayName.take(2).uppercase(),
                                    color = StiMarkBlue,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    repository.session.userName.ifBlank { "STI account" },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    userType.displayName,
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showTopBackButton) {
                            HeaderIconButton(
                                onClick = {
                                    if (!dashboardNavController.popBackStack()) {
                                        dashboardNavController.navigateDashboardRoute(DashboardRoute.Overview.route)
                                    }
                                },
                                contentDescription = "Go back"
                            ) {
                                Icon(
                                    Lucide.ArrowLeft,
                                    contentDescription = null,
                                    tint = webPalette.headerText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        StiMarkTile(
                            size = 36.dp,
                            contentDescription = stringResource(R.string.system_full_name),
                        )
                    }
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeaderIconButton(
                            onClick = {
                                dashboardNavController.openStackedRoute(DashboardRoute.Notifications.route)
                            },
                            contentDescription = if (unreadCount > 0) "Notifications, $unreadCount unread" else "Notifications"
                        ) {
                            Box(
                                modifier = Modifier.size(width = 36.dp, height = 32.dp)
                            ) {
                                Icon(
                                    Lucide.Bell,
                                    contentDescription = null,
                                    tint = webPalette.headerText,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = 2.dp, bottom = 2.dp)
                                        .size(22.dp)
                                )
                                ElmsCountBadge(
                                    count = unreadCount,
                                    modifier = Modifier.align(Alignment.TopEnd)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                NavigationBar(
                    modifier = Modifier.navigationBarsPadding(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp
                ) {
                    val activeTabInk = linkInk()
                    bottomItems.forEach { dest ->
                        val selected = !dest.opensDrawer && selectedBottom == dest.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (dest.opensDrawer) {
                                    scope.launch { drawerState.open() }
                                } else {
                                    dashboardNavController.navigateDashboardRoute(dest.route)
                                }
                            },
                            icon = {
                                Icon(dest.icon, contentDescription = dest.label)
                            },
                            label = { Text(dest.label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = activeTabInk,
                                selectedTextColor = activeTabInk,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                LibraryViewOnlyBanner(
                    status = openStatus,
                    onViewSchedule = { dashboardNavController.openStackedRoute(DashboardRoute.LibrarySchedule.route) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                NavHost(
                    navController = dashboardNavController,
                    startDestination = DashboardRoute.Overview.route,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    composable(DashboardRoute.Overview.route) {
                        val nav = dashboardNavController
                        DashboardOverviewScreen(
                            onNavigateToBookCatalog = { nav.navigateDashboardRoute(DashboardRoute.BookCatalog.route) },
                            onNavigateToResearchCatalog = { nav.openStackedRoute(DashboardRoute.ResearchCatalog.route) },
                            onNavigateToBorrowingHistory = { nav.navigateDashboardRoute(DashboardRoute.BorrowingHistory.route) },
                            onNavigateToReserveBook = { nav.navigateDashboardRoute(DashboardRoute.ReserveBook.route) },
                            onNavigateToPrintingService = { nav.openStackedRoute(DashboardRoute.PrintingService.route) },
                            onNavigateToAttendance = { nav.openStackedRoute(DashboardRoute.Attendance.route) },
                            onNavigateToNotifications = { nav.openStackedRoute(DashboardRoute.Notifications.route) },
                            onNavigateToFloorPlan = { nav.openStackedRoute(DashboardRoute.FloorPlan.route) },
                            onNavigateToCart = { nav.openStackedRoute(DashboardRoute.BookCart.route) },
                            onNavigateToMyBooks = { nav.navigateDashboardRoute(DashboardRoute.BorrowingHistory.route) },
                            onNavigateToFines = { nav.openStackedRoute(DashboardRoute.Fines.route) },
                            onNavigateToClearance = { nav.openStackedRoute(DashboardRoute.Clearance.route) },
                            onNavigateToSchedule = { nav.openStackedRoute(DashboardRoute.LibrarySchedule.route) },
                            onNavigateToBookDetail = { nav.navigate(DashboardRoute.BookDetail.create(it)) },
                        )
                    }
                    composable(DashboardRoute.BookCatalog.route) {
                        BookCatalogScreen(
                            onBookClick = {
                                dashboardNavController.navigate(DashboardRoute.BookDetail.create(it))
                            },
                            onCartClick = {
                                dashboardNavController.navigate(DashboardRoute.BookCart.route)
                            },
                            onScheduleClick = {
                                dashboardNavController.navigate(
                                    DashboardRoute.BookDetail.create(it, scheduleOnOpen = true),
                                )
                            },
                        )
                    }
                    composable(
                        route = DashboardRoute.BookDetail.route,
                        arguments = listOf(
                            navArgument("bookId") { type = NavType.StringType },
                            navArgument("schedule") {
                                type = NavType.BoolType
                                defaultValue = false
                            },
                        )
                    ) { entry ->
                        BookDetailScreen(
                            bookId = entry.arguments?.getString("bookId").orEmpty(),
                            onBack = { dashboardNavController.popBackStack() },
                            onCartClick = {
                                dashboardNavController.navigate(DashboardRoute.BookCart.route)
                            },
                            onViewLocation = { titleId ->
                                dashboardNavController.navigate(DashboardRoute.BookLocation.create(titleId))
                            },
                            scheduleOnOpen = entry.arguments?.getBoolean("schedule") == true,
                            onViewReservations = {
                                dashboardNavController.navigate(DashboardRoute.ReserveBook.route)
                            },
                        )
                    }
                    composable(DashboardRoute.BookCart.route) {
                        BookCartScreen(
                            onBack = { dashboardNavController.popBackStack() },
                            onViewDetails = { bookId ->
                                dashboardNavController.navigate(DashboardRoute.BookDetail.create(bookId))
                            },
                            onViewMyBooks = { dashboardNavController.navigateDashboardRoute(DashboardRoute.BorrowingHistory.route) },
                            onViewFines = { dashboardNavController.openStackedRoute(DashboardRoute.Fines.route) },
                        )
                    }
                    composable(DashboardRoute.BorrowProcess.route) {
                        BorrowProcessScreen(
                            onBack = { dashboardNavController.popBackStack() },
                            onBrowseCatalog = {
                                dashboardNavController.navigate(DashboardRoute.BookCatalog.route)
                            },
                            onOpenCart = {
                                dashboardNavController.navigate(DashboardRoute.BookCart.route)
                            }
                        )
                    }
                    composable(DashboardRoute.ReserveBook.route) {
                        ReserveBookScreen(
                            onBack = { dashboardNavController.popBackStack() },
                            onBrowseCatalog = {
                                dashboardNavController.navigate(DashboardRoute.BookCatalog.route)
                            },
                            onViewLocation = { titleId ->
                                dashboardNavController.navigate(DashboardRoute.BookLocation.create(titleId))
                            },
                        )
                    }
                    composable(DashboardRoute.Notifications.route) {
                        NotificationsScreen(
                            onBack = { dashboardNavController.popBackStack() },
                            onOpen = { route ->
                                if (route == DashboardRoute.Overview.route) {
                                    dashboardNavController.navigateDashboardRoute(route)
                                } else {
                                    dashboardNavController.openStackedRoute(route)
                                }
                            },
                        )
                    }
                    composable(DashboardRoute.Search.route) {
                        GlobalSearchScreen(
                            onBack = { dashboardNavController.popBackStack() },
                            onBookClick = { bookId ->
                                dashboardNavController.navigate(DashboardRoute.BookDetail.create(bookId))
                            },
                            onResearchClick = { researchId ->
                                dashboardNavController.navigate(DashboardRoute.ResearchDetail.create(researchId))
                            },
                            onBrowseCatalog = {
                                dashboardNavController.navigateDashboardRoute(DashboardRoute.BookCatalog.route)
                            },
                        )
                    }
                    composable(DashboardRoute.Attendance.route) {
                        AttendanceScreen()
                    }
                    composable(DashboardRoute.LibrarySchedule.route) {
                        LibraryScheduleScreen()
                    }
                    composable(DashboardRoute.ResearchCatalog.route) {
                        ResearchCatalogScreen(
                            onResearchClick = {
                                dashboardNavController.navigate(DashboardRoute.ResearchDetail.create(it))
                            }
                        )
                    }
                    composable(
                        route = DashboardRoute.ResearchDetail.route,
                        arguments = listOf(navArgument("researchId") { type = NavType.StringType })
                    ) { entry ->
                        ResearchDetailScreen(
                            researchId = entry.arguments?.getString("researchId").orEmpty(),
                            onBack = { dashboardNavController.popBackStack() }
                        )
                    }
                    composable(DashboardRoute.BorrowingHistory.route) {
                        BorrowingHistoryScreen()
                    }
                    composable(DashboardRoute.PrintingService.route) {
                        PrintingServiceScreen(
                            onViewHistory = {
                                dashboardNavController.navigate(DashboardRoute.PrintingHistory.route)
                            }
                        )
                    }
                    composable(DashboardRoute.PrintingHistory.route) {
                        PrintingHistoryScreen(
                            onBack = { dashboardNavController.popBackStack() },
                            onOpenPaymentResult = { id -> dashboardNavController.navigate(DashboardRoute.PaymentResult.create(id)) },
                            onOpenTransactions = { search -> repository.setTransactionsFilter(TransactionFilter(search = search.orEmpty())); dashboardNavController.openStackedRoute(DashboardRoute.Transactions.route) },
                        )
                    }
                    composable(DashboardRoute.Fines.route) {
                        FinesScreen(
                            onOpenPaymentResult = { paymentId ->
                                dashboardNavController.navigate(DashboardRoute.PaymentResult.create(paymentId)) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenTransactions = { dashboardNavController.openStackedRoute(DashboardRoute.Transactions.route) },
                        )
                    }
                    composable(DashboardRoute.Transactions.route) {
                        TransactionsScreen(
                            onOpenPaymentResult = { id -> dashboardNavController.navigate(DashboardRoute.PaymentResult.create(id)) },
                            onOpenPrinting = { dashboardNavController.openStackedRoute(DashboardRoute.PrintingService.route) },
                            onOpenFines = { dashboardNavController.openStackedRoute(DashboardRoute.Fines.route) },
                        )
                    }
                    composable(
                        route = DashboardRoute.PaymentResult.route,
                        arguments = listOf(navArgument("paymentId") { type = NavType.StringType }),
                    ) { entry ->
                        PaymentResultScreen(
                            paymentId = entry.arguments?.getString("paymentId").orEmpty(),
                            onBackToFines = { dashboardNavController.backToOrOpen(DashboardRoute.Fines.route) },
                            onBackToTransactions = { dashboardNavController.backToOrOpen(DashboardRoute.Transactions.route) },
                            onBackToPrinting = {
                                dashboardNavController.backToOrOpen(DashboardRoute.PrintingHistory.route, DashboardRoute.PrintingService.route)
                            },
                        )
                    }
                    composable(DashboardRoute.Clearance.route) {
                        ClearanceScreen(
                            onViewActiveLoans = {
                                dashboardNavController.navigate(DashboardRoute.BorrowingHistory.route)
                            },
                            onViewFines = {
                                dashboardNavController.navigate(DashboardRoute.Fines.route)
                            },
                        )
                    }
                    composable(DashboardRoute.Profile.route) {
                        ProfileScreen(onChangePassword = onChangePassword)
                    }
                    composable(DashboardRoute.FloorPlan.route) {
                        FloorPlanScreen()
                    }
                    composable(
                        route = DashboardRoute.BookLocation.route,
                        arguments = listOf(navArgument("titleId") { type = NavType.StringType })
                    ) { entry ->
                        FloorPlanScreen(titleId = entry.arguments?.getString("titleId"))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(ShapeXl)
            .clickable(onClick = onClick, onClickLabel = contentDescription)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            }
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
