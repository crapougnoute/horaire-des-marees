package com.tidalwatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tidalwatch.appContainer
import com.tidalwatch.core.astro.MoonCalculator
import com.tidalwatch.core.astro.MoonInfo
import com.tidalwatch.core.astro.SunCalculator
import com.tidalwatch.core.astro.SunTimes
import com.tidalwatch.data.astro.OnlineAstro
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.provider.TideProviderException
import com.tidalwatch.core.repository.TideResult
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.core.tide.TideSnapshot
import com.tidalwatch.data.prefs.UserSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

/** État des données affiché par l'indicateur discret du tableau de bord. */
enum class SyncStatus {
    LOADING,
    /** Prédictions calculées et à jour. */
    UP_TO_DATE,
    /** Aucune donnée utilisable (ex. lieu sans station). */
    ERROR,
}

data class TideLoadState(
    // Port par défaut tiré de la liste de base : ne charge pas le catalogue mondial sur le thread principal.
    val port: Port = PortCatalog.ports.first { it.id == PortCatalog.DEFAULT_PORT_ID },
    val data: TideDataSet? = null,
    val status: SyncStatus = SyncStatus.LOADING,
    val error: TideProviderException? = null,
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
) {
    val port get() = load.port
    val today: LocalDate get() = now.atZone(port.timeZone).toLocalDate()
}

class TideViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app.appContainer

    private val _load = MutableStateFlow(TideLoadState())
    private var loadJob: Job? = null

    /**
     * Horloge : un tic aligné sur chaque minute pleine, seulement pendant que l'écran est visible
     * (le compte à rebours change à la minute ; inutile de recalculer plus souvent).
     */
    private val ticker = flow {
        while (true) {
            val now = Instant.now()
            emit(now)
            delay(60_000 - now.toEpochMilli() % 60_000 + 50)
        }
    }

    /** Dernier état valide : conservé si un calcul échoue, pour ne jamais figer l'écran. */
    private var lastState: TideUiState? = null

    val state: StateFlow<TideUiState?> = combine(_load, container.settings.settings, ticker, OnlineAstro.version) { load, settings, now, _ ->
        try {
            val day = now.atZone(load.port.timeZone).toLocalDate()
            val local = SunCalculator.times(day, load.port.latitude, load.port.longitude)
            val online = OnlineAstro.get(load.port, day)
            TideUiState(
                load = load,
                settings = settings,
                now = now,
                snapshot = load.data?.let { TideCalculator.snapshot(now, it) },
                moon = MoonCalculator.info(now),
                sun = if (online != null) SunTimes(online.sunrise ?: local.sunrise, online.sunset ?: local.sunset) else local,
            ).also { lastState = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Repli sûr : on garde le dernier état connu plutôt que de tuer le flux (écran figé).
            lastState
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Recharge à chaque changement de port.
        viewModelScope.launch {
            container.settings.settings
                .distinctUntilChangedBy { it.portId }
                .collect { load(force = false) }
        }
    }

    fun refresh() = load(force = true)

    private fun load(force: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val s = container.settings.current()
                // Le catalogue mondial se charge hors du thread principal ; port inconnu : port par défaut.
                val port = withContext(Dispatchers.Default) {
                    PortCatalog.byId(s.portId) ?: PortCatalog.byId(PortCatalog.DEFAULT_PORT_ID)
                } ?: return@launch
                _load.update {
                    if (it.port.id != port.id) TideLoadState(port = port) else it.copy(refreshing = true)
                }
                // Lever / coucher officiels en ligne, en parallèle du calcul des marées (ignoré hors ligne).
                launch {
                    try {
                        if (OnlineAstro.sync(port, force = force)) com.tidalwatch.widget.TideWidgets.updateAll(getApplication())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Données en ligne facultatives : on ignore l'échec.
                    }
                }
                val result = container.loadTides(port, force)
                _load.value = when (result) {
                    is TideResult.Fresh -> TideLoadState(port, result.data, SyncStatus.UP_TO_DATE)
                    is TideResult.Cached -> TideLoadState(port, result.data, SyncStatus.UP_TO_DATE, result.error)
                    is TideResult.Failure -> TideLoadState(port, null, SyncStatus.ERROR, result.error)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Aucune exception ne doit remonter dans viewModelScope : on sort de l'état « chargement ».
                _load.update { it.copy(refreshing = false, status = if (it.data == null) SyncStatus.ERROR else it.status) }
            }
        }
    }
}
