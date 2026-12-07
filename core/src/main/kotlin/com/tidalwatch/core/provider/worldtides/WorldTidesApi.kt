package com.tidalwatch.core.provider.worldtides

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.QueryName

/** API WorldTides v3 — https://www.worldtides.info/apidocs */
interface WorldTidesApi {
    @GET("api/v3")
    suspend fun tides(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("start") startEpochSeconds: Long,
        @Query("length") lengthSeconds: Long,
        @Query("datum") datum: String,
        @Query("key") key: String,
        @Query("step") stepSeconds: Int? = null,
        @QueryName flags: List<String>,
    ): Response<ResponseBody>
}

@Serializable
data class WorldTidesResponse(
    val status: Int = 0,
    val error: String? = null,
    val callCount: Int? = null,
    val requestDatum: String? = null,
    val responseDatum: String? = null,
    val station: String? = null,
    val atlas: String? = null,
    val copyright: String? = null,
    val heights: List<WtHeight> = emptyList(),
    val extremes: List<WtExtreme> = emptyList(),
)

@Serializable
data class WtHeight(val dt: Long, val height: Double)

@Serializable
data class WtExtreme(
    val dt: Long,
    val height: Double,
    @SerialName("type") val type: String,
)
