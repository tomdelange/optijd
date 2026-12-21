package app.optijd.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

/** A version on GitHub: "0.7.0" and where its APK is. */
data class Release(val version: String, val apk: String, val size: Long)

/** The newest optijd on GitHub Releases (the same APK you would download by hand). */
class Releases(private val http: Http, private val repo: String = "tomdelange/optijd") {
    suspend fun latest(): Release? = parseRelease(http.get("https://api.github.com/repos/$repo/releases/latest", "GitHub"))
    suspend fun download(release: Release, file: File, progress: (Float) -> Unit) = http.download(release.apk, file, progress)
}

@Serializable private class AssetDto(val name: String, @SerialName("browser_download_url") val url: String, val size: Long = 0)
@Serializable private class ReleaseDto(@SerialName("tag_name") val tag: String, val assets: List<AssetDto> = emptyList())

/** GitHub's answer → the version (tag without "v") and its .apk; null when the release has no APK. */
internal fun parseRelease(body: String): Release? {
    val dto = json.decodeFromString<ReleaseDto>(body)
    val apk = dto.assets.firstOrNull { it.name.endsWith(".apk") } ?: return null
    return Release(dto.tag.removePrefix("v"), apk.url, apk.size)
}

/** Is [latest] newer than [current]? Compares 0.10.0 > 0.9.2 by number; a "dev" build counts as 0, so any release is newer. */
internal fun isNewer(latest: String, current: String): Boolean {
    fun parts(v: String) = if (v.startsWith("dev")) listOf(0) else v.removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }
    val a = parts(latest)
    val b = parts(current)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}
