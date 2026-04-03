package one.wabbit.web.fred

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.plugins.pluginOrNull
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import one.wabbit.web.common.Etiquette
import one.wabbit.web.common.RetryAction
import one.wabbit.web.common.RetryPolicy
import one.wabbit.web.common.Schedule
import one.wabbit.web.common.Timeouts
import one.wabbit.web.common.applyEtiquette
import one.wabbit.web.common.applyTimeouts
import one.wabbit.web.common.runWithRetry
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

@Serializable
data class FredCategory(
    val id: Int,
    val name: String,
    @SerialName("parent_id") val parentId: Int? = null,
)

@Serializable
data class FredCategoriesResponse(
    @SerialName("categories") val categories: List<FredCategory> = emptyList(),
)

@Serializable
data class FredRelease(
    val id: Int,
    @SerialName("realtime_start") val realtimeStart: String? = null,
    @SerialName("realtime_end") val realtimeEnd: String? = null,
    val name: String,
    @SerialName("press_release") val pressRelease: Boolean? = null,
    val link: String? = null,
    @SerialName("notes") val notes: String? = null,
)

@Serializable
data class FredSource(
    val id: Int,
    @SerialName("realtime_start") val realtimeStart: String? = null,
    @SerialName("realtime_end") val realtimeEnd: String? = null,
    val name: String,
    val link: String? = null,
    @SerialName("notes") val notes: String? = null,
)

@Serializable
data class FredReleasesResponse(
    @SerialName("realtime_start") val realtimeStart: String? = null,
    @SerialName("realtime_end") val realtimeEnd: String? = null,
    @SerialName("order_by") val orderBy: String? = null,
    @SerialName("sort_order") val sortOrder: String? = null,
    val count: Int? = null,
    val offset: Int? = null,
    val limit: Int? = null,
    @SerialName("releases") val releases: List<FredRelease> = emptyList(),
)

@Serializable
data class FredSourcesResponse(
    @SerialName("realtime_start") val realtimeStart: String? = null,
    @SerialName("realtime_end") val realtimeEnd: String? = null,
    @SerialName("order_by") val orderBy: String? = null,
    @SerialName("sort_order") val sortOrder: String? = null,
    val count: Int? = null,
    val offset: Int? = null,
    val limit: Int? = null,
    @SerialName("sources") val sources: List<FredSource> = emptyList(),
)

@Serializable
data class FredReleaseDate(
    @SerialName("release_id") val releaseId: Int? = null,
    @SerialName("release_name") val releaseName: String? = null,
    val date: String,
)

@Serializable
data class FredReleaseDatesResponse(
    @SerialName("realtime_start") val realtimeStart: String? = null,
    @SerialName("realtime_end") val realtimeEnd: String? = null,
    @SerialName("order_by") val orderBy: String? = null,
    @SerialName("sort_order") val sortOrder: String? = null,
    val count: Int? = null,
    val offset: Int? = null,
    val limit: Int? = null,
    @SerialName("release_dates") val releaseDates: List<FredReleaseDate> = emptyList(),
)

@Serializable
data class FredSeries(
    val id: String,
    @SerialName("realtime_start") val realtimeStart: String? = null,
    @SerialName("realtime_end") val realtimeEnd: String? = null,
    val title: String,
    @SerialName("observation_start") val observationStart: String? = null,
    @SerialName("observation_end") val observationEnd: String? = null,
    val frequency: String? = null,
    @SerialName("frequency_short") val frequencyShort: String? = null,
    val units: String? = null,
    @SerialName("units_short") val unitsShort: String? = null,
    @SerialName("seasonal_adjustment") val seasonalAdjustment: String? = null,
    @SerialName("seasonal_adjustment_short") val seasonalAdjustmentShort: String? = null,
    @SerialName("last_updated") val lastUpdated: String? = null,
    val popularity: Int? = null,
    @SerialName("group_popularity") val groupPopularity: Int? = null,
    val notes: String? = null,
)

@Serializable
data class FredSeriesListResponse(
    @SerialName("realtime_start") val realtimeStart: String? = null,
    @SerialName("realtime_end") val realtimeEnd: String? = null,
    @SerialName("order_by") val orderBy: String? = null,
    @SerialName("sort_order") val sortOrder: String? = null,
    val count: Int? = null,
    val offset: Int? = null,
    val limit: Int? = null,
    @SerialName("seriess") val series: List<FredSeries> = emptyList(),
)

@Serializable
data class FredObservation(
    @SerialName("realtime_start") val realtimeStart: String? = null,
    @SerialName("realtime_end") val realtimeEnd: String? = null,
    val date: String,
    val value: String,
)

@Serializable
data class FredObservationsResponse(
    @SerialName("realtime_start") val realtimeStart: String? = null,
    @SerialName("realtime_end") val realtimeEnd: String? = null,
    @SerialName("observation_start") val observationStart: String? = null,
    @SerialName("observation_end") val observationEnd: String? = null,
    val units: String? = null,
    @SerialName("output_type") val outputType: Int? = null,
    @SerialName("file_type") val fileType: String? = null,
    @SerialName("order_by") val orderBy: String? = null,
    @SerialName("sort_order") val sortOrder: String? = null,
    val count: Int? = null,
    val offset: Int? = null,
    val limit: Int? = null,
    @SerialName("observations") val observations: List<FredObservation> = emptyList(),
)

@Serializable
data class FredVintageDatesResponse(
    @SerialName("realtime_start") val realtimeStart: String? = null,
    @SerialName("realtime_end") val realtimeEnd: String? = null,
    @SerialName("order_by") val orderBy: String? = null,
    @SerialName("sort_order") val sortOrder: String? = null,
    val count: Int? = null,
    val offset: Int? = null,
    val limit: Int? = null,
    @SerialName("vintage_dates") val vintageDates: List<String> = emptyList(),
)

