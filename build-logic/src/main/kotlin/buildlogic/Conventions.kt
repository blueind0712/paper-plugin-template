package buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.plugins.BasePluginExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.tasks.Jar
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import xyz.jpenilla.gremlin.gradle.GremlinExtension
import xyz.jpenilla.gremlin.gradle.WriteDependencySet
import xyz.jpenilla.resourcefactory.paper.PaperPluginYaml
import xyz.jpenilla.runpaper.task.RunServer

private val Project.libs get() = extensions.getByType(VersionCatalogsExtension::class.java).named("libs")
private fun Project.setting(key: String) = providers.gradleProperty(key).get()
private fun Project.module(path: String, scope: String = "implementation") {
    dependencies.add(scope, dependencies.project(mapOf("path" to path)))
}

class JvmConvention : Plugin<Project> {
    override fun apply(project: Project) = with(project) {
        pluginManager.apply("java-library")
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        val javaVersion = libs.findVersion("java").get().requiredVersion
        val moduleId = path.drop(1).replace(':', '-')
        group = setting("pluginGroup") + path.substringBeforeLast(':').replace(':', '.')
        version = setting("pluginVersion")
        extensions.getByType(BasePluginExtension::class.java).archivesName.set(moduleId)
        extensions.getByType(JavaPluginExtension::class.java).toolchain.languageVersion
            .set(JavaLanguageVersion.of(javaVersion))
        extensions.getByType(KotlinJvmProjectExtension::class.java).compilerOptions.apply {
            jvmTarget.set(JvmTarget.fromTarget(javaVersion))
            moduleName.set(moduleId)
        }
        tasks.withType(JavaCompile::class.java).configureEach { it.options.encoding = "UTF-8" }
        val kotlinStdlib = libs.findLibrary("kotlin-stdlib").get()
        dependencies.add("compileOnly", kotlinStdlib)
        dependencies.add("testImplementation", kotlinStdlib)
        dependencies.add("testImplementation", dependencies.platform(libs.findLibrary("junit-bom").get()))
        dependencies.add("testImplementation", "org.junit.jupiter:junit-jupiter")
        dependencies.add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
        tasks.withType(Test::class.java).configureEach { it.useJUnitPlatform() }
    }
}

class CoreConvention : Plugin<Project> {
    override fun apply(project: Project) = project.pluginManager.apply("template.jvm")
}

class PaperConvention : Plugin<Project> {
    override fun apply(project: Project) = with(project) {
        pluginManager.apply("template.jvm")
        val api = libs.findLibrary("paper-api").get()
        dependencies.add("compileOnly", api)
        dependencies.add("testImplementation", api)
        Unit
    }
}

class FeatureApiConvention : Plugin<Project> {
    override fun apply(project: Project) = project.pluginManager.apply("template.paper")
}

class FeatureConvention : Plugin<Project> {
    override fun apply(project: Project) = with(project) {
        pluginManager.apply("template.paper")
        module(":core")
        module(":features:api")
        if ("api" in childProjects) module("$path:api")
    }
}

class FeaturesConvention : Plugin<Project> {
    override fun apply(project: Project) = with(project) {
        pluginManager.apply("template.paper")
        module(":features:api")
        module(":nms:api", "api")
        childProjects.keys.sorted().filterNot { it == "api" }.forEach { module(":features:$it") }
    }
}

class NmsApiConvention : Plugin<Project> {
    override fun apply(project: Project) = project.pluginManager.apply("template.paper")
}

class NmsVersionConvention : Plugin<Project> {
    override fun apply(project: Project) = with(project) {
        pluginManager.apply("template.jvm")
        pluginManager.apply("io.papermc.paperweight.userdev")
        module(":core")
        module(":nms:api")
        val key = "paper-" + name.replace('.', '-')
        val bundle = libs.findVersion(key).orElseThrow {
            IllegalArgumentException("$path 모듈의 개발 번들 버전이 없습니다. gradle/libs.versions.toml의 [versions]에 $key 항목을 추가하세요.")
        }.requiredVersion
        require(bundle.startsWith(name.drop(1) + ".build.")) { "개발 번들 버전($bundle)이 $path 모듈과 일치하지 않습니다." }
        dependencies.add("paperweightDevelopmentBundle", "io.papermc.paper:dev-bundle:$bundle")
        Unit
    }
}

