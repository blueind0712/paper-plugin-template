package dev.blueind.features

import dev.blueind.features.api.Feature
import dev.blueind.features.api.FeatureContext
import dev.blueind.features.api.FeatureState
import dev.blueind.nms.api.Nms
import org.bukkit.plugin.java.JavaPlugin
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Level
import java.util.logging.Logger

class FeatureManager internal constructor(private val logger: Logger) {
    private val features = linkedMapOf<String, Feature>()
    private val states = ConcurrentHashMap<String, FeatureState>()
    private val loaded = ArrayDeque<Feature>()
    internal val services = DefaultServiceRegistry()
    private var sealed = false

    internal fun register(feature: Feature) {
        check(!sealed) { "기능 등록이 이미 끝났습니다." }
        require(feature.id.isNotBlank()) { "기능 ID를 입력하세요." }
        require(features.putIfAbsent(feature.id, feature) == null) { "이미 등록된 기능 ID입니다. (${feature.id})" }
        states[feature.id] = FeatureState.REGISTERED
    }

    fun isEnabled(id: String) = states[id] == FeatureState.ENABLED

    private fun ordered(): List<Feature> {
        val result = mutableListOf<Feature>()
        val visited = mutableSetOf<String>()
        val visiting = linkedSetOf<String>()
        fun visit(id: String) {
            if (id in visited) return
            val feature = features[id] ?: error("‘${visiting.lastOrNull()}’ 기능에 필요한 ‘$id’ 기능이 등록되지 않았습니다.")
            check(visiting.add(id)) { "기능 간 순환 의존성이 있습니다. ${(visiting.toList() + id).joinToString(" -> ")}" }
            feature.dependencies.sorted().forEach(::visit)
            visiting.remove(id)
            visited.add(id)
            result.add(feature)
        }
        features.keys.forEach(::visit)
        return result
    }

    internal fun start() {
        check(!sealed) { "기능 관리자가 이미 시작되었거나 종료되었습니다." }
        sealed = true
        val order = ordered()
        try {
            for (feature in order) {
                loaded.addLast(feature)
                transition(feature, FeatureState.LOADED, "불러오기") { feature.onLoad() }
            }
            for (feature in order) {
                transition(feature, FeatureState.ENABLED, "활성화") { feature.onEnable() }
            }
        } catch (failure: Throwable) {
            disableAll()
            throw failure
        }
    }

    private fun transition(feature: Feature, state: FeatureState, step: String, action: () -> Unit) {
        try {
            action()
            states[feature.id] = state
            logger.fine("‘${feature.id}’ 기능 $step 완료")
        } catch (failure: Throwable) {
            states[feature.id] = FeatureState.FAILED
            throw IllegalStateException("‘${feature.id}’ 기능의 $step 단계에서 오류가 발생했습니다.", failure)
        }
    }

    fun disableAll() {
        sealed = true
        while (loaded.isNotEmpty()) {
            val feature = loaded.removeLast()
            try {
                feature.onDisable()
                if (states[feature.id] != FeatureState.FAILED) states[feature.id] = FeatureState.DISABLED
            } catch (failure: Throwable) {
                states[feature.id] = FeatureState.FAILED
                logger.log(Level.SEVERE, "‘${feature.id}’ 기능을 비활성화하지 못했습니다.", failure)
            }
        }
        services.clear()
    }

    companion object {
        fun initialize(plugin: JavaPlugin, nms: Nms): FeatureManager {
            val manager = FeatureManager(plugin.logger)
            val context = object : FeatureContext {
                override val plugin = plugin
                override val services = manager.services
            }
            FeatureRegistry.register(manager, context, nms)
            manager.start()
            return manager
        }
    }
}
