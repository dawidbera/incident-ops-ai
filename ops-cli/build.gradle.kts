plugins {
    application
}

dependencies {
    implementation(project(":ai-core"))
    implementation(libs.picocli)
    implementation(libs.jackson.databind)
    implementation(libs.hibernate.validator)
    implementation("org.glassfish.expressly:expressly:5.0.0")
    annotationProcessor(libs.picocli.codegen)

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
}

application {
    mainClass.set("com.incidentops.cli.IncidentOpsCli")
    applicationName = "ops-cli"
}
