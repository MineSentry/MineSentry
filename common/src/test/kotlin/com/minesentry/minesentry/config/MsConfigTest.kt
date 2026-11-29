package com.minesentry.minesentry.config

import com.minesentry.minesentry.MineSentry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MsConfigTest {

    @Test
    fun `v1 の設定ファイルはアップデート設定を既定値で補う`() {
        val v1 = """
            configVersion = 1

            [api]
              url = "http://localhost:8787"
              key = "abc"
        """.trimIndent()
        val config = MineSentry.TOML.decodeFromString(MsConfig.serializer(), v1)
        assertEquals("http://localhost:8787", config.api.url)
        assertTrue(config.update.enabled)
        assertTrue(config.update.notifyPlayers)
        assertEquals("RELEASE", config.update.channel)
    }

    @Test
    fun `同梱のデフォルト設定を読める`() {
        val text = javaClass.classLoader.getResourceAsStream("config.toml")!!.bufferedReader().readText()
        val config = MineSentry.TOML.decodeFromString(MsConfig.serializer(), text)
        assertEquals(MsConfig.NOW_CONFIG_VERSION, config.configVersion)
        assertEquals("https://api.minesentry.com/", config.api.url)
        assertTrue(config.update.enabled)
    }
}
