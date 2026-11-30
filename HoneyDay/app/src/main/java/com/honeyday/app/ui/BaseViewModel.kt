package com.honeyday.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.honeyday.app.backup.BackupException
import com.honeyday.app.data.repository.FinanceException
import com.honeyday.app.data.repository.FinanceRepository
import com.honeyday.app.data.repository.SnapshotRepository
import com.honeyday.app.domain.FinanceSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface UiEvent {
    data class Message(val text: String) : UiEvent
    /** Form kaydedildi; ekran kapanmalı. */
    data class Done(val text: String? = null) : UiEvent
}

abstract class BaseViewModel : ViewModel() {
    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    protected fun message(text: String) { _events.trySend(UiEvent.Message(text)) }

    /** İş kuralı hatalarını yakalayıp kullanıcıya mesaj olarak gösterir. */
    fun launchSafe(doneMessage: String? = null, closeOnSuccess: Boolean = false, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                if (closeOnSuccess) _events.send(UiEvent.Done(doneMessage))
                else if (doneMessage != null) _events.send(UiEvent.Message(doneMessage))
            } catch (e: FinanceException) {
                _events.send(UiEvent.Message(e.message ?: "İşlem yapılamadı"))
            } catch (e: BackupException) {
                _events.send(UiEvent.Message(e.message ?: "Yedekleme hatası"))
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                _events.send(UiEvent.Message("Bu kayıt başka kayıtlarla ilişkili olduğu için işlem yapılamadı"))
            }
        }
    }
}

/**
 * Liste, detay ve form ekranlarının ortak ViewModel'i: tek kaynak olan anlık görüntüyü (snapshot)
 * yayınlar ve yazma işlemlerini repository'ye iletir.
 */
@HiltViewModel
class FinanceViewModel @Inject constructor(
    snapshots: SnapshotRepository,
    val repo: FinanceRepository,
) : BaseViewModel() {
    val snapshot: StateFlow<FinanceSnapshot> = snapshots.snapshot
}