data class FredSeriesObservationsRequest(
    val seriesId: String,
    val realtimeStart: String? = null,
    val realtimeEnd: String? = null,
    val observationStart: String? = null,
    val observationEnd: String? = null,
    val limit: Int? = null,
    val offset: Int? = null,
    val sortOrder: String? = null,
    val units: String? = null,
    val frequency: String? = null,
    val aggregationMethod: String? = null,
    val outputType: Int? = null,
    val vintageDates: List<String> = emptyList(),
    val extraParameters: Map<String, String> = emptyMap(),
) {
    init {
        require(seriesId.isNotBlank()) { "seriesId must not be blank" }
        require(limit == null || limit >= 0) { "limit must be non-negative" }
        require(offset == null || offset >= 0) { "offset must be non-negative" }
        require(outputType == null || outputType >= 1) { "outputType must be at least 1" }
        require(vintageDates.all { it.isNotBlank() }) { "vintageDates must not be blank" }
        require(extraParameters.keys.all { it.isNotBlank() }) { "extra parameter names must not be blank" }
        require(extraParameters.values.all { it.isNotBlank() }) { "extra parameter values must not be blank" }
    }
}

data class FredSeriesSearchRequest(
    val searchText: String,
    val searchType: String? = null,
    val realtimeStart: String? = null,
    val realtimeEnd: String? = null,
    val limit: Int? = null,
    val offset: Int? = null,
    val orderBy: String? = null,
    val sortOrder: String? = null,
    val filterVariable: String? = null,
    val filterValue: String? = null,
    val tagNames: List<String> = emptyList(),
    val excludeTagNames: List<String> = emptyList(),
    val extraParameters: Map<String, String> = emptyMap(),
) {
    init {
        require(searchText.isNotBlank()) { "searchText must not be blank" }
        require(limit == null || limit >= 0) { "limit must be non-negative" }
        require(offset == null || offset >= 0) { "offset must be non-negative" }
        require(tagNames.all { it.isNotBlank() }) { "tagNames must not be blank" }
        require(excludeTagNames.all { it.isNotBlank() }) { "excludeTagNames must not be blank" }
        require(extraParameters.keys.all { it.isNotBlank() }) { "extra parameter names must not be blank" }
        require(extraParameters.values.all { it.isNotBlank() }) { "extra parameter values must not be blank" }
    }
}

data class FredCategorySeriesRequest(
    val categoryId: Int,
    val realtimeStart: String? = null,
    val realtimeEnd: String? = null,
    val limit: Int? = null,
    val offset: Int? = null,
    val orderBy: String? = null,
    val sortOrder: String? = null,
    val filterVariable: String? = null,
    val filterValue: String? = null,
    val tagNames: List<String> = emptyList(),
    val excludeTagNames: List<String> = emptyList(),
    val extraParameters: Map<String, String> = emptyMap(),
) {
    init {
        require(categoryId >= 0) { "categoryId must be non-negative" }
        require(limit == null || limit >= 0) { "limit must be non-negative" }
        require(offset == null || offset >= 0) { "offset must be non-negative" }
        require(tagNames.all { it.isNotBlank() }) { "tagNames must not be blank" }
        require(excludeTagNames.all { it.isNotBlank() }) { "excludeTagNames must not be blank" }
        require(extraParameters.keys.all { it.isNotBlank() }) { "extra parameter names must not be blank" }
        require(extraParameters.values.all { it.isNotBlank() }) { "extra parameter values must not be blank" }
    }
}

data class FredVintageDatesRequest(
    val seriesId: String,
    val realtimeStart: String? = null,
    val realtimeEnd: String? = null,
    val limit: Int? = null,
    val offset: Int? = null,
    val sortOrder: String? = null,
    val extraParameters: Map<String, String> = emptyMap(),
) {
    init {
        require(seriesId.isNotBlank()) { "seriesId must not be blank" }
        require(limit == null || limit >= 0) { "limit must be non-negative" }
        require(offset == null || offset >= 0) { "offset must be non-negative" }
        require(extraParameters.keys.all { it.isNotBlank() }) { "extra parameter names must not be blank" }
        require(extraParameters.values.all { it.isNotBlank() }) { "extra parameter values must not be blank" }
    }
}

data class FredReleasesRequest(
    val realtimeStart: String? = null,
    val realtimeEnd: String? = null,
    val limit: Int? = null,
    val offset: Int? = null,
    val orderBy: String? = null,
    val sortOrder: String? = null,
    val extraParameters: Map<String, String> = emptyMap(),
) {
    init {
        require(limit == null || limit >= 0) { "limit must be non-negative" }
        require(offset == null || offset >= 0) { "offset must be non-negative" }
        require(extraParameters.keys.all { it.isNotBlank() }) { "extra parameter names must not be blank" }
        require(extraParameters.values.all { it.isNotBlank() }) { "extra parameter values must not be blank" }
    }
}

data class FredReleaseDatesRequest(
    val releaseId: Int,
    val realtimeStart: String? = null,
    val realtimeEnd: String? = null,
    val limit: Int? = null,
    val offset: Int? = null,
    val sortOrder: String? = null,
    val includeReleaseDatesWithNoData: Boolean? = null,
    val extraParameters: Map<String, String> = emptyMap(),
) {
    init {
        require(releaseId >= 0) { "releaseId must be non-negative" }
        require(limit == null || limit >= 0) { "limit must be non-negative" }
        require(offset == null || offset >= 0) { "offset must be non-negative" }
        require(extraParameters.keys.all { it.isNotBlank() }) { "extra parameter names must not be blank" }
        require(extraParameters.values.all { it.isNotBlank() }) { "extra parameter values must not be blank" }
    }
}

