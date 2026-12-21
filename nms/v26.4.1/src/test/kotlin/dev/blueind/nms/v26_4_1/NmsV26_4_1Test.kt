package dev.blueind.nms.v26_4_1

import net.minecraft.SharedConstants
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NmsV26_4_1Test {
    @Test
    fun `개발 번들에 명시된 마인크래프트 버전을 반환한다`() {
        SharedConstants.tryDetectVersion()
        assertEquals("26.4.1", NmsV26_4_1().serverVersion())
    }
}
