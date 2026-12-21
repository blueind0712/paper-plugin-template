package dev.blueind.nms

import dev.blueind.nms.api.Nms
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NmsManagerTest {
    private val manager = NmsManager()
    private var created = 0
    private var stopped = 0

    private fun fake(actual: String): Nms {
        created++
        return object : Nms {
            override fun serverVersion() = actual
            override fun shutdown() {
                stopped++
            }
        }
    }

    @Test
    fun `NMS 모듈과 레지스트리의 버전 목록이 일치한다`() {
        val modules = System.getProperty("template.nms.versions").split(",").toSet()
        assertEquals(modules, manager.supportedVersions, "NmsRegistry에 누락되거나 잘못 등록된 버전이 있는지 확인하세요.")
    }

    @Test
    fun `서버 버전과 정확히 일치하는 NMS 구현체만 생성한다`() {
        manager.register("test") { fake("test") }
        val error = assertThrows(IllegalStateException::class.java) { manager.initialize("test.1") }
        assertTrue(error.message.orEmpty().contains("test.1 버전은 지원하지 않습니다."))
        assertEquals(0, created)
        manager.initialize("test")
        assertEquals(1, created)
        manager.shutdown()
        manager.shutdown()
        assertEquals(1, stopped)
    }

    @Test
    fun `같은 NMS 버전을 두 번 등록할 수 없다`() {
        manager.register("test") { fake("test") }
        assertThrows(IllegalArgumentException::class.java) { manager.register("test") { fake("test") } }
    }

    @Test
    fun `NMS가 반환한 버전이 서버 버전과 다르면 초기화를 중단하고 자원을 해제한다`() {
        manager.register("test") { fake("wrong") }
        assertThrows(IllegalStateException::class.java) { manager.initialize("test") }
        assertEquals(1, stopped)
    }
}
