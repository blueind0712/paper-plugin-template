package dev.blueind.features

import dev.blueind.features.api.Feature
import dev.blueind.features.api.get
import dev.blueind.features.api.getOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.logging.Logger

class FeatureManagerTest {
    private val manager = FeatureManager(Logger.getAnonymousLogger())
    private val events = mutableListOf<String>()

    private fun add(name: String, vararg requires: String, fail: String? = null) {
        manager.register(object : Feature {
            override val id = name
            override val dependencies = requires.toSet()
            fun record(step: String) {
                events += "$name $step"
                check(fail != step) { "‘$name’ 기능의 $step 단계에서 테스트용 오류를 발생시켰습니다." }
            }

            override fun onLoad() = record("로드")
            override fun onEnable() = record("활성화")
            override fun onDisable() = record("비활성화")
        })
    }

    @Test
    fun `상점에 필요한 경제 기능을 먼저 시작하고 나중에 종료한다`() {
        add("shop", "economy")
        add("economy")
        manager.start()
        assertTrue(manager.isEnabled("shop"))
        manager.disableAll()
        manager.disableAll()
        assertFalse(manager.isEnabled("shop"))
        assertEquals(
            listOf(
                "economy 로드", "shop 로드",
                "economy 활성화", "shop 활성화",
                "shop 비활성화", "economy 비활성화"
            ),
            events
        )
    }

    @Test
    fun `같은 ID로 기능을 두 번 등록할 수 없다`() {
        add("one")
        assertThrows(IllegalArgumentException::class.java) { add("one") }
    }

    @Test
    fun `필수 기능이 등록되지 않으면 아무 기능도 로드하지 않는다`() {
        add("shop", "economy")
        val error = assertThrows(IllegalStateException::class.java) { manager.start() }
        assertEquals("‘shop’ 기능에 필요한 ‘economy’ 기능이 등록되지 않았습니다.", error.message)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `두 기능이 서로 의존하면 어느 쪽도 로드하지 않는다`() {
        add("one", "two")
        add("two", "one")
        assertThrows(IllegalStateException::class.java) { manager.start() }
        assertTrue(events.isEmpty())
    }

    @Test
    fun `로드 도중 오류가 나면 실패한 기능부터 역순으로 종료한다`() {
        add("economy")
        add("shop", fail = "로드")
        add("guild")
        assertThrows(IllegalStateException::class.java) { manager.start() }
        assertEquals(listOf("economy 로드", "shop 로드", "shop 비활성화", "economy 비활성화"), events)
    }

    @Test
    fun `기능 활성화에 실패하면 모든 기능을 종료하고 서비스 등록을 해제한다`() {
        assertNull(manager.services.getOrNull(String::class))
        assertNull(manager.services.getOrNull<String>())
        manager.services.register(String::class, "registered")
        assertEquals("registered", manager.services.get(String::class))
        assertEquals("registered", manager.services.get<String>())
        assertEquals("registered", manager.services.getOrNull<String>())
        assertThrows(IllegalArgumentException::class.java) { manager.services.register(String::class, "other") }
        add("economy")
        add("shop", fail = "활성화")
        val error = assertThrows(IllegalStateException::class.java) { manager.start() }
        assertEquals("‘shop’ 기능의 활성화 단계에서 오류가 발생했습니다.", error.message)
        assertEquals(listOf("shop 비활성화", "economy 비활성화"), events.takeLast(2))
        assertThrows(IllegalStateException::class.java) { manager.services.get(String::class) }
        assertNull(manager.services.getOrNull<String>())
    }

    @Test
    fun `기능을 하나도 등록하지 않아도 관리자를 시작하고 종료할 수 있다`() {
        manager.start()
        manager.disableAll()
        assertTrue(events.isEmpty())
    }
}
