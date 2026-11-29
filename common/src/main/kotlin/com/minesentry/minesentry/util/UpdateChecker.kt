package com.minesentry.minesentry.util

import com.minesentry.minesentry.MineSentry
import com.minesentry.minesentry.patch.MsPlayer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Properties
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * 新しいバージョンが公開されているかを MineSentry API（`/v1/download-projects/{id}/updates`）で確認する。
 * 起動時と [INTERVAL_HOURS] ごとにバックグラウンドで確認し、結果をコンソールと権限を持つプレイヤーに通知する。
 */
object UpdateChecker {

    private const val PROJECT_ID = "minesentry"
    private const val INTERVAL_HOURS = 6L
    const val PERMISSION = "minesentry.notification.update"

    private val json = Json { ignoreUnknownKeys = true }
    private val http: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    /** 実行中のバージョン（ビルド時に埋め込む） */
    val currentVersion: String by lazy {
        runCatching {
            UpdateChecker::class.java.classLoader.getResourceAsStream("minesentry-build.properties")
                ?.use { input -> Properties().apply { load(input) }.getProperty("version") }
        }.getOrNull()?.takeIf { it.isNotBlank() && !it.contains('$') } ?: "unknown"
    }

    /** 最後に確認した結果。未確認・確認失敗なら null */
    @Volatile
    var lastResult: UpdateCheckResult? = null
        private set

    /** コンソールに通知済みの最新バージョン（同じ通知を繰り返さないため） */
    @Volatile
    private var loggedVersion: String? = null

    private var executor: ScheduledExecutorService? = null

