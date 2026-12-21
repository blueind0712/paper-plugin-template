package dev.blueind

import dev.blueind.features.FeatureManager
import dev.blueind.nms.NmsManager
import org.bukkit.plugin.java.JavaPlugin
import java.util.logging.Level

class Main : JavaPlugin() {
    private val versions = NmsManager()
    private var features: FeatureManager? = null

    override fun onEnable() {
        try {
            val version = server.minecraftVersion
            val nms = versions.initialize(version)
            features = FeatureManager.initialize(this, nms)
            logger.info("마인크래프트 $version 서버에서 플러그인을 활성화했습니다.")
        } catch (failure: Throwable) {
            logger.log(Level.SEVERE, "‘$name’ 플러그인을 초기화하지 못해 비활성화합니다.", failure)
            server.pluginManager.disablePlugin(this)
        }
    }

    override fun onDisable() {
        try {
            features?.disableAll()
        } finally {
            features = null
            runCatching { versions.shutdown() }.onFailure {
                logger.log(Level.SEVERE, "NMS를 종료하는 중에 오류가 발생했습니다.", it)
            }
        }
    }
}
