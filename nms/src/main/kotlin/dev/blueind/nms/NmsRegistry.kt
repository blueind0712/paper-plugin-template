package dev.blueind.nms

import dev.blueind.nms.v26_4_1.NmsV26_4_1

internal object NmsRegistry {
    fun register(manager: NmsManager) {
        manager.register("26.4.1") { NmsV26_4_1() }
    }
}
