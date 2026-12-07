package com.tidalwatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tidalwatch.appContainer
import com.tidalwatch.core.astro.MoonCalculator
import com.tidalwatch.core.astro.MoonInfo
import com.tidalwatch.core.astro.SunCalculator
import com.tidalwatch.core.astro.SunTimes
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.provider.TideProviderException
import com.tidalwatch.core.repository.TideResult
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.core.tide.TideSnapshot
import com.tidalwatch.data.prefs.UserSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** État de fraîcheur des données affiché par l'indicateur de synchronisation. */
enum class SyncStatus {
    LOADING,
    /** Données réelles à jour. */
    UP_TO_DATE,
    /** Données réelles du cache ; la dernière actualisation a échoué (hors ligne). */
    OFFLINE,
    /** Données fictives du mode démonstration. */
    DEMO,
    /** Aucune donnée utilisable. */
    ERROR,
}

data class TideLoadState(
    val port: Port = PortCatalog.require(PortCatalog.DEFAULT_PORT_ID),
    val data: TideDataSet? = null,
    val status: SyncStatus = SyncStatus.LOADING,
    val error: TideProviderException? = null,
    /** Données expirées conservées uniquement pour afficher la date de dernière actualisation. */
    val expiredFetchedAt: Instant? = null,
    val refreshing: Boolean = false,
)

/** Tout ce dont les écrans ont besoin, recalculé à chaque tic d'horloge. */
data class TideUiState(
    val load: TideLoadState,
    val settings: UserSettings,
    val now: Instant,
    val snapshot: TideSnapshot?,
    val moon: MoonInfo,
    val sun: SunTimes,
    val apiKeyConfigured: Boolean,
) {
    val port get() = load.port
    val isDemo get() = load.data?.source == DataSource.DEMO
    val today: LocalDate get() = now.atZone(port.timeZone).toLocalDate()
}

class TideViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app.appContainer

    private val _load = MutableStateFlow(TideLoadState())
    private var loadJob: Job? = null

    /** Horloge : un tic toutes les 30 s seulement pendant que l'écran est visible. */
    private val ticker = flow {
        while (true) {
            emit(Instant.now())
            delay(30_000)
        }
    }

    val state: StateFlow<TideUiState?> = combine(_load, container.settings.settings, ticker) { load, settings, now ->
        TideUiState(
            load = load,
            settings = settings,
            now = now,
            snapshot = load.data?.let { TideCalculator.snapshot(now, it) },
            moon = MoonCalculator.info(now),
            sun = SunCalculator.times(now.atZone(load.port.timeZone).toLocalDate(), load.port.latitude, load.port.longitude),
            apiKeyConfigured = container.apiKeyConfigured,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Recharge à chaque changement de port ou de source (démo / réelle).
        viewModelScope.launch {
            container.settings.settings
                .distinctUntilChangedBy { it.portId to container.sourceFor(it) }
                .collect { load(force = false) }
        }
    }

    fun refresh() = load(force = true)

    private fun load(force: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val s = container.settings.current()
            val port = PortCatalog.require(s.portId)
            _load.update {
                if (it.port.id != port.id) TideLoadState(port = port) else it.copy(refreshing = true)
            }
            val result = container.loadTides(port, force)
            _load.value = when (result) {
                is TideResult.Fresh -> TideLoadState(port, result.data, statusFor(result.data, null))
                is TideResult.Cached -> TideLoadState(port, result.data, statusFor(result.data, result.error), result.error)
                is TideResult.Failure -> TideLoadState(port, null, SyncStatus.ERROR, result.error, result.expired?.fetchedAt)
            }
        }
    }

    private fun statusFor(data: TideDataSet, error: TideProviderException?) = when {
        !data.source.isReal -> SyncStatus.DEMO
        error != null -> SyncStatus.OFFLINE
        else -> SyncStatus.UP_TO_DATE
    }

    companion object {
        /** Au-delà, les données réelles sont signalées comme anciennes même sans erreur. */
        val STALE_AFTER: Duration = Duration.ofHours(36)
    }
}
