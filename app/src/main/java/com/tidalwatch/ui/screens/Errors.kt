package com.tidalwatch.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tidalwatch.R
import com.tidalwatch.core.provider.TideProviderException
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import androidx.wear.compose.material3.Text

/** Message clair pour chaque type d'erreur du fournisseur. */
@Composable
fun errorText(e: TideProviderException?): String = stringResource(
    when (e) {
        is TideProviderException.StationUnavailable -> R.string.no_station
        is TideProviderException.Unexpected -> R.string.error_unexpected
        null -> R.string.error_no_data
    },
)

/** Texte « Chargement… » centré, pour les écrans dont l'état n'est pas encore prêt (au lieu d'un écran vide). */
@Composable
fun LoadingMessage() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.loading), style = TidalType.body, color = LocalTidalColors.current.textMuted)
    }
}