data class FredSourcesRequest(
    val realtimeStart: String? = null,
    val realtimeEnd: String? = null,
    val limit: Int? = null,
    val offset: Int? = null,
    val orderBy: String? = null,
    val sortOrder: String? = null,
    val extraParameters: Map<String, String> = emptyMap(),
) {
    init {
        require(limit == null || limit >= 0) { "limit must be non-negative" }
        require(offset == null || offset >= 0) { "offset must be non-negative" }
        require(extraParameters.keys.all { it.isNotBlank() }) { "extra parameter names must not be blank" }
        require(extraParameters.values.all { it.isNotBlank() }) { "extra parameter values must not be blank" }
    }
}

data class FredSourceReleasesRequest(
    val sourceId: Int,
    val realtimeStart: String? = null,
    val realtimeEnd: String? = null,
    val limit: Int? = null,
    val offset: Int? = null,
    val orderBy: String? = null,
    val sortOrder: String? = null,
    val extraParameters: Map<String, String> = emptyMap(),
) {
    init {
        require(sourceId >= 0) { "sourceId must be non-negative" }
        require(limit == null || limit >= 0) { "limit must be non-negative" }
        require(offset == null || offset >= 0) { "offset must be non-negative" }
        require(extraParameters.keys.all { it.isNotBlank() }) { "extra parameter names must not be blank" }
        require(extraParameters.values.all { it.isNotBlank() }) { "extra parameter values must not be blank" }
    }
}

@Serializable
private data class FredErrorEnvelope(
    @SerialName("error_code") val errorCode: Int? = null,
    @SerialName("error_message") val errorMessage: String? = null,
)

private data class RawFredResponse(
    val endpoint: String,
    val url: String,
    val status: Int,
    val body: String,
    val duration: Duration,
)

sealed class FredApiError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class InvalidInput(message: String) : FredApiError(message)

    class Http(
        val url: String,
        val status: Int,
        val bodySample: String?,
        val fredErrorCode: Int? = null,
        val fredErrorMessage: String? = null,
        cause: Throwable? = null,
    ) : FredApiError(
            buildString {
                append("HTTP ")
                append(status)
                append(" from ")
                append(url)
                if (fredErrorCode != null || !fredErrorMessage.isNullOrBlank()) {
                    append(" [FRED")
                    fredErrorCode?.let {
                        append(' ')
                        append(it)
                    }
                    if (!fredErrorMessage.isNullOrBlank()) {
                        append(": ")
                        append(fredErrorMessage)
                    }
                    append(']')
                }
                if (!bodySample.isNullOrBlank()) {
                    append(", body sample: ")
                    append(bodySample.take(256))
                }
            },
            cause,
        )

    class RateLimit(
        val url: String,
        val retryAfter: String?,
        val bodySample: String?,
        cause: Throwable? = null,
    ) : FredApiError(
            buildString {
                append("Rate limit exceeded for ")
                append(url)
                if (!retryAfter.isNullOrBlank()) {
                    append(" (Retry-After: ")
                    append(retryAfter)
                    append(')')
                }
                if (!bodySample.isNullOrBlank()) {
                    append(", body sample: ")
                    append(bodySample.take(256))
                }
            },
            cause,
        )

    class Network(
        val url: String,
        cause: Throwable,
    ) : FredApiError(
            "Network failure talking to $url: ${cause::class.simpleName}: ${cause.message}",
            cause,
        )

    class Parse(
        val url: String,
        val bodySample: String,
        cause: Throwable,
    ) : FredApiError(
            "Failed to parse FRED response from $url: ${cause::class.simpleName}: ${cause.message}; body sample: ${bodySample.take(256)}",
            cause,
        )
}

typealias FredRetryPolicy = RetryPolicy<FredApiError>

interface FredApi {
    data class RequestTrace(
        val endpoint: String,
        val url: String,
        val status: Int?,
        val duration: Duration?,
        val responseBody: String?,
        val error: FredApiError?,
    )

    data class Config(
        val baseUrl: String = "https://api.stlouisfed.org/fred",
        val apiKey: String? = null,
        val etiquette: Etiquette = Etiquette("one.wabbit.web.fred/0.1"),
        val timeouts: Timeouts = Timeouts(
            request = 30.seconds,
            connect = 30.seconds,
            socket = 30.seconds,
        ),
        val retryPolicy: FredRetryPolicy? = defaultFredRetryPolicy(),
        val onRequestTrace: ((RequestTrace) -> Unit)? = null,
    ) {
        init {
            require(baseUrl.isNotBlank()) { "baseUrl must not be blank" }
            require(apiKey == null || apiKey.isNotBlank()) { "apiKey must not be blank" }
        }
    }

    val config: Config

    suspend fun getSeries(
        seriesId: String,
        realtimeStart: String? = null,
        realtimeEnd: String? = null,
    ): FredSeries

    suspend fun getSeriesObservations(request: FredSeriesObservationsRequest): FredObservationsResponse

    suspend fun searchSeries(request: FredSeriesSearchRequest): FredSeriesListResponse

    suspend fun getSeriesVintageDates(request: FredVintageDatesRequest): FredVintageDatesResponse

    suspend fun getSeriesCategories(
        seriesId: String,
        realtimeStart: String? = null,
        realtimeEnd: String? = null,
    ): FredCategoriesResponse

