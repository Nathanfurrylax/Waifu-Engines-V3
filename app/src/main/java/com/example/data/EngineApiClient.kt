package com.example.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface WaifuEngineApi {
  @GET("health") suspend fun health(): HealthResponseDto

  @GET("characters")
  suspend fun listCharacters(@Query("query") query: String = ""): List<CharacterSummaryDto>

  @GET("favorites") suspend fun listFavorites(): List<CharacterSummaryDto>

  @POST("favorites/{id}") suspend fun addFavorite(@Path("id") id: String)

  @DELETE("favorites/{id}") suspend fun removeFavorite(@Path("id") id: String)

  @POST("ratings/{id}") suspend fun rateCharacter(@Path("id") id: String, @Body body: RatingRequestDto)

  @POST("feedback/{id}")
  suspend fun sendFeedback(@Path("id") id: String, @Body body: FeedbackRequestDto)

  @GET("recommendations") suspend fun getRecommendations(): List<RecommendationItemDto>

  @POST("recommendations/refresh") suspend fun refreshRecommendations(): List<RecommendationItemDto>

  @GET("recommendations/history") suspend fun getHistory(): List<SessionHistoryDto>

  @PUT("preferences/weights") suspend fun updateWeights(@Body body: WeightPreferencesDto)
}

object EngineApiClientFactory {
  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  fun normalizeBaseUrl(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    val withScheme =
      if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed
      else "http://$trimmed"
    val withPrefix = if (withScheme.endsWith("/api/v1")) withScheme else "$withScheme/api/v1"
    return "$withPrefix/"
  }

  fun create(rawBaseUrl: String, jwtToken: String): WaifuEngineApi {
    val logging =
      HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
    val client =
      OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .addInterceptor { chain ->
          val reqBuilder = chain.request().newBuilder()
          val cleanToken = jwtToken.trim()
          if (cleanToken.isNotEmpty()) {
            reqBuilder.addHeader("Authorization", "Bearer $cleanToken")
          }
          chain.proceed(reqBuilder.build())
        }
        .addInterceptor(logging)
        .build()

    return Retrofit.Builder()
      .baseUrl(normalizeBaseUrl(rawBaseUrl))
      .client(client)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(WaifuEngineApi::class.java)
  }
}