class NmsConvention : Plugin<Project> {
    override fun apply(project: Project) = with(project) {
        pluginManager.apply("template.paper")
        module(":nms:api", "api")
        childProjects.keys.sorted().filterNot { it == "api" }.forEach { module(":nms:$it") }
        val versions = childProjects.keys.filterNot { it == "api" }.sorted().joinToString(",") { it.drop(1) }
        tasks.withType(Test::class.java).configureEach {
            it.systemProperty("template.nms.versions", versions)
        }
    }
}

class PluginConvention : Plugin<Project> {
    override fun apply(project: Project) = with(project) {
        pluginManager.apply("template.paper")
        pluginManager.apply("com.gradleup.shadow")
        pluginManager.apply("xyz.jpenilla.run-paper")
        pluginManager.apply("xyz.jpenilla.resource-factory-paper-convention")
        pluginManager.apply("xyz.jpenilla.gremlin-gradle")
        module(":features")
        module(":nms")
        val baseline = libs.findLibrary("paper-api").get().get().version!!.substringBefore(".build.")
        configureMetadata(baseline)
        configureDownloads()
        configureServers(baseline)
        tasks.named("shadowJar", Jar::class.java).configure { jar ->
            jar.archiveBaseName.set(setting("pluginName"))
            jar.archiveClassifier.set("")
            jar.filesMatching("META-INF/*.kotlin_module") {
                it.duplicatesStrategy = DuplicatesStrategy.INCLUDE
            }
        }
    }

    private fun Project.configureMetadata(baseline: String) {
        val yaml = extensions.getByType(PaperPluginYaml::class.java)
        yaml.name.set(setting("pluginName"))
        yaml.main.set(setting("pluginMain"))
        yaml.version.set(setting("pluginVersion"))
        yaml.authors.set(listOf(setting("pluginAuthor")))
        yaml.apiVersion.set(baseline)
        // Kotlin 진입점을 불러오기 전에 Java로 작성된 Gremlin 로더가 라이브러리를 연결합니다.
        yaml.loader.set("xyz.jpenilla.gremlin.runtime.platformsupport.DefaultsPaperPluginLoader")
    }

    private fun Project.configureDownloads() {
        extensions.getByType(GremlinExtension::class.java).defaultJarRelocatorDependencies.set(false)
        val downloads = configurations.getByName("runtimeDownload")
        dependencies.add(downloads.name, libs.findLibrary("kotlin-stdlib").get())
        configurations.getByName("compileOnly").extendsFrom(downloads)
        configurations.getByName("testImplementation").extendsFrom(downloads)
        tasks.named("writeDependencies", WriteDependencySet::class.java).configure {
            it.description = "서버에서 내려받을 라이브러리 목록과 체크섬을 생성합니다."
            it.repos.set(listOf("https://repo.maven.apache.org/maven2/"))
        }
    }

    private fun Project.configureServers(baseline: String) {
        val shadow = tasks.named("shadowJar", Jar::class.java).flatMap { it.archiveFile }
        fun configure(task: RunServer, mc: String) {
            task.description = "Paper $mc 테스트 서버에서 배포용 JAR을 실행합니다."
            task.minecraftVersion(mc)
            task.runDirectory.set(layout.projectDirectory.dir("run/$mc"))
            // Windows에서는 기본 문자셋이 UTF-8이어도 표준 입출력이 MS949일 수 있습니다.
            task.systemProperty("stdin.encoding", "UTF-8")
            task.systemProperty("stdout.encoding", "UTF-8")
            task.systemProperty("stderr.encoding", "UTF-8")
        }
        tasks.named("runServer", RunServer::class.java).configure { configure(it, baseline) }
        // 추가 작업에는 기본 runServer의 자동 JAR 탐색이 적용되지 않습니다.
        project(":nms").childProjects.keys.filterNot { it == "api" }.sorted().forEach { module ->
            val mc = module.removePrefix("v")
            tasks.register("runServer${mc.replace('.', '_')}", RunServer::class.java) {
                it.group = "run paper"
                configure(it, mc)
                it.pluginJars.from(shadow)
            }
        }
    }
}
