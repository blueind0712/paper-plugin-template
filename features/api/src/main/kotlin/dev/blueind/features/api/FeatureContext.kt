package dev.blueind.features.api

import org.bukkit.plugin.java.JavaPlugin
import java.util.logging.Logger

interface FeatureContext {
    val plugin: JavaPlugin
    val logger: Logger get() = plugin.logger
    val services: ServiceRegistry
}