    suspend fun getSeriesRelease(
        seriesId: String,
        realtimeStart: String? = null,
        realtimeEnd: String? = null,
    ): FredRelease

    suspend fun getCategory(categoryId: Int = 0): FredCategory

    suspend fun getCategoryChildren(categoryId: Int = 0): FredCategoriesResponse

    suspend fun getCategorySeries(request: FredCategorySeriesRequest): FredSeriesListResponse

    suspend fun getReleases(request: FredReleasesRequest = FredReleasesRequest()): FredReleasesResponse

    suspend fun getRelease(releaseId: Int): FredRelease

    suspend fun getReleaseDates(request: FredReleaseDatesRequest): FredReleaseDatesResponse

    suspend fun getSources(request: FredSourcesRequest = FredSourcesRequest()): FredSourcesResponse

    suspend fun getSource(sourceId: Int): FredSource

    suspend fun getSourceReleases(request: FredSourceReleasesRequest): FredReleasesResponse

    companion object {
        fun defaultFredRetryPolicy(): FredRetryPolicy {
            val schedule =
                Schedule.retries(
                    maxRetries = 4,
                    baseDelay = 200.milliseconds,
                    maxDelay = 5.seconds,
                    jitterFactor = 0.2,
                )

            return RetryPolicy(schedule) { error, _ ->
                when (error) {
                    is FredApiError.Network,
                    is FredApiError.RateLimit -> RetryAction.Retry()
                    is FredApiError.Http -> {
                        if (error.status in 500..599) RetryAction.Retry() else RetryAction.Stop
                    }
                    is FredApiError.InvalidInput,
                    is FredApiError.Parse -> RetryAction.Stop
                }
            }
        }
    }
}

