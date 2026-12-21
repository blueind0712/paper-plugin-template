plugins {
    `java-gradle-plugin`
    alias(libs.plugins.kotlin.jvm)
}

kotlin { jvmToolchain(libs.versions.java.get().toInt()) }

dependencies {
    implementation(libs.kotlin.gradle)
    implementation(libs.shadow.gradle)
    implementation(libs.paperweight.gradle)
    implementation(libs.run.task)
    implementation(libs.resource.factory)
    implementation(libs.gremlin.gradle)
}

gradlePlugin {
    plugins {
        listOf(
            "Jvm", "Paper", "Core", "FeatureApi", "Feature", "Features",
            "NmsApi", "NmsVersion", "Nms", "Plugin"
        ).forEach { role ->
            val suffix = role.replace(Regex("([a-z])([A-Z])"), "$1-$2").lowercase()
            register(role) {
                id = "template.$suffix"
                implementationClass = "buildlogic.${role}Convention"
            }
        }
    }
}
