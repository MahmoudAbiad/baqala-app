package me.abiad.baqala

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import me.abiad.baqala.domain.Product
import me.abiad.baqala.ui.AdminScreen
import me.abiad.baqala.ui.BaqalaTheme
import me.abiad.baqala.ui.CustomerScreen
import me.abiad.baqala.ui.EditProductScreen
import me.abiad.baqala.ui.MainViewModel
import me.abiad.baqala.ui.PinDialog

private sealed interface Screen {
    data object Customer : Screen
    data object Admin : Screen
    data class Edit(val product: Product?) : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BaqalaTheme {
                // عربي RTL كامل دائماً، بغض النظر عن لغة الجهاز
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    BaqalaRoot()
                }
            }
        }
    }
}

@Composable
private fun BaqalaRoot(vm: MainViewModel = viewModel()) {
    val products by vm.products.collectAsState()
    val shop by vm.shop.collectAsState()
    val syncing by vm.syncing.collectAsState()
    val online by vm.online.collectAsState()
    val hasPin by vm.hasPin.collectAsState()
    val adminSession by vm.adminSession.collectAsState()
    val notice by vm.notice.collectAsState()

    var screen by remember { mutableStateOf<Screen>(Screen.Customer) }
    var showPin by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    // تحديث شبه آني: مزامنة عند فتح التطبيق/العودة إليه، ثم كل 20 ثانية وهو مفتوح،
    // حتى تصل تعديلات الأب وحالة فاتح/مسكّر للزبون دون سحب يدوي.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            vm.refresh(silent = true)
            while (isActive) {
                delay(20_000)
                vm.refresh(silent = true)
            }
        }
    }

    LaunchedEffect(notice) {
        notice?.let {
            snackbar.showSnackbar(it)
            vm.clearNotice()
        }
    }

    BackHandler(enabled = screen != Screen.Customer) {
        screen = when (screen) {
            is Screen.Edit -> Screen.Admin
            else -> Screen.Customer
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val current = screen) {
                Screen.Customer -> CustomerScreen(
                    shop = shop,
                    products = products,
                    syncing = syncing,
                    online = online,
                    onRefresh = { vm.refresh() },
                    onAdminClick = {
                        if (adminSession) screen = Screen.Admin else showPin = true
                    },
                )
                Screen.Admin -> AdminScreen(
                    shop = shop,
                    products = products,
                    onBack = { screen = Screen.Customer },
                    onSaveShop = { vm.saveShop(it) },
                    onAddProduct = { screen = Screen.Edit(null) },
                    onEditProduct = { screen = Screen.Edit(it) },
                    onDeleteDemo = { vm.deleteDemoProducts() },
                    onLogout = {
                        vm.logoutAdmin()
                        screen = Screen.Customer
                    },
                )
                is Screen.Edit -> EditProductScreen(
                    existing = current.product,
                    onBack = { screen = Screen.Admin },
                    onSave = {
                        vm.saveProduct(it)
                        screen = Screen.Admin
                    },
                    onDelete = {
                        vm.deleteProduct(it)
                        screen = Screen.Admin
                    },
                )
            }
        }
    }

    if (showPin && hasPin != null) {
        PinDialog(
            isCreating = hasPin == false,
            onDismiss = { showPin = false },
            onSubmit = { pin, done ->
                val wrapped: (Boolean) -> Unit = { ok ->
                    if (ok) screen = Screen.Admin
                    done(ok)
                }
                if (hasPin == false) vm.createPin(pin, wrapped) else vm.verifyPin(pin, wrapped)
            },
        )
    }
}
