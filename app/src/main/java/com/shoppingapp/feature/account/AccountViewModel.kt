package com.shoppingapp.feature.account

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shoppingapp.account.AccountState
import com.shoppingapp.account.AccountStore
import com.shoppingapp.account.AccountType
import com.shoppingapp.money.Currency
import com.shoppingapp.money.CurrencyStore
import com.shoppingapp.sync.ConflictChoice
import com.shoppingapp.sync.SyncManager
import com.shoppingapp.sync.SyncOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Arayüzde gösterilecek senkronizasyon sonucu; metin çevirisi ekranda yapılır. */
enum class SyncMessage { UPLOADED, DOWNLOADED, FIRST_UPLOAD, UP_TO_DATE, CONFLICT }

data class AccountUiState(
    val account: AccountState = AccountState(),
    val currency: Currency = Currency.EUR,
    val busy: Boolean = false,
    val message: SyncMessage? = null,
    val error: String? = null
)

@HiltViewModel
class AccountViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val syncManager: SyncManager
) : ViewModel() {

    private val _state = MutableStateFlow(readState())
    val state = _state.asStateFlow()

    private fun readState() = AccountUiState(
        account = AccountStore.current(context),
        currency = CurrencyStore.current(context)
    )

    fun refresh() {
        _state.value = readState()
    }

    fun setCurrency(currency: Currency) {
        CurrencyStore.set(context, currency)
        _state.value = readState()
    }

    fun onGoogleSignedIn(email: String?, displayName: String?) {
        AccountStore.signIn(context, AccountType.GOOGLE, email, displayName)
        refresh()
    }

    fun signOut() {
        AccountStore.signOut(context)
        refresh()
    }

    fun dismissMessage() {
        _state.value = _state.value.copy(message = null, error = null)
    }

    /** Drive belirtecini alıp senkronizasyonu çalıştırır. */
    fun sync(token: String) {
        runSync { accountKey -> syncManager.syncNow(token, accountKey) }
    }

    /** Çakışmada kullanıcının açıkça seçtiği kopyayı uygular. */
    fun resolveConflict(token: String, choice: ConflictChoice) {
        runSync { accountKey -> syncManager.resolveConflict(token, accountKey, choice) }
    }

    private fun runSync(action: suspend (String?) -> Result<SyncOutcome>) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(busy = true, message = null, error = null)
        // Taban metadata'sı hesaba bağlıdır: başka bir Google hesabıyla giriş
        // yapıldığında önceki hesabın parmak izi kullanılmaz.
        val accountKey = _state.value.account.email
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
            ?.let { "google:$it" }
        viewModelScope.launch {
            val result = action(accountKey)
            _state.value = _state.value.copy(
                busy = false,
                message = result.getOrNull()?.toMessage(),
                error = result.exceptionOrNull()?.message
            )
        }
    }

    fun tokenFailed(message: String) {
        _state.value = _state.value.copy(busy = false, message = null, error = message)
    }

    private fun SyncOutcome.toMessage(): SyncMessage = when (this) {
        SyncOutcome.DOWNLOADED -> SyncMessage.DOWNLOADED
        SyncOutcome.UPLOADED -> SyncMessage.UPLOADED
        SyncOutcome.FIRST_UPLOAD -> SyncMessage.FIRST_UPLOAD
        SyncOutcome.UP_TO_DATE -> SyncMessage.UP_TO_DATE
        SyncOutcome.CONFLICT -> SyncMessage.CONFLICT
    }
}
