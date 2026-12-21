package dev.blueind.features

import dev.blueind.features.api.ServiceRegistry
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

internal class DefaultServiceRegistry : ServiceRegistry {
    private val entries = ConcurrentHashMap<KClass<*>, Any>()

    override fun <T : Any> register(type: KClass<T>, service: T) {
        require(entries.putIfAbsent(type, service) == null) { "이미 등록된 서비스입니다. (${type.java.name})" }
    }

    override fun <T : Any> get(type: KClass<T>): T =
        getOrNull(type) ?: error("등록되지 않은 서비스입니다. (${type.java.name})")

    override fun <T : Any> getOrNull(type: KClass<T>): T? =
        entries[type]?.let(type.java::cast)

    fun clear() = entries.clear()
}
