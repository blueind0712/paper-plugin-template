import java.util.zip.ZipFile

plugins { base }
apply(from = "gradle/generation.gradle.kts")

val pluginName = providers.gradleProperty("pluginName").get()
val pluginVersion = providers.gradleProperty("pluginVersion").get()
val mainClass = providers.gradleProperty("pluginMain").get()
val pluginAuthor = providers.gradleProperty("pluginAuthor").get()
val kotlinVersion = libs.versions.kotlin.get()
val artifactName = "$pluginName-$pluginVersion.jar"
val shadowFile = layout.projectDirectory.file("plugin/build/libs/$artifactName")
val paperVersion = libs.paper.api.get().version!!.substringBefore(".build.")

fun role(path: String): String = when {
    path == ":core" -> "core"
    path == ":plugin" -> "plugin"
    path == ":features" -> "features"
    path == ":nms" -> "nms"
    path == ":nms:api" -> "nms-api"
    path.startsWith(":nms:") -> "nms-version"
    path.endsWith(":api") -> "feature-api"
    else -> "feature"
}

val missingConventions = mutableListOf<Pair<String, String>>()
val dependencyViolations = mutableListOf<String>()
val hasBaselineNms = findProject(":nms:v$paperVersion") != null
val nmsVersions = project(":nms").childProjects.keys.filterNot { it == "api" }.sorted()

subprojects {
    afterEvaluate {
        val source = role(path)
        val convention = "template.$source"
        if (!pluginManager.hasPlugin(convention)) {
            missingConventions += path to convention
        }
        val permitted = when (source) {
            "core" -> emptySet()
            "plugin" -> setOf("features", "nms")
            "features" -> setOf("feature", "feature-api", "nms-api")
            "feature" -> setOf("core", "feature-api", "nms-api")
            "nms" -> setOf("nms-api", "nms-version")
            "nms-version" -> setOf("core", "nms-api")
            else -> setOf("core")
        }
        for (configuration in configurations) {
            for (dep in configuration.dependencies) {
                if (dep is ProjectDependency && role(dep.path) !in permitted) {
                    dependencyViolations += "허용되지 않는 모듈 의존성입니다. $path -> ${dep.path}"
                }
                val group = dep.group.orEmpty()
                if (source == "core" && (group.startsWith("io.papermc") || group in setOf(
                        "org.bukkit",
                        "org.spigotmc",
                        "net.minecraft"
                    ))
                ) {
                    dependencyViolations += "core 모듈은 마인크래프트 관련 라이브러리에 의존할 수 없습니다. ($group:${dep.name})"
                }
                if (source != "nms-version" && (group == "net.minecraft" || (group == "io.papermc.paper" && dep.name in setOf(
                        "dev-bundle",
                        "paper-server"
                    )))
                ) {
                    dependencyViolations += "버전별 NMS 모듈에서만 $group:${dep.name} 의존성을 사용할 수 있습니다."
                }
            }
        }
    }
}

val verifyModuleStructure = tasks.register("verifyModuleStructure") {
    description = "플러그인 이름과 모듈별 빌드 설정을 검사합니다."
    group = "verification"
    val targetName = pluginName
    val missing = missingConventions
    doLast {
        require(targetName.matches(Regex("[A-Za-z0-9_-]+"))) { "Paper 플러그인 이름이 올바르지 않습니다. 영문자, 숫자, 밑줄과 하이픈만 사용하세요. ($targetName)" }
        missing.forEach { (modulePath, convention) ->
            error("$modulePath 모듈에 $convention 플러그인을 적용하세요.")
        }
    }
}

val verifyModuleDependencies = tasks.register("verifyModuleDependencies") {
    description = "모듈 간 의존성과 서버 라이브러리 사용 범위를 검사합니다."
    group = "verification"
    val violations = dependencyViolations
    doLast {
        check(violations.isEmpty()) { violations.distinct().joinToString("\n") }
    }
}

val verifyNmsVersions = tasks.register("verifyNmsVersions") {
    description = "NMS 모듈과 등록된 서버 버전이 일치하는지 검사합니다."
    group = "verification"
    // NmsManagerTest에서 실제 등록된 버전과 탐색한 모듈 목록을 비교합니다.
    dependsOn(":nms:test")
    val baseline = paperVersion
    val exists = hasBaselineNms
    doLast {
        check(exists) { "기준 버전에 해당하는 NMS 모듈이 없습니다. (v$baseline)" }
    }
}

