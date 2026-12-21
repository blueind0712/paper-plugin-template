package dev.blueind.nms.v26_4

import dev.blueind.nms.api.Nms
import net.minecraft.SharedConstants

class NmsV26_4 : Nms {
    override fun serverVersion(): String = SharedConstants.getCurrentVersion().name()
}
