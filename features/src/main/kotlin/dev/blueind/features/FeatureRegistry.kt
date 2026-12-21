package dev.blueind.features

import dev.blueind.features.api.FeatureContext
import dev.blueind.nms.api.Nms

internal object FeatureRegistry {
    @Suppress("UNUSED_PARAMETER")
    fun register(manager: FeatureManager, context: FeatureContext, nms: Nms) {
        // 이곳에 기능을 등록하세요. 예) manager.register(GuildFeature(context))
        // NMS가 필요한 기능에만 nms를 생성자로 전달하세요.
    }
}
