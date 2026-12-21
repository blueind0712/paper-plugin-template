pluginManagement { includeBuild("build-logic") }

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

rootProject.name = providers.gradleProperty("pluginName").get()
include(":core", ":features", ":features:api", ":nms", ":nms:api", ":plugin")

// 빌드 스크립트가 있는 폴더만 모듈로 인식합니다. 실행할 구현체는 레지스트리에 직접 등록합니다.
for (parent in listOf("features", "nms")) {
    val children = file(parent).listFiles().orEmpty()
        .filter { it.name != "api" && it.resolve("build.gradle.kts").isFile }
        .sortedBy { it.name }
    for (child in children) {
        val pattern = if (parent == "features") Regex("[a-z][a-z0-9]*(-[a-z0-9]+)*")
        else Regex("""v\d+(\.\d+)+""")
        require(pattern.matches(child.name)) { "모듈 이름 형식이 잘못되었습니다. ($parent/${child.name})" }
        val path = ":$parent:${child.name}"
        include(path)
        if (parent == "features" && child.resolve("api/build.gradle.kts").isFile) {
            include("$path:api")
        }
    }
}
