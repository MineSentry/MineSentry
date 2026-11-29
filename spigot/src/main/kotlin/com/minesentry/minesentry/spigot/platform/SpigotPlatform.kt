package com.minesentry.minesentry.spigot.platform

import com.minesentry.minesentry.MsPlatform
import com.minesentry.minesentry.patch.MsServer
import com.minesentry.minesentry.spigot.platform.PlatformUtil.patch
import org.bukkit.Server
import java.io.File
import java.util.logging.Logger

class SpigotPlatform(
    nativeServer: Server,
    override val logger: Logger,
    override val dataDir: File,
): MsPlatform {

    override val server: MsServer = nativeServer.patch()

    override val platformId: String = "spigot"

    /** `1.21.4-R0.1-SNAPSHOT` → `1.21.4` */
    override val minecraftVersion: String? =
        Regex("""^\d+(\.\d+)+""").find(nativeServer.bukkitVersion)?.value

}