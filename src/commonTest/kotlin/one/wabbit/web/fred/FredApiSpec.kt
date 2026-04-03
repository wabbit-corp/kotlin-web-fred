package one.wabbit.web.fred

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class FredApiSpec {
    @Test
    fun `getSeries returns first series metadata`() = runTest {
        lateinit var capturedRequest: HttpRequestData
        val client =
            testClient { request ->
                capturedRequest = request
                respondJson(
                    """
                    {
                      "realtime_start": "2026-03-16",
                      "realtime_end": "2026-03-16",
                      "seriess": [
                        {
                          "id": "GDP",
                          "title": "Gross Domestic Product",
                          "frequency": "Quarterly",
                          "frequency_short": "Q",
                          "units": "Billions of Dollars",
                          "units_short": "Bil. of $",
                          "seasonal_adjustment": "Seasonally Adjusted Annual Rate",
                          "seasonal_adjustment_short": "SAAR",
                          "last_updated": "2026-02-27 07:53:02-06",
                          "popularity": 98,
                          "notes": "GDP notes"
                        }
                      ]
                    }
                    """.trimIndent(),
                )
            }

        val api = KtorFredApi(client, config = FredApi.Config(apiKey = "test-key", retryPolicy = null))
        val series = api.getSeries("GDP")

        assertEquals("/fred/series", capturedRequest.url.encodedPath)
        assertEquals("GDP", capturedRequest.url.parameters["series_id"])
        assertEquals("test-key", capturedRequest.url.parameters["api_key"])
        assertEquals("json", capturedRequest.url.parameters["file_type"])
        assertEquals("GDP", series.id)
        assertEquals("Gross Domestic Product", series.title)
        assertEquals("Q", series.frequencyShort)
    }

    @Test
    fun `getSeriesObservations encodes revision-aware query parameters`() = runTest {
        lateinit var capturedRequest: HttpRequestData
        val client =
            testClient { request ->
                capturedRequest = request
                respondJson(
                    """
                    {
                      "realtime_start": "2026-03-16",
                      "realtime_end": "2026-03-16",
                      "observation_start": "2020-01-01",
                      "observation_end": "2020-12-31",
                      "units": "lin",
                      "output_type": 4,
                      "file_type": "json",
                      "order_by": "observation_date",
                      "sort_order": "asc",
                      "count": 2,
                      "offset": 0,
                      "limit": 2,
                      "observations": [
                        {
                          "realtime_start": "2020-04-29",
                          "realtime_end": "2020-05-27",
                          "date": "2020-01-01",
                          "value": "21481.367"
                        },
                        {
                          "realtime_start": "2020-05-28",
                          "realtime_end": "2020-06-24",
                          "date": "2020-01-01",
                          "value": "21482.123"
                        }
                      ]
                    }
                    """.trimIndent(),
                )
            }

        val api = KtorFredApi(client, config = FredApi.Config(apiKey = "test-key", retryPolicy = null))
        val response =
            api.getSeriesObservations(
                FredSeriesObservationsRequest(
                    seriesId = "GDP",
                    observationStart = "2020-01-01",
                    observationEnd = "2020-12-31",
                    limit = 2,
                    offset = 0,
                    sortOrder = "asc",
                    units = "lin",
                    frequency = "q",
                    aggregationMethod = "avg",
                    outputType = 4,
                    vintageDates = listOf("2020-04-29", "2020-05-28"),
                ),
            )

        assertEquals("/fred/series/observations", capturedRequest.url.encodedPath)
        assertEquals("GDP", capturedRequest.url.parameters["series_id"])
        assertEquals("2020-01-01", capturedRequest.url.parameters["observation_start"])
        assertEquals("2020-12-31", capturedRequest.url.parameters["observation_end"])
        assertEquals("2", capturedRequest.url.parameters["limit"])
        assertEquals("0", capturedRequest.url.parameters["offset"])
        assertEquals("asc", capturedRequest.url.parameters["sort_order"])
        assertEquals("lin", capturedRequest.url.parameters["units"])
        assertEquals("q", capturedRequest.url.parameters["frequency"])
        assertEquals("avg", capturedRequest.url.parameters["aggregation_method"])
        assertEquals("4", capturedRequest.url.parameters["output_type"])
        assertEquals("2020-04-29,2020-05-28", capturedRequest.url.parameters["vintage_dates"])
        assertEquals(2, response.observations.size)
        assertEquals("21481.367", response.observations.first().value)
    }

    @Test
    fun `searchSeries encodes filters and decodes results`() = runTest {
        lateinit var capturedRequest: HttpRequestData
        val client =
            testClient { request ->
                capturedRequest = request
                respondJson(
                    """
                    {
                      "realtime_start": "2026-03-16",
                      "realtime_end": "2026-03-16",
                      "order_by": "popularity",
                      "sort_order": "desc",
                      "count": 1,
                      "offset": 5,
                      "limit": 10,
                      "seriess": [
                        {
                          "id": "GDPC1",
                          "title": "Real Gross Domestic Product",
                          "popularity": 92,
                          "group_popularity": 92
                        }
                      ]
                    }
                    """.trimIndent(),
                )
            }

        val api = KtorFredApi(client, config = FredApi.Config(apiKey = "test-key", retryPolicy = null))
        val response =
            api.searchSeries(
                FredSeriesSearchRequest(
                    searchText = "gross domestic product",
                    searchType = "full_text",
                    limit = 10,
                    offset = 5,
                    orderBy = "popularity",
                    sortOrder = "desc",
                    filterVariable = "frequency",
                    filterValue = "Quarterly",
                    tagNames = listOf("usa", "quarterly"),
                    excludeTagNames = listOf("annual"),
                ),
            )

        assertEquals("/fred/series/search", capturedRequest.url.encodedPath)
        assertEquals("gross domestic product", capturedRequest.url.parameters["search_text"])
        assertEquals("full_text", capturedRequest.url.parameters["search_type"])
        assertEquals("10", capturedRequest.url.parameters["limit"])
        assertEquals("5", capturedRequest.url.parameters["offset"])
        assertEquals("popularity", capturedRequest.url.parameters["order_by"])
        assertEquals("desc", capturedRequest.url.parameters["sort_order"])
        assertEquals("frequency", capturedRequest.url.parameters["filter_variable"])
        assertEquals("Quarterly", capturedRequest.url.parameters["filter_value"])
        assertEquals("usa;quarterly", capturedRequest.url.parameters["tag_names"])
        assertEquals("annual", capturedRequest.url.parameters["exclude_tag_names"])
        assertEquals("GDPC1", response.series.single().id)
    }

    @Test
    fun `category endpoints decode categories and category series`() = runTest {
        val client =
            testClient { request ->
                when (request.url.encodedPath) {
                    "/fred/category" ->
                        respondJson(
                            """
                            {
                              "categories": [
                                {
                                  "id": 125,
                                  "name": "Trade Balance",
                                  "parent_id": 13
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    "/fred/category/children" -> {
                        assertEquals("125", request.url.parameters["category_id"])
                        respondJson(
                            """
                            {
                              "categories": [
                                {
                                  "id": 126,
                                  "name": "Goods",
                                  "parent_id": 125
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    }
                    "/fred/category/series" -> {
                        assertEquals("125", request.url.parameters["category_id"])
                        assertEquals("title", request.url.parameters["order_by"])
                        assertEquals("asc", request.url.parameters["sort_order"])
                        respondJson(
                            """
                            {
                              "count": 1,
                              "offset": 0,
                              "limit": 1000,
                              "seriess": [
                                {
                                  "id": "BOPGSTB",
                                  "title": "Trade Balance: Goods",
                                  "popularity": 61
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    }
                    else -> error("Unexpected path ${request.url.encodedPath}")
                }
            }

        val api = KtorFredApi(client, config = FredApi.Config(apiKey = "test-key", retryPolicy = null))
        val category = api.getCategory(125)
        val children = api.getCategoryChildren(125)
        val series =
            api.getCategorySeries(
                FredCategorySeriesRequest(
                    categoryId = 125,
                    orderBy = "title",
                    sortOrder = "asc",
                ),
            )

        assertEquals("Trade Balance", category.name)
        assertEquals("Goods", children.categories.single().name)
        assertEquals("BOPGSTB", series.series.single().id)
    }

    @Test
    fun `release endpoints decode releases and release dates`() = runTest {
        val client =
            testClient { request ->
                when (request.url.encodedPath) {
                    "/fred/releases" -> {
                        assertEquals("name", request.url.parameters["order_by"])
                        assertEquals("asc", request.url.parameters["sort_order"])
                        respondJson(
                            """
                            {
                              "count": 1,
                              "offset": 0,
                              "limit": 1,
                              "releases": [
                                {
                                  "id": 53,
                                  "name": "Gross Domestic Product",
                                  "press_release": true,
                                  "link": "https://fred.stlouisfed.org/release?rid=53"
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    }
                    "/fred/release" -> {
                        assertEquals("53", request.url.parameters["release_id"])
                        respondJson(
                            """
                            {
                              "releases": [
                                {
                                  "id": 53,
                                  "name": "Gross Domestic Product",
                                  "press_release": true,
                                  "link": "https://fred.stlouisfed.org/release?rid=53"
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    }
                    "/fred/release/dates" -> {
                        assertEquals("53", request.url.parameters["release_id"])
                        assertEquals("true", request.url.parameters["include_release_dates_with_no_data"])
                        respondJson(
                            """
                            {
                              "count": 1,
                              "offset": 0,
                              "limit": 1,
                              "release_dates": [
                                {
                                  "release_id": 53,
                                  "release_name": "Gross Domestic Product",
                                  "date": "2026-02-26"
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    }
                    else -> error("Unexpected path ${request.url.encodedPath}")
                }
            }

        val api = KtorFredApi(client, config = FredApi.Config(apiKey = "test-key", retryPolicy = null))
        val releases = api.getReleases(FredReleasesRequest(limit = 1, orderBy = "name", sortOrder = "asc"))
        val release = api.getRelease(53)
        val dates =
            api.getReleaseDates(
                FredReleaseDatesRequest(
                    releaseId = 53,
                    limit = 1,
                    includeReleaseDatesWithNoData = true,
                ),
            )

        assertEquals("Gross Domestic Product", releases.releases.single().name)
        assertEquals(53, release.id)
        assertEquals("2026-02-26", dates.releaseDates.single().date)
    }

    @Test
    fun `getSeriesVintageDates decodes vintage date history`() = runTest {
        lateinit var capturedRequest: HttpRequestData
        val client =
            testClient { request ->
                capturedRequest = request
                respondJson(
                    """
                    {
                      "realtime_start": "2026-03-16",
                      "realtime_end": "2026-03-16",
                      "order_by": "vintage_date",
                      "sort_order": "asc",
                      "count": 3,
                      "offset": 0,
                      "limit": 3,
                      "vintage_dates": [
                        "2020-04-29",
                        "2020-05-28",
                        "2020-06-24"
                      ]
                    }
                    """.trimIndent(),
                )
            }

        val api = KtorFredApi(client, config = FredApi.Config(apiKey = "test-key", retryPolicy = null))
        val response =
            api.getSeriesVintageDates(
                FredVintageDatesRequest(
                    seriesId = "GDP",
                    limit = 3,
                    sortOrder = "asc",
                ),
            )

        assertEquals("/fred/series/vintagedates", capturedRequest.url.encodedPath)
        assertEquals("GDP", capturedRequest.url.parameters["series_id"])
        assertEquals("3", capturedRequest.url.parameters["limit"])
        assertEquals("asc", capturedRequest.url.parameters["sort_order"])
        assertEquals(listOf("2020-04-29", "2020-05-28", "2020-06-24"), response.vintageDates)
    }

    @Test
    fun `series relationship and source endpoints decode responses`() = runTest {
        val client =
            testClient { request ->
                when (request.url.encodedPath) {
                    "/fred/series/categories" -> {
                        assertEquals("GDP", request.url.parameters["series_id"])
                        respondJson(
                            """
                            {
                              "categories": [
                                {
                                  "id": 106,
                                  "name": "Gross Domestic Product",
                                  "parent_id": 0
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    }
                    "/fred/series/release" -> {
                        assertEquals("GDP", request.url.parameters["series_id"])
                        respondJson(
                            """
                            {
                              "releases": [
                                {
                                  "id": 53,
                                  "name": "Gross Domestic Product",
                                  "press_release": true
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    }
                    "/fred/sources" -> {
                        assertEquals("1", request.url.parameters["limit"])
                        assertEquals("name", request.url.parameters["order_by"])
                        respondJson(
                            """
                            {
                              "count": 1,
                              "offset": 0,
                              "limit": 1,
                              "sources": [
                                {
                                  "id": 1,
                                  "name": "Board of Governors of the Federal Reserve System",
                                  "link": "https://www.federalreserve.gov/"
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    }
                    "/fred/source" -> {
                        assertEquals("1", request.url.parameters["source_id"])
                        respondJson(
                            """
                            {
                              "sources": [
                                {
                                  "id": 1,
                                  "name": "Board of Governors of the Federal Reserve System",
                                  "link": "https://www.federalreserve.gov/"
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    }
                    "/fred/source/releases" -> {
                        assertEquals("1", request.url.parameters["source_id"])
                        assertEquals("2", request.url.parameters["limit"])
                        respondJson(
                            """
                            {
                              "count": 1,
                              "offset": 0,
                              "limit": 2,
                              "releases": [
                                {
                                  "id": 53,
                                  "name": "Gross Domestic Product"
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    }
                    else -> error("Unexpected path ${request.url.encodedPath}")
                }
            }

        val api = KtorFredApi(client, config = FredApi.Config(apiKey = "test-key", retryPolicy = null))
        val categories = api.getSeriesCategories("GDP")
        val release = api.getSeriesRelease("GDP")
        val sources = api.getSources(FredSourcesRequest(limit = 1, orderBy = "name"))
        val source = api.getSource(1)
        val sourceReleases = api.getSourceReleases(FredSourceReleasesRequest(sourceId = 1, limit = 2))

        assertEquals(106, categories.categories.single().id)
        assertEquals(53, release.id)
        assertEquals(1, sources.sources.single().id)
        assertEquals("Board of Governors of the Federal Reserve System", source.name)
        assertEquals(53, sourceReleases.releases.single().id)
    }

    @Test
    fun `request trace captures successful and parse-failing responses`() = runTest {
        val traces = mutableListOf<FredApi.RequestTrace>()
        val client =
            testClient { request ->
                when (request.url.parameters["series_id"]) {
                    "GDP" ->
                        respondJson(
                            """
                            {
                              "realtime_start": "2026-03-16",
                              "realtime_end": "2026-03-16",
                              "seriess": [
                                {
                                  "id": "GDP",
                                  "title": "Gross Domestic Product"
                                }
                              ]
                            }
                            """.trimIndent(),
                        )
                    "BROKEN" ->
                        respondJson(
                            """
                            {
                              "realtime_start": "2026-03-16",
                              "realtime_end": "2026-03-16",
                              "seriess": "not-a-list"
                            }
                            """.trimIndent(),
                        )
                    else -> error("Unexpected series_id ${request.url.parameters["series_id"]}")
                }
            }

        val api =
            KtorFredApi(
                client,
                config =
                    FredApi.Config(
                        apiKey = "test-key",
                        retryPolicy = null,
                        onRequestTrace = { traces += it },
                    ),
            )

        val series = api.getSeries("GDP")
        assertEquals("GDP", series.id)

        val error = assertFailsWith<FredApiError.Parse> { api.getSeries("BROKEN") }
        assertTrue(error.message?.contains("Failed to parse FRED response") == true)

        assertEquals(2, traces.size)
        assertEquals("series", traces[0].endpoint)
        assertEquals(200, traces[0].status)
        assertEquals(null, traces[0].error)
        assertTrue(traces[0].responseBody?.contains("\"GDP\"") == true)

        assertEquals("series", traces[1].endpoint)
        assertEquals(200, traces[1].status)
        assertTrue(traces[1].error is FredApiError.Parse)
        assertTrue(traces[1].responseBody?.contains("\"seriess\": \"not-a-list\"") == true)
    }

    @Test
    fun `non success responses preserve fred error body details`() = runTest {
        val client =
            testClient {
                respond(
                    content =
                        """
                        {
                          "error_code": 400,
                          "error_message": "Bad Request. The value for variable api_key is not registered."
                        }
                        """.trimIndent(),
                    status = HttpStatusCode.BadRequest,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }

        val api = KtorFredApi(client, config = FredApi.Config(apiKey = "bad-key", retryPolicy = null))
        val error = assertFailsWith<FredApiError.Http> { api.getSeries("GDP") }

        assertEquals(400, error.status)
        assertEquals(400, error.fredErrorCode)
        assertTrue(error.fredErrorMessage?.contains("api_key") == true)
    }

    private fun testClient(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): HttpClient =
        HttpClient(MockEngine(handler)) {
            install(HttpTimeout)
        }

    private fun MockRequestHandleScope.respondJson(body: String): HttpResponseData =
        respond(
            content = body,
            status = HttpStatusCode.OK,
            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
        )
}
