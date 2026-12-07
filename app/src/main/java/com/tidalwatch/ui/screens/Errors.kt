package com.tidalwatch.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tidalwatch.R
import com.tidalwatch.core.provider.TideProviderException

/** Message clair pour chaque type d'erreur du fournisseur. */
@Composable
fun errorText(e: TideProviderException?): String = stringResource(
    when (e) {
        is TideProviderException.MissingApiKey -> R.string.error_missing_key
        is TideProviderException.Unauthorized -> R.string.error_unauthorized
        is TideProviderException.QuotaExceeded -> R.string.error_quota
        is TideProviderException.Network -> R.string.error_network
        is TideProviderException.StationUnavailable -> R.string.no_station
        is TideProviderException.Http, is TideProviderException.InvalidResponse -> R.string.error_server
        null -> R.string.error_no_data
    },
)