    /** 定期確認を（再）開始する。設定で無効なら停止だけ行う。 */
    @Synchronized
    fun start() {
        stop()
        if (!MineSentry.configHelper.config.update.enabled || currentVersion == "unknown") return

        executor = Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "MineSentry-UpdateChecker").apply { isDaemon = true }
        }.also {
            it.scheduleWithFixedDelay(::checkAndLog, 0, INTERVAL_HOURS, TimeUnit.HOURS)
        }
    }

    @Synchronized
    fun stop() {
        executor?.shutdownNow()
        executor = null
    }

    private fun checkAndLog() {
        val result = try {
            check()
        } catch (e: Exception) {
            MineSentry.platform.logger.info("アップデートの確認に失敗しました: ${e.message ?: e.javaClass.simpleName}")
            return
        }
        val key = result.latest?.version
        if (result.updateAvailable || result.currentDeprecated) {
            if (loggedVersion != key) {
                consoleMessages(result).forEach { MineSentry.platform.logger.warning(it) }
                loggedVersion = key
            }
        } else {
            loggedVersion = null
        }
    }

    /** API に問い合わせる（ブロッキング）。結果は [lastResult] にも保存する。 */
    @Throws(IOException::class, InterruptedException::class)
    fun check(): UpdateCheckResult {
        val platform = MineSentry.platform
        val params = buildMap {
            put("platform", platform.platformId)
            put("version", currentVersion)
            platform.minecraftVersion?.takeIf { it.isNotBlank() }?.let { put("mc", it) }
            put("channel", MineSentry.configHelper.config.update.channel.trim().uppercase().ifEmpty { "RELEASE" })
        }
        val query = params.entries.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, Charsets.UTF_8)}" }
        val base = MineSentry.configHelper.config.api.url.trimEnd('/')
        val request = HttpRequest.newBuilder(URI.create("$base/v1/download-projects/$PROJECT_ID/updates?$query"))
            .timeout(Duration.ofSeconds(15))
            .header("Accept", "application/json")
            .header("User-Agent", "MineSentry/$currentVersion (${platform.platformId})")
            .GET()
            .build()

        val response = http.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) {
            throw IOException("HTTP ${response.statusCode()}")
        }
        return json.decodeFromString(UpdateCheckResult.serializer(), response.body())
            .also { lastResult = it }
    }

    /** 権限を持つプレイヤーに、最後に確認した結果を通知する（通信しない）。 */
    fun notifyPlayer(player: MsPlayer) {
        val config = MineSentry.configHelper.config.update
        if (!config.enabled || !config.notifyPlayers) return
        val result = lastResult ?: return
        if (!result.updateAvailable && !result.currentDeprecated) return
        if (!player.hasPermission(PERMISSION)) return
        player.sendRichMessage(playerMessage(result))
    }

    fun consoleMessages(result: UpdateCheckResult): List<String> = buildList {
        val latest = result.latest
        if (result.updateAvailable && latest != null) {
            val behind = if (result.versionsBehind > 1) "（${result.versionsBehind} バージョン遅れ）" else ""
            add("新しいバージョンの MineSentry が公開されています: ${result.currentVersion} → ${latest.version}$behind")
        }
        if (result.currentDeprecated) {
            add("現在のバージョン ${result.currentVersion} は非推奨になりました。更新してください。")
        }
        noticeSummary(result)?.let(::add)
        result.notices.take(3).forEach { n ->
            firstLine(n.notice)?.let { add("  - ${n.version}: $it") }
        }
        if (!result.gameVersionSupported) {
            add("※ この Minecraft バージョン (${MineSentry.platform.minecraftVersion}) への対応はダウンロードページで確認してください。")
        }
        add("ダウンロード: ${result.pageUrl}")
    }

    fun playerMessage(result: UpdateCheckResult): String {
        val esc = { s: String -> MineSentry.miniMessage.escapeTags(s) }
        val latest = result.latest
        val lines = mutableListOf<String>()
        if (result.updateAvailable && latest != null) {
            lines += "<gold>[MineSentry]</gold> <yellow>新しいバージョン <aqua>${esc(latest.version)}</aqua> が公開されています。</yellow>" +
                    " <gray>(現在: ${esc(result.currentVersion)})</gray>"
        }
        if (result.currentDeprecated) {
            lines += "<gold>[MineSentry]</gold> <red>現在のバージョン ${esc(result.currentVersion)} は非推奨です。更新してください。</red>"
        }
        noticeSummary(result)?.let {
            val color = if (result.noticeLevel == "BREAKING") "red" else "yellow"
            lines += "<$color>⚠ $it</$color>"
        }
        val url = result.pageUrl.replace("'", "%27")
        lines += "<gray>» <u><click:open_url:'$url'>ダウンロードページを開く</click></u></gray>"
        return lines.joinToString("<br>")
    }

    private fun noticeSummary(result: UpdateCheckResult): String? = when (result.noticeLevel) {
        "BREAKING" -> "破壊的変更を含むバージョンがあります。更新前に変更内容を確認してください。"
        "WARNING" -> "更新時に注意が必要なバージョンがあります。更新前に変更内容を確認してください。"
        else -> null
    }

    private fun firstLine(text: String): String? =
        text.lineSequence().map { it.trim().trimStart('#', '>', '-', '*', ' ') }.firstOrNull { it.isNotEmpty() }
            ?.let { if (it.length > 120) it.take(120) + "…" else it }

}

@Serializable
data class UpdateCheckResult(
    val currentVersion: String,
    val updateAvailable: Boolean = false,
    val latest: Latest? = null,
    val versionsBehind: Int = 0,
    val noticeLevel: String = "NONE",
    val notices: List<Notice> = emptyList(),
    val currentDeprecated: Boolean = false,
    val gameVersionSupported: Boolean = true,
    val pageUrl: String = "https://minesentry.com/download",
) {
    @Serializable
    data class Latest(
        val version: String,
        val versionNumber: String = "",
        val label: String = "",
        val channel: String = "RELEASE",
        val downloadUrl: String = "",
        val publishedAt: String = "",
    )

    @Serializable
    data class Notice(
        val version: String,
        val level: String = "NONE",
        val notice: String = "",
    )
}