val verifyPluginJar = tasks.register("verifyPluginJar") {
    description = "배포 JAR에 포함된 클래스와 Paper 플러그인 설정을 검사합니다."
    group = "verification"
    dependsOn(":plugin:shadowJar")
    inputs.file(shadowFile)
    val jarFile = shadowFile
    val expectedName = pluginName
    val expectedVersion = pluginVersion
    val expectedMain = mainClass
    val expectedAuthor = pluginAuthor
    val expectedKotlin = kotlinVersion
    val expectedArtifact = artifactName
    val expectedPaper = paperVersion
    val registeredVersions = nmsVersions
    doLast {
        ZipFile(jarFile.asFile).use { jar ->
            val names = jar.entries().asSequence().map { it.name }.toList()
            val loader = "xyz.jpenilla.gremlin.runtime.platformsupport.DefaultsPaperPluginLoader"
            val required = listOf(
                "paper-plugin.yml", "dependencies.txt",
                loader.replace('.', '/') + ".class", expectedMain.replace('.', '/') + ".class",
                "dev/blueind/features/FeatureManager.class", "dev/blueind/features/api/Feature.class",
                "dev/blueind/nms/NmsManager.class", "dev/blueind/nms/api/Nms.class"
            )
            required.forEach { name -> check(names.count { it == name } == 1) { "JAR에 파일이 없거나 중복되어 있습니다. ($name)" } }
            val forbidden = listOf("org/bukkit/", "net/minecraft/", "io/papermc/paper/", "io/papermc/paperweight/")
            check("plugin.yml" !in names && names.none { name -> forbidden.any(name::startsWith) }) {
                "$expectedArtifact 파일에 plugin.yml 또는 서버 클래스가 포함되어 있습니다."
            }
            registeredVersions.forEach { version ->
                val prefix = "dev/blueind/nms/${version.replace('.', '_')}/"
                check(names.any { it.startsWith(prefix) && it.endsWith(".class") }) { "$prefix 경로에 NMS 구현 클래스가 없습니다." }
            }
            check(names.none { it.startsWith("kotlin/") && it.endsWith(".class") }) {
                "배포 JAR에 Gremlin으로 불러올 Kotlin 표준 라이브러리가 포함되어 있습니다."
            }
            fun lines(file: String) = jar.getInputStream(jar.getEntry(file)).bufferedReader().use { it.readLines() }
            val libraries = lines("dependencies.txt")
            val stdlib = "org.jetbrains.kotlin:kotlin-stdlib:$expectedKotlin@jar "
            check(libraries.any { it.startsWith(stdlib) && it.removePrefix(stdlib).matches(Regex("[0-9a-f]{64}")) }) {
                "Gremlin 의존성 목록에서 Kotlin $expectedKotlin 또는 SHA-256 체크섬을 찾을 수 없습니다."
            }
            val yaml = lines("paper-plugin.yml")
            fun scalar(value: String) = value.trim().removeSurrounding("'").removeSurrounding("\"").replace("''", "'")
            mapOf(
                "name" to expectedName, "version" to expectedVersion, "main" to expectedMain,
                "api-version" to expectedPaper, "loader" to loader
            ).forEach { (key, expected) ->
                val value = yaml.singleOrNull { it.startsWith("$key:") }?.substringAfter(':')
                check(value != null && scalar(value) == expected) {
                    "paper-plugin.yml의 $key 설정을 확인하세요. 예상값은 $expected 입니다."
                }
            }
            val authors = yaml.dropWhile { it != "authors:" }.drop(1).takeWhile { it.trimStart().startsWith("- ") }
            check(authors.any { scalar(it.substringAfter("- ")) == expectedAuthor }) {
                "paper-plugin.yml에 작성자 정보가 없습니다. ($expectedAuthor)"
            }
        }
    }
}

tasks.check {
    dependsOn(verifyModuleStructure, verifyModuleDependencies, verifyNmsVersions, verifyPluginJar)
    dependsOn(subprojects.map { "${it.path}:check" })
}

val buildPlugin = tasks.register<Copy>("buildPlugin") {
    group = "build"
    description = "테스트와 검증을 마친 Paper 플러그인을 build/libs에 복사합니다."
    dependsOn(tasks.check)
    from(shadowFile)
    into(layout.buildDirectory.dir("libs"))
}

tasks.build { dependsOn(buildPlugin) }
