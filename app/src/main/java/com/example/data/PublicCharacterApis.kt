package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

enum class PublicApiSource(val label: String, val badge: String) {
  ANILIST("AniList", "AniList GraphQL"),
  JIKAN("Jikan / MAL", "Jikan v4"),
  WAIFU_PICS("Waifu.pics SFW", "Waifu.pics"),
  BACKEND("API /api/v1/", "FastAPI"),
}

val ALLOWED_SFW_CATEGORIES =
  listOf(
    "waifu",
    "neko",
    "megumin",
    "shinobu",
    "smile",
    "wave",
    "wink",
    "happy",
    "dance",
    "pat",
    "hug",
    "cuddle",
    "blush",
    "smug",
    "awoo",
  )

// --- AniList GraphQL DTOs ---
@JsonClass(generateAdapter = true)
data class AniListGraphQlRequest(
  val query: String,
  val variables: Map<String, @JvmSuppressWildcards Any?> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class AniListResponse(val data: AniListData? = null)

@JsonClass(generateAdapter = true)
data class AniListData(@Json(name = "Page") val page: AniListPage? = null)

@JsonClass(generateAdapter = true)
data class AniListPage(val characters: List<AniListCharacter> = emptyList())

@JsonClass(generateAdapter = true)
data class AniListCharacter(
  val id: Int,
  val name: AniListName? = null,
  val description: String? = null,
  val gender: String? = null,
  val image: AniListImage? = null,
  val media: AniListMediaConnection? = null,
)

@JsonClass(generateAdapter = true)
data class AniListName(val full: String? = null)

@JsonClass(generateAdapter = true)
data class AniListImage(val large: String? = null, val medium: String? = null)

@JsonClass(generateAdapter = true)
data class AniListMediaConnection(val nodes: List<AniListMediaNode> = emptyList())

@JsonClass(generateAdapter = true)
data class AniListMediaNode(val title: AniListTitle? = null, val format: String? = null)

@JsonClass(generateAdapter = true)
data class AniListTitle(val romaji: String? = null, val english: String? = null)

// --- Jikan REST v4 DTOs ---
@JsonClass(generateAdapter = true)
data class JikanCharacterListResponse(val data: List<JikanCharacter> = emptyList())

@JsonClass(generateAdapter = true)
data class JikanCharacter(
  @Json(name = "mal_id") val malId: Int,
  val name: String = "",
  val nicknames: List<String> = emptyList(),
  val about: String? = null,
  val images: JikanImages? = null,
)

@JsonClass(generateAdapter = true)
data class JikanImages(val jpg: JikanImageUrl? = null, val webp: JikanImageUrl? = null)

@JsonClass(generateAdapter = true)
data class JikanImageUrl(@Json(name = "image_url") val imageUrl: String? = null)

// --- Waifu.pics SFW DTOs ---
@JsonClass(generateAdapter = true)
data class WaifuPicsSingleResponse(val url: String? = null)

@JsonClass(generateAdapter = true)
data class WaifuPicsManyRequest(val exclude: List<String> = emptyList())

@JsonClass(generateAdapter = true)
data class WaifuPicsManyResponse(val files: List<String> = emptyList())

private interface AniListApi {
  @POST("/") suspend fun query(@Body body: AniListGraphQlRequest): AniListResponse
}

private interface JikanApi {
  @GET("characters")
  suspend fun searchCharacters(
    @Query("q") query: String,
    @Query("limit") limit: Int = 20,
    @Query("order_by") orderBy: String = "favorites",
    @Query("sort") sort: String = "desc",
  ): JikanCharacterListResponse

  @GET("top/characters")
  suspend fun topCharacters(
    @Query("page") page: Int = 1,
    @Query("limit") limit: Int = 20,
  ): JikanCharacterListResponse
}

private interface WaifuPicsApi {
  @GET("sfw/{category}")
  suspend fun getRandomSfw(@Path("category") category: String): WaifuPicsSingleResponse

  @POST("many/sfw/{category}")
  suspend fun getManySfw(
    @Path("category") category: String,
    @Body body: WaifuPicsManyRequest = WaifuPicsManyRequest(),
  ): WaifuPicsManyResponse
}

interface PublicCatalogDataSource {
  suspend fun searchAniList(query: String): List<CharacterSummaryDto>

  suspend fun searchJikan(query: String): List<CharacterSummaryDto>

  suspend fun fetchWaifuPicsGallery(category: String): List<CharacterSummaryDto>

  suspend fun fetchRandomWaifuPic(category: String): String?
}

object PublicApiParser {
  private val spoilerRegex = Regex("~!.*?!~", RegexOption.DOT_MATCHES_ALL)
  private val htmlTagRegex = Regex("<[^>]+>")

  fun cleanAniListDescription(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return raw
      .replace(spoilerRegex, "")
      .replace(htmlTagRegex, "")
      .replace("__", "")
      .replace("**", "")
      .trim()
      .take(1000)
  }

  fun validateSfwCategory(raw: String): String {
    val clean = raw.trim().lowercase()
    require(clean in ALLOWED_SFW_CATEGORIES) {
      "Catégorie non autorisée : seules les catégories SFW sont supportées."
    }
    return clean
  }

  fun stableWaifuPicsId(category: String, url: String): String {
    val digest = MessageDigest.getInstance("SHA-1").digest(url.toByteArray(Charsets.UTF_8))
    val shortHex = digest.take(6).joinToString("") { "%02x".format(it) }
    return "wp_${category}_$shortHex"
  }
}

class LivePublicCatalogClient : PublicCatalogDataSource {
  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  private val okHttp: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .addInterceptor { chain ->
        val req =
          chain
            .request()
            .newBuilder()
            .header("User-Agent", "WaifuEngineAndroid/0.2")
            .header("Accept", "application/json")
            .build()
        chain.proceed(req)
      }
      .build()

  private val aniListApi: AniListApi =
    Retrofit.Builder()
      .baseUrl("https://graphql.anilist.co/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AniListApi::class.java)

  private val jikanApi: JikanApi =
    Retrofit.Builder()
      .baseUrl("https://api.jikan.moe/v4/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(JikanApi::class.java)

  private val waifuPicsApi: WaifuPicsApi =
    Retrofit.Builder()
      .baseUrl("https://api.waifu.pics/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(WaifuPicsApi::class.java)

  override suspend fun searchAniList(query: String): List<CharacterSummaryDto> {
    val cleanQuery = query.trim().takeIf { it.isNotEmpty() }
    val gql =
      """
      query (${'$'}search: String, ${'$'}page: Int, ${'$'}perPage: Int) {
        Page(page: ${'$'}page, perPage: ${'$'}perPage) {
          characters(search: ${'$'}search, sort: FAVOURITES_DESC) {
            id
            name { full }
            description(asHtml: false)
            gender
            image { large medium }
            media(page: 1, perPage: 1, sort: POPULARITY_DESC) {
              nodes {
                title { romaji english }
                format
              }
            }
          }
        }
      }
      """
        .trimIndent()
    val resp =
      aniListApi.query(
        AniListGraphQlRequest(
          query = gql,
          variables = mapOf("search" to cleanQuery, "page" to 1, "perPage" to 20),
        )
      )
    return resp.data?.page?.characters.orEmpty().map { ch ->
      val media = ch.media?.nodes?.firstOrNull()
      val universe = media?.title?.english ?: media?.title?.romaji
      val traits = buildList {
        if (!universe.isNullOrBlank()) {
          add(TraitItemDto("universe", universe, "confirmed", confidence = 0.9))
        }
        if (!ch.gender.isNullOrBlank()) {
          add(TraitItemDto("gender", ch.gender.lowercase(), "confirmed", confidence = 0.85))
        }
      }
      CharacterSummaryDto(
        id = "anilist_${ch.id}",
        slug = "anilist-${ch.id}",
        canonicalName = ch.name?.full?.ifBlank { "AniList #${ch.id}" } ?: "AniList #${ch.id}",
        universe = universe,
        description = PublicApiParser.cleanAniListDescription(ch.description),
        archetype = media?.format,
        traits = traits,
        imageUrl = ch.image?.large ?: ch.image?.medium,
        source = "AniList",
      )
    }
  }

  override suspend fun searchJikan(query: String): List<CharacterSummaryDto> {
    val cleanQuery = query.trim()
    val resp =
      if (cleanQuery.isEmpty()) jikanApi.topCharacters(page = 1, limit = 20)
      else jikanApi.searchCharacters(query = cleanQuery, limit = 20)
    return resp.data.map { ch ->
      val safeId = "jikan_${ch.malId}"
      val image = ch.images?.jpg?.imageUrl ?: ch.images?.webp?.imageUrl
      CharacterSummaryDto(
        id = safeId,
        slug = "jikan-${ch.malId}",
        canonicalName = ch.name.ifBlank { "MAL #${ch.malId}" },
        universe = ch.nicknames.firstOrNull()?.takeIf { it.isNotBlank() },
        description = ch.about.orEmpty().trim().take(1000),
        archetype = null,
        traits = emptyList(),
        imageUrl = image,
        source = "Jikan / MAL",
      )
    }
  }

  override suspend fun fetchWaifuPicsGallery(category: String): List<CharacterSummaryDto> {
    val safeCat = PublicApiParser.validateSfwCategory(category)
    val resp = waifuPicsApi.getManySfw(safeCat)
    return resp.files
      .filter { it.startsWith("https://") }
      .distinct()
      .take(20)
      .map { url ->
        val id = PublicApiParser.stableWaifuPicsId(safeCat, url)
        CharacterSummaryDto(
          id = id,
          slug = id.replace("_", "-"),
          canonicalName = "Illustration SFW ($safeCat)",
          universe = "Waifu.pics SFW",
          description =
            "Image SFW aléatoire fournie par waifu.pics (aucune métadonnée de traits inventée).",
          archetype = safeCat,
          traits = emptyList(),
          imageUrl = url,
          source = "Waifu.pics",
        )
      }
  }

  override suspend fun fetchRandomWaifuPic(category: String): String? {
    val safeCat = PublicApiParser.validateSfwCategory(category)
    val url = waifuPicsApi.getRandomSfw(safeCat).url
    return url?.takeIf { it.startsWith("https://") }
  }
}
