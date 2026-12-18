package com.tidalwatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tidalwatch.appContainer
import com.tidalwatch.complication.ComplicationUpdater
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.Port
import com.tidalwatch.location.NearestPortLocator
import com.tidalwatch.notifications.TideAlertScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PortsUiState(
    val query: String = "",
    val results: List<Port> = PortCatalog.ports,
    val favorites: List<Port> = emptyList(),
    val selectedId: String = PortCatalog.DEFAULT_PORT_ID,
    val favoriteIds: Set<String> = emptySet(),
)

sealed interface LocateState {
    data object Idle : LocateState
    data object Searching : LocateState
    data class Found(val port: Port, val distanceKm: Double) : LocateState
    data object Unavailable : LocateState
}

class PortsViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app.appContainer
    private val locator = NearestPortLocator(app)
    private val query = MutableStateFlow("")
    private val _locate = MutableStateFlow<LocateState>(LocateState.Idle)
    val locate: StateFlow<LocateState> = _locate.asStateFlow()

    val state: StateFlow<PortsUiState> = combine(query, container.settings.settings) { q, s ->
        try {
            PortsUiState(
                query = q,
                results = PortCatalog.search(q),
                favorites = s.favorites.mapNotNull { PortCatalog.byId(it) }.sortedBy { it.name },
                selectedId = s.portId,
                favoriteIds = s.favorites,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Repli sûr : liste de base, pour ne pas figer l'écran.
            PortsUiState(query = q, selectedId = s.portId, favoriteIds = s.favorites)
        }
    }
        // Le catalogue mondial (2 000+ stations) se charge et se filtre hors du thread principal.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PortsUiState())

    fun setQuery(q: String) { query.value = q.trim() }

    fun select(port: Port) {
        if (!port.dataAvailable) return
        viewModelScope.launch {
            try {
                container.settings.selectPort(port.id)
                // Complications et alertes suivent le port principal.
                ComplicationUpdater.requestAll(getApplication())
                TideAlertScheduler.reschedule(getApplication(), container)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Échec d'écriture des préférences : le port reste inchangé, pas de plantage.
            }
        }
    }

    fun toggleFavorite(port: Port) = viewModelScope.launch {
        try {
            container.settings.toggleFavorite(port.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Échec d'écriture des préférences : ignoré, pas de plantage.
        }
    }

    fun hasLocationPermission() = locator.hasPermission()

    fun locateNearest() {
        _locate.value = LocateState.Searching
        viewModelScope.launch {
            _locate.value = try {
                locator.locate()?.let { LocateState.Found(it.first, it.second) } ?: LocateState.Unavailable
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // SecurityException (permission retirée), service de localisation absent, etc.
                LocateState.Unavailable
            }
        }
    }

    /** Permission de localisation refusée : l'écran affiche « position indisponible ». */
    fun markLocateUnavailable() { _locate.value = LocateState.Unavailable }

    fun resetLocate() { _locate.value = LocateState.Idle }
}
