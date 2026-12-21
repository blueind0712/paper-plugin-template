package dev.blueind.nms.api

interface Nms {
    fun serverVersion(): String
    fun initialize() {}
    fun shutdown() {}
}
