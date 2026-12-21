package dev.blueind.nms

import dev.blueind.nms.v26_4.NmsV26_4

internal object NmsRegistry {
    fun register(manager: NmsManager) {
        manager.register("26.4") { NmsV26_4() }
    }
}
