package dev.blueind.features.api

import kotlin.reflect.KClass

interface ServiceRegistry {
    fun <T : Any> register(type: KClass<T>, service: T)
    fun <T : Any> get(type: KClass<T>): T
    fun <T : Any> getOrNull(type: KClass<T>): T?
}

inline fun <reified T : Any> ServiceRegistry.get(): T = get(T::class)

inline fun <reified T : Any> ServiceRegistry.getOrNull(): T? = getOrNull(T::class)
