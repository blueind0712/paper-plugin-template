package dev.blueind.nms

import dev.blueind.nms.api.Nms

class NmsManager {
    private val factories = linkedMapOf<String, () -> Nms>()
    private var active: Nms? = null
    internal val supportedVersions: Set<String> get() = factories.keys

    init {
        NmsRegistry.register(this)
    }

    internal fun register(version: String, factory: () -> Nms) {
        require(factories.putIfAbsent(version, factory) == null) { "이미 등록된 NMS 버전입니다. ($version)" }
    }

    fun initialize(version: String): Nms {
        check(active == null) { "NMS가 이미 활성화되어 있습니다." }
        val factory = factories[version]
            ?: error("마인크래프트 $version 버전은 지원하지 않습니다. 지원 버전은 ${factories.keys.joinToString()}입니다.")
        val instance = factory()
        try {
            instance.initialize()
            val actual = instance.serverVersion()
            check(actual == version) { "서버 버전($version)과 NMS에서 확인한 버전($actual)이 일치하지 않습니다." }
            active = instance
            return instance
        } catch (failure: Throwable) {
            runCatching { instance.shutdown() }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    fun shutdown() {
        val instance = active ?: return
        active = null
        instance.shutdown()
    }
}
