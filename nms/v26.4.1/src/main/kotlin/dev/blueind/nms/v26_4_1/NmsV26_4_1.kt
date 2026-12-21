package dev.blueind.nms.v26_4_1

import dev.blueind.nms.api.Nms
import net.minecraft.SharedConstants

class NmsV26_4_1 : Nms {
    override fun serverVersion(): String = SharedConstants.getCurrentVersion().name()
}
