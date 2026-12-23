plugins {
    `java-library`
}

dependencies {
    api(platform(libs.langchain4j.bom))

    api(libs.langchain4j.core)
    api(libs.langchain4j.ollama)
    api(libs.langchain4j.open.ai)
    api(libs.langchain4j.pgvector)
    api(libs.jakarta.validation.api)

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.hibernate.validator)
    testImplementation("org.glassfish.expressly:expressly:5.0.0")
}
