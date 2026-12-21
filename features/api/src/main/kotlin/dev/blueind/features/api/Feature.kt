package dev.blueind.features.api

interface Feature {
    val id: String
    val dependencies: Set<String> get() = emptySet()

    fun onLoad() {}
    fun onEnable() {}

    /** 기능을 불러오거나 활성화하는 도중 실패해도 호출됩니다. */
    fun onDisable() {}
}

enum class FeatureState { REGISTERED, LOADED, ENABLED, DISABLED, FAILED }
