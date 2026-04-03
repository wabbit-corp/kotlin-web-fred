package one.wabbit.web.fred

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

data class LiveFredConfig(
    val apiKey: String,
    val primarySeriesId: String,
    val observationSeriesId: String,
)

fun loadLiveFredConfigOrNull(): LiveFredConfig? {
    if (System.getenv("WABBIT_RUN_LIVE_FRED_TEST") != "true") return null
    val apiKey = loadFredSecret("FRED_API_KEY", "FRED_KEY") ?: return null
    val primarySeriesId = System.getenv("WABBIT_FRED_LIVE_PRIMARY_SERIES")?.trim().orEmpty().ifEmpty { "GDP" }
    val observationSeriesId = System.getenv("WABBIT_FRED_LIVE_OBSERVATION_SERIES")?.trim().orEmpty().ifEmpty { "UNRATE" }
    return LiveFredConfig(
        apiKey = apiKey,
        primarySeriesId = primarySeriesId,
        observationSeriesId = observationSeriesId,
    )
}

fun shouldRunNegativeLiveFredTest(): Boolean = System.getenv("WABBIT_RUN_LIVE_FRED_NEGATIVE_TEST") == "true"

private fun loadFredSecret(vararg envKeys: String): String? {
    envKeys.forEach { key ->
        val direct = System.getenv(key)?.trim().orEmpty()
        if (direct.isNotEmpty()) return direct
    }

    val keysEnv = loadKeysEnv()
    envKeys.forEach { key ->
        val value = keysEnv[key]?.trim().orEmpty()
        if (value.isNotEmpty()) return value
    }

    return loadFredKeyFromRootPrivate()
}

private fun loadKeysEnv(): Map<String, String> {
    val keysPath = findWorkspaceFile("keys.env") ?: return emptyMap()
    val text = runCatching { Files.readString(keysPath) }.getOrNull() ?: return emptyMap()
    return text
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") && "=" in it }
        .associate { line ->
            val (key, value) = line.split("=", limit = 2)
            key.trim() to value.trim().removeSurrounding("\"")
        }
}

private fun loadFredKeyFromRootPrivate(): String? {
    val rootPrivate = findWorkspaceFile("root.private.clj") ?: return null
    val text = runCatching { Files.readString(rootPrivate) }.getOrNull() ?: return null
    return text
        .lineSequence()
        .map { it.trim() }
        .firstNotNullOfOrNull { line ->
            if (line.startsWith(";")) return@firstNotNullOfOrNull null
            Regex("""^\((fred-api-key|fred-key)\s+"([^"]+)"\)""").matchEntire(line)?.groupValues?.getOrNull(2)
        }
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}

private fun findWorkspaceFile(name: String): Path? {
    val cwd = Paths.get("").toAbsolutePath().normalize()
    val direct = cwd.parent?.resolve(name)
    if (direct != null && Files.exists(direct)) return direct
    return generateSequence(cwd) { current -> current.parent }
        .map { it.resolve(name) }
        .firstOrNull { Files.exists(it) }
}
