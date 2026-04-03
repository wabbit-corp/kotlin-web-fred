package one.wabbit.web.fred

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import java.nio.file.Files
import java.nio.file.Paths
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class FredLiveSmokeTest {
    @Test
    fun liveCoreEndpointsReturnUsefulData() {
        runBlocking {
            val config = loadLiveFredConfigOrNull() ?: return@runBlocking
            val traces = mutableListOf<FredApi.RequestTrace>()
            val client =
                HttpClient(CIO) {
                    install(HttpTimeout)
                }

            try {
                val api =
                    KtorFredApi(
                        httpClient = client,
                        config =
                            FredApi.Config(
                                apiKey = config.apiKey,
                                onRequestTrace = { traces += it },
                            ),
                    )

                val series = api.getSeries(config.primarySeriesId)
                assertTrue(series.title.isNotBlank(), "expected title for ${config.primarySeriesId}")

                val observations =
                    api.getSeriesObservations(
                        FredSeriesObservationsRequest(
                            seriesId = config.observationSeriesId,
                            limit = 2,
                            sortOrder = "desc",
                        ),
                    )
                assertTrue(observations.observations.isNotEmpty(), "expected observations for ${config.observationSeriesId}")

                val search =
                    api.searchSeries(
                        FredSeriesSearchRequest(
                            searchText = "gross domestic product",
                            limit = 3,
                            orderBy = "popularity",
                            sortOrder = "desc",
                        ),
                    )
                assertTrue(search.series.isNotEmpty(), "expected FRED search results")

                val categories = api.getSeriesCategories(config.primarySeriesId)
                assertTrue(categories.categories.isNotEmpty(), "expected categories for ${config.primarySeriesId}")

                val release = api.getSeriesRelease(config.primarySeriesId)
                assertTrue(release.id > 0, "expected series release for ${config.primarySeriesId}")

                val rootChildren = api.getCategoryChildren(0)
                assertTrue(rootChildren.categories.isNotEmpty(), "expected root FRED categories")

                val sources = api.getSources(FredSourcesRequest(limit = 2, orderBy = "name", sortOrder = "asc"))
                assertTrue(sources.sources.isNotEmpty(), "expected FRED sources")

                val source = api.getSource(sources.sources.first().id)
                assertTrue(source.name.isNotBlank(), "expected source metadata")

                val sourceReleases = api.getSourceReleases(FredSourceReleasesRequest(sourceId = source.id, limit = 2))
                assertTrue(sourceReleases.releases.isNotEmpty(), "expected releases for source ${source.id}")

                val vintageDates =
                    api.getSeriesVintageDates(
                        FredVintageDatesRequest(
                            seriesId = config.primarySeriesId,
                            limit = 3,
                            sortOrder = "desc",
                        ),
                    )
                assertTrue(vintageDates.vintageDates.isNotEmpty(), "expected vintage dates for ${config.primarySeriesId}")
            } catch (t: Throwable) {
                saveFailureArtifacts(traces, "${t::class.simpleName}: ${t.message}")
                throw t
            } finally {
                client.close()
            }
        }
    }

    @Test
    fun liveInvalidKeyMapsRealFredError() {
        runBlocking {
            if (!shouldRunNegativeLiveFredTest()) return@runBlocking

            val traces = mutableListOf<FredApi.RequestTrace>()
            val client =
                HttpClient(CIO) {
                    install(HttpTimeout)
                }

            try {
                val api =
                    KtorFredApi(
                        httpClient = client,
                        config =
                            FredApi.Config(
                                apiKey = "abcdefghijklmnopqrstuvwxyz123456",
                                retryPolicy = null,
                                onRequestTrace = { traces += it },
                            ),
                    )

                val error = assertFailsWith<FredApiError.Http> { api.getSeries("GDP") }
                assertEquals(400, error.status)
                assertEquals(400, error.fredErrorCode)
                assertTrue(error.fredErrorMessage?.contains("api_key") == true)
            } catch (t: Throwable) {
                saveFailureArtifacts(traces, "${t::class.simpleName}: ${t.message}")
                throw t
            } finally {
                client.close()
            }
        }
    }

    private fun saveFailureArtifacts(
        traces: List<FredApi.RequestTrace>,
        message: String,
    ) {
        val directory = Paths.get("build/fred-live-failures")
        Files.createDirectories(directory)

        val stem = Instant.now().toString().replace(':', '-')
        val metaPath = directory.resolve("${stem}_meta.txt")
        Files.writeString(
            metaPath,
            buildString {
                appendLine("message=$message")
                traces.forEachIndexed { index, trace ->
                    appendLine("[trace ${index + 1}]")
                    appendLine("endpoint=${trace.endpoint}")
                    appendLine("url=${trace.url}")
                    appendLine("status=${trace.status?.toString().orEmpty()}")
                    appendLine("duration=${trace.duration?.toString().orEmpty()}")
                    appendLine("error=${trace.error?.toString().orEmpty()}")
                }
            },
        )

        traces.forEachIndexed { index, trace ->
            trace.responseBody?.let { body ->
                val bodyPath = directory.resolve("${stem}_${index + 1}_${trace.endpoint.replace('/', '_')}.json")
                Files.writeString(bodyPath, body)
            }
        }
    }
}
