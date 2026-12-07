package com.tidalwatch.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tidalwatch.R
import com.tidalwatch.core.provider.TideProviderException

/** Message clair pour chaque type d'erreur du fournisseur. */
@Composable
fun errorText(e: TideProviderException?): String = stringResource(
    when (e) {
        is TideProviderException.StationUnavailable -> R.string.no_station
        is TideProviderException.Unexpected -> R.string.error_unexpected
        null -> R.string.error_no_data
    },
)
