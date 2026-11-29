package com.minesentry.minesentry.config

import com.akuleshov7.ktoml.annotations.TomlComments
import kotlinx.serialization.Serializable

@Serializable
data class MsConfig(

    /** APIに関する設定 */
    @TomlComments(
        "==============================",
        "   [ APIの設定 ]",
        "=============================="
    )
    var api: Api = Api(),

    /** アップデート確認に関する設定 */
    @TomlComments(
        "==============================",
        "   [ アップデート確認の設定 ]",
        "=============================="
    )
    var update: Update = Update(),

    /** コンフィグのバージョン */
    @TomlComments(
        "コンフィグのバージョン",
        "絶対に変更しないでください！"
    )
    var configVersion: Int = 0,

    ) {

    companion object {
        /** 現在のコンフィグのバージョン */
        const val NOW_CONFIG_VERSION = 2
    }

    @Serializable
    data class Api(
        /** APIのURL */
        @TomlComments(
            "APIサーバーのURL",
            "Def: \"https://api.minesentry.com/\""
        )
        var url: String = "https://api.minesentry.com/",

        /** APIキー */
        @TomlComments(
            "APIキー - コミュニティ登録をすることで取得できます。( https://minesentry.com/docs/procedures/community )",
            "設定することで、警告機能の利用が可能になります。",
            "Def: \"\""
        )
        var key: String? = "",
    )

    @Serializable
    data class Update(
        /** アップデート確認を行うか */
        @TomlComments(
            "新しいバージョンが公開されているかを定期的に確認し、コンソールに通知します。",
            "Def: true"
        )
        var enabled: Boolean = true,

        /** 権限を持つプレイヤーの参加時に通知するか */
        @TomlComments(
            "権限 (minesentry.notification.update / MODはOP) を持つプレイヤーが参加したときにも通知します。",
            "Def: true"
        )
        var notifyPlayers: Boolean = true,

        /** 通知するリリースの種類 */
        @TomlComments(
            "通知するリリースの種類 - RELEASE: 正式版のみ / BETA: ベータ版も含む / ALPHA: すべて",
            "Def: \"RELEASE\""
        )
        var channel: String = "RELEASE",
    )

}