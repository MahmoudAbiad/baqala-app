package me.abiad.baqala.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.abiad.baqala.data.ApiClient
import me.abiad.baqala.data.BaqalaDatabase
import me.abiad.baqala.data.PinHasher
import me.abiad.baqala.data.Repository
import me.abiad.baqala.data.Settings
import me.abiad.baqala.domain.Product
import me.abiad.baqala.domain.ShopState

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val settings = Settings(app)
    private val repository = Repository(app, BaqalaDatabase.get(app), ApiClient(), settings)

    val products: StateFlow<List<Product>> = repository.products
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val shop: StateFlow<ShopState> = repository.shop
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShopState())

    /** هل أُنشئ PIN إدارة من قبل؟ null = لم نعرف بعد. */
    val hasPin: StateFlow<Boolean?> = settings.pinHash
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val adminSession: StateFlow<Boolean> = settings.adminSession
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    /**
     * حالة الاتصال لشاشة الزبون: null = لسا ما حاولنا، true = آخر مزامنة نجحت،
     * false = آخر محاولة فشلت (بلا نت غالباً). مع وقت آخر نجاح إن وُجد.
     */
    private val _online = MutableStateFlow<Boolean?>(null)
    val online: StateFlow<Boolean?> = _online.asStateFlow()
    val lastSync: StateFlow<Long> = settings.lastSync
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedIfNeeded()
            refresh(silent = true)
        }
    }

    fun refresh(silent: Boolean = false) {
        if (_syncing.value) return
        viewModelScope.launch {
            _syncing.value = true
            val reached = repository.sync()
            _online.value = reached
            _syncing.value = false
            if (!silent) {
                _notice.value = if (reached) "تم التحديث" else "لا يوجد اتصال — عم نعرض آخر نسخة محفوظة"
            }
        }
    }

    fun saveProduct(product: Product) {
        viewModelScope.launch {
            repository.saveProduct(product)
            _notice.value = "انحفظ المنتج"
            refresh(silent = true)
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            _notice.value = "انحذف المنتج"
            refresh(silent = true)
        }
    }

    fun deleteDemoProducts() {
        viewModelScope.launch {
            repository.deleteDemoProducts()
            _notice.value = "انحذفت المنتجات التجريبية"
        }
    }

    fun saveShop(shop: ShopState) {
        viewModelScope.launch {
            repository.saveShop(shop)
            _notice.value = if (shop.isOpen) "المحل صار فاتح" else "المحل صار مسكّر"
            refresh(silent = true)
        }
    }

    fun createPin(pin: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            settings.setPin(pin)
            onDone(true)
            refresh(silent = true)
        }
    }

    fun verifyPin(pin: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val stored = settings.pinSaltAndHash()
            val ok = stored != null && PinHasher.verify(pin, stored.first, stored.second)
            if (ok) {
                settings.setAdminSession(true)
                // نحدّث النسخة المشفرة أيضاً حتى المزامنة تشتغل بعد إعادة التشغيل
                settings.setPin(pin)
            }
            onDone(ok)
        }
    }

    fun logoutAdmin() {
        viewModelScope.launch { settings.setAdminSession(false) }
    }

    fun clearNotice() {
        _notice.value = null
    }
}