class KtorFredApi(
    private val httpClient: HttpClient,
    override val config: FredApi.Config = FredApi.Config(),
) : FredApi {
    init {
        requireNotNull(httpClient.pluginOrNull(HttpTimeout)) {
            "HttpClient must install HttpTimeout"
        }
    }

    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
            coerceInputValues = true
        }

    override suspend fun getSeries(
        seriesId: String,
        realtimeStart: String?,
        realtimeEnd: String?,
    ): FredSeries {
        val normalizedSeriesId = seriesId.trim()
        if (normalizedSeriesId.isEmpty()) {
            throw FredApiError.InvalidInput("seriesId must not be blank")
        }

        val response =
            decode(
                path = "/series",
                serializer = FredSeriesListResponse.serializer(),
            ) {
                parameter("series_id", normalizedSeriesId)
                realtimeStart?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("realtime_start", it) }
                realtimeEnd?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("realtime_end", it) }
            }

        return response.series.firstOrNull()
            ?: throw FredApiError.Parse(
                url = "${config.baseUrl.normalizedBaseUrl()}/series",
                bodySample = "No series returned for '$normalizedSeriesId'",
                cause = IllegalStateException("No series returned"),
            )
    }

    override suspend fun getSeriesObservations(request: FredSeriesObservationsRequest): FredObservationsResponse {
        val normalized = request.normalized()
        return decode(
            path = "/series/observations",
            serializer = FredObservationsResponse.serializer(),
        ) {
            parameter("series_id", normalized.seriesId)
            normalized.realtimeStart?.let { parameter("realtime_start", it) }
            normalized.realtimeEnd?.let { parameter("realtime_end", it) }
            normalized.observationStart?.let { parameter("observation_start", it) }
            normalized.observationEnd?.let { parameter("observation_end", it) }
            normalized.limit?.let { parameter("limit", it) }
            normalized.offset?.let { parameter("offset", it) }
            normalized.sortOrder?.let { parameter("sort_order", it) }
            normalized.units?.let { parameter("units", it) }
            normalized.frequency?.let { parameter("frequency", it) }
            normalized.aggregationMethod?.let { parameter("aggregation_method", it) }
            normalized.outputType?.let { parameter("output_type", it) }
            if (normalized.vintageDates.isNotEmpty()) {
                parameter("vintage_dates", normalized.vintageDates.joinToString(","))
            }
            normalized.extraParameters.forEach { (name, value) -> parameter(name, value) }
        }
    }

    override suspend fun searchSeries(request: FredSeriesSearchRequest): FredSeriesListResponse {
        val normalized = request.normalized()
        return decode(
            path = "/series/search",
            serializer = FredSeriesListResponse.serializer(),
        ) {
            parameter("search_text", normalized.searchText)
            normalized.searchType?.let { parameter("search_type", it) }
            normalized.realtimeStart?.let { parameter("realtime_start", it) }
            normalized.realtimeEnd?.let { parameter("realtime_end", it) }
            normalized.limit?.let { parameter("limit", it) }
            normalized.offset?.let { parameter("offset", it) }
            normalized.orderBy?.let { parameter("order_by", it) }
            normalized.sortOrder?.let { parameter("sort_order", it) }
            normalized.filterVariable?.let { parameter("filter_variable", it) }
            normalized.filterValue?.let { parameter("filter_value", it) }
            if (normalized.tagNames.isNotEmpty()) {
                parameter("tag_names", normalized.tagNames.joinToString(";"))
            }
            if (normalized.excludeTagNames.isNotEmpty()) {
                parameter("exclude_tag_names", normalized.excludeTagNames.joinToString(";"))
            }
            normalized.extraParameters.forEach { (name, value) -> parameter(name, value) }
        }
    }

    override suspend fun getSeriesVintageDates(request: FredVintageDatesRequest): FredVintageDatesResponse {
        val normalized = request.normalized()
        return decode(
            path = "/series/vintagedates",
            serializer = FredVintageDatesResponse.serializer(),
        ) {
            parameter("series_id", normalized.seriesId)
            normalized.realtimeStart?.let { parameter("realtime_start", it) }
            normalized.realtimeEnd?.let { parameter("realtime_end", it) }
            normalized.limit?.let { parameter("limit", it) }
            normalized.offset?.let { parameter("offset", it) }
            normalized.sortOrder?.let { parameter("sort_order", it) }
            normalized.extraParameters.forEach { (name, value) -> parameter(name, value) }
        }
    }

    override suspend fun getSeriesCategories(
        seriesId: String,
        realtimeStart: String?,
        realtimeEnd: String?,
    ): FredCategoriesResponse {
        val normalizedSeriesId = seriesId.trim()
        if (normalizedSeriesId.isEmpty()) {
            throw FredApiError.InvalidInput("seriesId must not be blank")
        }

        return decode(
            path = "/series/categories",
            serializer = FredCategoriesResponse.serializer(),
        ) {
            parameter("series_id", normalizedSeriesId)
            realtimeStart?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("realtime_start", it) }
            realtimeEnd?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("realtime_end", it) }
        }
    }

    override suspend fun getSeriesRelease(
        seriesId: String,
        realtimeStart: String?,
        realtimeEnd: String?,
    ): FredRelease {
        val normalizedSeriesId = seriesId.trim()
        if (normalizedSeriesId.isEmpty()) {
            throw FredApiError.InvalidInput("seriesId must not be blank")
        }

        val response =
            decode(
                path = "/series/release",
                serializer = FredReleasesResponse.serializer(),
            ) {
                parameter("series_id", normalizedSeriesId)
                realtimeStart?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("realtime_start", it) }
                realtimeEnd?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("realtime_end", it) }
            }

        return response.releases.firstOrNull()
            ?: throw FredApiError.Parse(
                url = "${config.baseUrl.normalizedBaseUrl()}/series/release",
                bodySample = "No release returned for series '$normalizedSeriesId'",
                cause = IllegalStateException("No release returned"),
            )
    }

    override suspend fun getCategory(categoryId: Int): FredCategory {
        if (categoryId < 0) {
            throw FredApiError.InvalidInput("categoryId must be non-negative")
        }

        val response =
            decode(
                path = "/category",
                serializer = FredCategoriesResponse.serializer(),
            ) {
                parameter("category_id", categoryId)
            }

        return response.categories.firstOrNull()
            ?: throw FredApiError.Parse(
                url = "${config.baseUrl.normalizedBaseUrl()}/category",
                bodySample = "No category returned for '$categoryId'",
                cause = IllegalStateException("No category returned"),
            )
    }

    override suspend fun getCategoryChildren(categoryId: Int): FredCategoriesResponse {
        if (categoryId < 0) {
            throw FredApiError.InvalidInput("categoryId must be non-negative")
        }

        return decode(
            path = "/category/children",
            serializer = FredCategoriesResponse.serializer(),
        ) {
            parameter("category_id", categoryId)
        }
    }

    override suspend fun getCategorySeries(request: FredCategorySeriesRequest): FredSeriesListResponse {
        val normalized = request.normalized()
        return decode(
            path = "/category/series",
            serializer = FredSeriesListResponse.serializer(),
        ) {
            parameter("category_id", normalized.categoryId)
            normalized.realtimeStart?.let { parameter("realtime_start", it) }
            normalized.realtimeEnd?.let { parameter("realtime_end", it) }
            normalized.limit?.let { parameter("limit", it) }
            normalized.offset?.let { parameter("offset", it) }
            normalized.orderBy?.let { parameter("order_by", it) }
            normalized.sortOrder?.let { parameter("sort_order", it) }
            normalized.filterVariable?.let { parameter("filter_variable", it) }
            normalized.filterValue?.let { parameter("filter_value", it) }
            if (normalized.tagNames.isNotEmpty()) {
                parameter("tag_names", normalized.tagNames.joinToString(";"))
            }
            if (normalized.excludeTagNames.isNotEmpty()) {
                parameter("exclude_tag_names", normalized.excludeTagNames.joinToString(";"))
            }
            normalized.extraParameters.forEach { (name, value) -> parameter(name, value) }
        }
    }

    override suspend fun getReleases(request: FredReleasesRequest): FredReleasesResponse {
        val normalized = request.normalized()
        return decode(
            path = "/releases",
            serializer = FredReleasesResponse.serializer(),
        ) {
            normalized.realtimeStart?.let { parameter("realtime_start", it) }
            normalized.realtimeEnd?.let { parameter("realtime_end", it) }
            normalized.limit?.let { parameter("limit", it) }
            normalized.offset?.let { parameter("offset", it) }
            normalized.orderBy?.let { parameter("order_by", it) }
            normalized.sortOrder?.let { parameter("sort_order", it) }
            normalized.extraParameters.forEach { (name, value) -> parameter(name, value) }
        }
    }

    override suspend fun getRelease(releaseId: Int): FredRelease {
        if (releaseId < 0) {
            throw FredApiError.InvalidInput("releaseId must be non-negative")
        }

        val response =
            decode(
                path = "/release",
                serializer = FredReleasesResponse.serializer(),
            ) {
                parameter("release_id", releaseId)
            }

        return response.releases.firstOrNull()
            ?: throw FredApiError.Parse(
                url = "${config.baseUrl.normalizedBaseUrl()}/release",
                bodySample = "No release returned for '$releaseId'",
                cause = IllegalStateException("No release returned"),
            )
    }

    override suspend fun getReleaseDates(request: FredReleaseDatesRequest): FredReleaseDatesResponse {
        val normalized = request.normalized()
        return decode(
            path = "/release/dates",
            serializer = FredReleaseDatesResponse.serializer(),
        ) {
            parameter("release_id", normalized.releaseId)
            normalized.realtimeStart?.let { parameter("realtime_start", it) }
            normalized.realtimeEnd?.let { parameter("realtime_end", it) }
            normalized.limit?.let { parameter("limit", it) }
            normalized.offset?.let { parameter("offset", it) }
            normalized.sortOrder?.let { parameter("sort_order", it) }
            normalized.includeReleaseDatesWithNoData?.let { parameter("include_release_dates_with_no_data", it) }
            normalized.extraParameters.forEach { (name, value) -> parameter(name, value) }
        }
    }

    override suspend fun getSources(request: FredSourcesRequest): FredSourcesResponse {
        val normalized = request.normalized()
        return decode(
            path = "/sources",
            serializer = FredSourcesResponse.serializer(),
        ) {
            normalized.realtimeStart?.let { parameter("realtime_start", it) }
            normalized.realtimeEnd?.let { parameter("realtime_end", it) }
            normalized.limit?.let { parameter("limit", it) }
            normalized.offset?.let { parameter("offset", it) }
            normalized.orderBy?.let { parameter("order_by", it) }
            normalized.sortOrder?.let { parameter("sort_order", it) }
            normalized.extraParameters.forEach { (name, value) -> parameter(name, value) }
        }
    }

    override suspend fun getSource(sourceId: Int): FredSource {
        if (sourceId < 0) {
            throw FredApiError.InvalidInput("sourceId must be non-negative")
        }

        val response =
            decode(
                path = "/source",
                serializer = FredSourcesResponse.serializer(),
            ) {
                parameter("source_id", sourceId)
            }

        return response.sources.firstOrNull()
            ?: throw FredApiError.Parse(
                url = "${config.baseUrl.normalizedBaseUrl()}/source",
                bodySample = "No source returned for '$sourceId'",
                cause = IllegalStateException("No source returned"),
            )
    }

    override suspend fun getSourceReleases(request: FredSourceReleasesRequest): FredReleasesResponse {
        val normalized = request.normalized()
        return decode(
            path = "/source/releases",
            serializer = FredReleasesResponse.serializer(),
        ) {
            parameter("source_id", normalized.sourceId)
            normalized.realtimeStart?.let { parameter("realtime_start", it) }
            normalized.realtimeEnd?.let { parameter("realtime_end", it) }
            normalized.limit?.let { parameter("limit", it) }
            normalized.offset?.let { parameter("offset", it) }
            normalized.orderBy?.let { parameter("order_by", it) }
            normalized.sortOrder?.let { parameter("sort_order", it) }
            normalized.extraParameters.forEach { (name, value) -> parameter(name, value) }
        }
    }

    private suspend fun <T> decode(
        path: String,
        serializer: kotlinx.serialization.KSerializer<T>,
        builder: io.ktor.client.request.HttpRequestBuilder.() -> Unit = {},
    ): T {
        val raw = executeRequest(path, builder)
        try {
            return json.decodeFromString(serializer, raw.body).also {
                config.onRequestTrace?.invoke(
                    FredApi.RequestTrace(
                        endpoint = raw.endpoint,
                        url = raw.url,
                        status = raw.status,
                        duration = raw.duration,
                        responseBody = raw.body,
                        error = null,
                    ),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val error = FredApiError.Parse(raw.url, raw.body.safeBodySample(), e)
            config.onRequestTrace?.invoke(
                FredApi.RequestTrace(
                    endpoint = raw.endpoint,
                    url = raw.url,
                    status = raw.status,
                    duration = raw.duration,
                    responseBody = raw.body,
                    error = error,
                ),
            )
            throw error
        }
    }

    private suspend fun executeRequest(
        path: String,
        builder: io.ktor.client.request.HttpRequestBuilder.() -> Unit,
    ): RawFredResponse {
        val url = config.baseUrl.normalizedBaseUrl() + path
        val endpoint = path.removePrefix("/").ifBlank { "root" }
        val apiKey = requireApiKey()
        val execute =
            suspend {
                val mark = TimeSource.Monotonic.markNow()
                val response =
                    try {
                        httpClient.get(url) {
                            expectSuccess = false
                            applyEtiquette(config.etiquette)
                            applyTimeouts(config.timeouts)
                            accept(ContentType.Application.Json)
                            parameter("api_key", apiKey)
                            parameter("file_type", "json")
                            builder()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val error = FredApiError.Network(url, e)
                        config.onRequestTrace?.invoke(
                            FredApi.RequestTrace(
                                endpoint = endpoint,
                                url = url,
                                status = null,
                                duration = mark.elapsedNow(),
                                responseBody = null,
                                error = error,
                            ),
                        )
                        throw error
                    }

                val body = response.readBody()
                val duration = mark.elapsedNow()
                if (response.status.value == 429) {
                    val error =
                        FredApiError.RateLimit(
                        url = url,
                        retryAfter = response.headers[HttpHeaders.RetryAfter],
                        bodySample = body.safeBodySample(),
                    )
                    config.onRequestTrace?.invoke(
                        FredApi.RequestTrace(
                            endpoint = endpoint,
                            url = url,
                            status = response.status.value,
                            duration = duration,
                            responseBody = body,
                            error = error,
                        ),
                    )
                    throw error
                }
                if (!response.status.isSuccess()) {
                    val parsedError = parseFredError(body)
                    val error =
                        FredApiError.Http(
                        url = url,
                        status = response.status.value,
                        bodySample = body.safeBodySample(),
                        fredErrorCode = parsedError?.errorCode,
                        fredErrorMessage = parsedError?.errorMessage,
                    )
                    config.onRequestTrace?.invoke(
                        FredApi.RequestTrace(
                            endpoint = endpoint,
                            url = url,
                            status = response.status.value,
                            duration = duration,
                            responseBody = body,
                            error = error,
                        ),
                    )
                    throw error
                }

                RawFredResponse(
                    endpoint = endpoint,
                    url = url,
                    status = response.status.value,
                    body = body,
                    duration = duration,
                )
            }

        val retryPolicy = config.retryPolicy
        return if (retryPolicy != null) runWithRetry(retryPolicy, execute) else execute()
    }

    private fun requireApiKey(): String =
        config.apiKey?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw FredApiError.InvalidInput("apiKey must be configured")

    private fun parseFredError(body: String): FredErrorEnvelope? =
        try {
            json.decodeFromString(FredErrorEnvelope.serializer(), body)
        } catch (_: Exception) {
            null
        }
}

private suspend fun HttpResponse.readBody(): String =
    try {
        bodyAsText()
    } catch (_: Throwable) {
        ""
    }

private fun FredSeriesObservationsRequest.normalized(): FredSeriesObservationsRequest {
    extraParameters.keys.firstOrNull { it in FRED_SERIES_OBSERVATIONS_RESERVED_PARAMETERS }?.let { reserved ->
        throw FredApiError.InvalidInput("extraParameters must not override reserved parameter '$reserved'")
    }

    return copy(
        seriesId = seriesId.trim(),
        realtimeStart = realtimeStart?.trim()?.takeIf { it.isNotEmpty() },
        realtimeEnd = realtimeEnd?.trim()?.takeIf { it.isNotEmpty() },
        observationStart = observationStart?.trim()?.takeIf { it.isNotEmpty() },
        observationEnd = observationEnd?.trim()?.takeIf { it.isNotEmpty() },
        sortOrder = sortOrder?.trim()?.takeIf { it.isNotEmpty() },
        units = units?.trim()?.takeIf { it.isNotEmpty() },
        frequency = frequency?.trim()?.takeIf { it.isNotEmpty() },
        aggregationMethod = aggregationMethod?.trim()?.takeIf { it.isNotEmpty() },
        vintageDates = vintageDates.map { it.trim() },
        extraParameters = extraParameters.mapValues { it.value.trim() },
    )
}

private fun FredSeriesSearchRequest.normalized(): FredSeriesSearchRequest {
    extraParameters.keys.firstOrNull { it in FRED_SERIES_SEARCH_RESERVED_PARAMETERS }?.let { reserved ->
        throw FredApiError.InvalidInput("extraParameters must not override reserved parameter '$reserved'")
    }

    return copy(
        searchText = searchText.trim(),
        searchType = searchType?.trim()?.takeIf { it.isNotEmpty() },
        realtimeStart = realtimeStart?.trim()?.takeIf { it.isNotEmpty() },
        realtimeEnd = realtimeEnd?.trim()?.takeIf { it.isNotEmpty() },
        orderBy = orderBy?.trim()?.takeIf { it.isNotEmpty() },
        sortOrder = sortOrder?.trim()?.takeIf { it.isNotEmpty() },
        filterVariable = filterVariable?.trim()?.takeIf { it.isNotEmpty() },
        filterValue = filterValue?.trim()?.takeIf { it.isNotEmpty() },
        tagNames = tagNames.map { it.trim() },
        excludeTagNames = excludeTagNames.map { it.trim() },
        extraParameters = extraParameters.mapValues { it.value.trim() },
    )
}

private fun FredCategorySeriesRequest.normalized(): FredCategorySeriesRequest {
    extraParameters.keys.firstOrNull { it in FRED_CATEGORY_SERIES_RESERVED_PARAMETERS }?.let { reserved ->
        throw FredApiError.InvalidInput("extraParameters must not override reserved parameter '$reserved'")
    }

    return copy(
        realtimeStart = realtimeStart?.trim()?.takeIf { it.isNotEmpty() },
        realtimeEnd = realtimeEnd?.trim()?.takeIf { it.isNotEmpty() },
        orderBy = orderBy?.trim()?.takeIf { it.isNotEmpty() },
        sortOrder = sortOrder?.trim()?.takeIf { it.isNotEmpty() },
        filterVariable = filterVariable?.trim()?.takeIf { it.isNotEmpty() },
        filterValue = filterValue?.trim()?.takeIf { it.isNotEmpty() },
        tagNames = tagNames.map { it.trim() },
        excludeTagNames = excludeTagNames.map { it.trim() },
        extraParameters = extraParameters.mapValues { it.value.trim() },
    )
}

private fun FredVintageDatesRequest.normalized(): FredVintageDatesRequest {
    extraParameters.keys.firstOrNull { it in FRED_VINTAGE_DATES_RESERVED_PARAMETERS }?.let { reserved ->
        throw FredApiError.InvalidInput("extraParameters must not override reserved parameter '$reserved'")
    }

    return copy(
        seriesId = seriesId.trim(),
        realtimeStart = realtimeStart?.trim()?.takeIf { it.isNotEmpty() },
        realtimeEnd = realtimeEnd?.trim()?.takeIf { it.isNotEmpty() },
        sortOrder = sortOrder?.trim()?.takeIf { it.isNotEmpty() },
        extraParameters = extraParameters.mapValues { it.value.trim() },
    )
}

private fun FredReleasesRequest.normalized(): FredReleasesRequest {
    extraParameters.keys.firstOrNull { it in FRED_RELEASES_RESERVED_PARAMETERS }?.let { reserved ->
        throw FredApiError.InvalidInput("extraParameters must not override reserved parameter '$reserved'")
    }

    return copy(
        realtimeStart = realtimeStart?.trim()?.takeIf { it.isNotEmpty() },
        realtimeEnd = realtimeEnd?.trim()?.takeIf { it.isNotEmpty() },
        orderBy = orderBy?.trim()?.takeIf { it.isNotEmpty() },
        sortOrder = sortOrder?.trim()?.takeIf { it.isNotEmpty() },
        extraParameters = extraParameters.mapValues { it.value.trim() },
    )
}

private fun FredReleaseDatesRequest.normalized(): FredReleaseDatesRequest {
    extraParameters.keys.firstOrNull { it in FRED_RELEASE_DATES_RESERVED_PARAMETERS }?.let { reserved ->
        throw FredApiError.InvalidInput("extraParameters must not override reserved parameter '$reserved'")
    }

    return copy(
        realtimeStart = realtimeStart?.trim()?.takeIf { it.isNotEmpty() },
        realtimeEnd = realtimeEnd?.trim()?.takeIf { it.isNotEmpty() },
        sortOrder = sortOrder?.trim()?.takeIf { it.isNotEmpty() },
        extraParameters = extraParameters.mapValues { it.value.trim() },
    )
}

private fun FredSourcesRequest.normalized(): FredSourcesRequest {
    extraParameters.keys.firstOrNull { it in FRED_SOURCES_RESERVED_PARAMETERS }?.let { reserved ->
        throw FredApiError.InvalidInput("extraParameters must not override reserved parameter '$reserved'")
    }

    return copy(
        realtimeStart = realtimeStart?.trim()?.takeIf { it.isNotEmpty() },
        realtimeEnd = realtimeEnd?.trim()?.takeIf { it.isNotEmpty() },
        orderBy = orderBy?.trim()?.takeIf { it.isNotEmpty() },
        sortOrder = sortOrder?.trim()?.takeIf { it.isNotEmpty() },
        extraParameters = extraParameters.mapValues { it.value.trim() },
    )
}

private fun FredSourceReleasesRequest.normalized(): FredSourceReleasesRequest {
    extraParameters.keys.firstOrNull { it in FRED_SOURCE_RELEASES_RESERVED_PARAMETERS }?.let { reserved ->
        throw FredApiError.InvalidInput("extraParameters must not override reserved parameter '$reserved'")
    }

    return copy(
        realtimeStart = realtimeStart?.trim()?.takeIf { it.isNotEmpty() },
        realtimeEnd = realtimeEnd?.trim()?.takeIf { it.isNotEmpty() },
        orderBy = orderBy?.trim()?.takeIf { it.isNotEmpty() },
        sortOrder = sortOrder?.trim()?.takeIf { it.isNotEmpty() },
        extraParameters = extraParameters.mapValues { it.value.trim() },
    )
}

private fun String.normalizedBaseUrl(): String = trim().trimEnd('/')

private fun String.safeBodySample(maxLen: Int = 512): String = take(maxLen)

private val FRED_SERIES_OBSERVATIONS_RESERVED_PARAMETERS =
    setOf(
        "series_id",
        "api_key",
        "file_type",
        "realtime_start",
        "realtime_end",
        "observation_start",
        "observation_end",
        "limit",
        "offset",
        "sort_order",
        "units",
        "frequency",
        "aggregation_method",
        "output_type",
        "vintage_dates",
    )

private val FRED_SERIES_SEARCH_RESERVED_PARAMETERS =
    setOf(
        "search_text",
        "search_type",
        "api_key",
        "file_type",
        "realtime_start",
        "realtime_end",
        "limit",
        "offset",
        "order_by",
        "sort_order",
        "filter_variable",
        "filter_value",
        "tag_names",
        "exclude_tag_names",
    )

private val FRED_CATEGORY_SERIES_RESERVED_PARAMETERS =
    setOf(
        "category_id",
        "api_key",
        "file_type",
        "realtime_start",
        "realtime_end",
        "limit",
        "offset",
        "order_by",
        "sort_order",
        "filter_variable",
        "filter_value",
        "tag_names",
        "exclude_tag_names",
    )

private val FRED_VINTAGE_DATES_RESERVED_PARAMETERS =
    setOf(
        "series_id",
        "api_key",
        "file_type",
        "realtime_start",
        "realtime_end",
        "limit",
        "offset",
        "sort_order",
    )

private val FRED_RELEASES_RESERVED_PARAMETERS =
    setOf(
        "api_key",
        "file_type",
        "realtime_start",
        "realtime_end",
        "limit",
        "offset",
        "order_by",
        "sort_order",
    )

private val FRED_RELEASE_DATES_RESERVED_PARAMETERS =
    setOf(
        "release_id",
        "api_key",
        "file_type",
        "realtime_start",
        "realtime_end",
        "limit",
        "offset",
        "sort_order",
        "include_release_dates_with_no_data",
    )

private val FRED_SOURCES_RESERVED_PARAMETERS =
    setOf(
        "api_key",
        "file_type",
        "realtime_start",
        "realtime_end",
        "limit",
        "offset",
        "order_by",
        "sort_order",
    )

private val FRED_SOURCE_RELEASES_RESERVED_PARAMETERS =
    setOf(
        "source_id",
        "api_key",
        "file_type",
        "realtime_start",
        "realtime_end",
        "limit",
        "offset",
        "order_by",
        "sort_order",
    )
