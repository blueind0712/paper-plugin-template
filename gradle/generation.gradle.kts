import org.gradle.api.logging.Logger
import java.io.File
import java.nio.file.Files

object ModuleScaffolder {
    fun scaffold(rootDir: File, log: Logger, path: String, role: String, pkg: String, className: String, body: String) {
        val dir = rootDir.resolve(path)
        check(!dir.exists()) { "같은 경로가 이미 있어 덮어쓰지 않았습니다. ($path)" }
        Files.createDirectory(dir.toPath())
        val src = dir.resolve("src/main/kotlin/${pkg.replace('.', '/')}")
        Files.createDirectories(src.toPath())
        dir.resolve("build.gradle.kts").writeText("plugins { id(\"template.$role\") }\n")
        src.resolve("$className.kt").writeText("package $pkg\n\n$body\n")
        log.lifecycle("$path 모듈을 생성했습니다. $className 등록 방법은 아래와 같습니다.")
    }
}

val projectRootDir = layout.projectDirectory.asFile
val moduleNameProperty = providers.gradleProperty("moduleName")
val mcVersionProperty = providers.gradleProperty("mcVersion")

tasks.register("createFeature") {
    group = "template"
    description = "기능 모듈을 생성합니다. 예) createFeature -PmoduleName=guild"
    val rootDir = projectRootDir
    val moduleName = moduleNameProperty
    doLast {
        val name = moduleName.orNull.orEmpty()
        require(
            name.matches(Regex("[a-z][a-z0-9]*(-[a-z0-9]+)*")) &&
                    name !in setOf("api", "build", "src", "out")
        ) { "기능 이름은 영문 소문자로 시작하고 소문자, 숫자, 하이픈으로 작성하세요. api, build, src, out은 예약어입니다. 예) -PmoduleName=guild" }
        val type = name.split('-').joinToString("") { it.replaceFirstChar(Char::uppercaseChar) } + "Feature"
        val segment = name.replace('-', '_')
        val pkg = "dev.blueind.features.$segment"
        ModuleScaffolder.scaffold(
            rootDir, logger, "features/$name", "feature", pkg, type, """
            import dev.blueind.features.api.Feature
            import dev.blueind.features.api.FeatureContext

            class $type(private val context: FeatureContext) : Feature {
                override val id = "$name"
            }
        """.trimIndent()
        )
        logger.lifecycle("Gradle을 새로고침한 뒤 FeatureRegistry.register에 다음 코드를 추가하세요.\nmanager.register($pkg.$type(context))")
    }
}

tasks.register("createNms") {
    group = "template"
    description = "버전별 NMS 모듈을 생성합니다. 예) createNms -PmcVersion=26.4.1"
    val rootDir = projectRootDir
    val mcVersion = mcVersionProperty
    doLast {
        val mc = mcVersion.orNull.orEmpty()
        require(mc.matches(Regex("""\d+(\.\d+)+"""))) { "마인크래프트 버전을 숫자와 점으로 입력하세요. 예) -PmcVersion=26.4.1" }
        val suffix = mc.replace('.', '_')
        val type = "NmsV$suffix"
        val pkg = "dev.blueind.nms.v$suffix"
        ModuleScaffolder.scaffold(
            rootDir, logger, "nms/v$mc", "nms-version", pkg, type, """
            import dev.blueind.nms.api.Nms
            import net.minecraft.SharedConstants

            class $type : Nms {
                override fun serverVersion(): String = SharedConstants.getCurrentVersion().name()
            }
        """.trimIndent()
        )
        logger.lifecycle(
            "Gradle을 새로고침하기 전에 gradle/libs.versions.toml의 [versions]에 다음 줄을 추가하세요.\npaper-v${
                mc.replace(
                    '.',
                    '-'
                )
            } = \"$mc.build.+\""
        )
        logger.lifecycle("NmsRegistry.register에 다음 코드를 추가하세요.\nmanager.register(\"$mc\") { $pkg.$type() }")
    }
}
