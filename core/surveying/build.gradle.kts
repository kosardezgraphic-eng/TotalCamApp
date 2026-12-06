plugins { kotlin("jvm") }
kotlin { jvmToolchain(17) }
dependencies { testImplementation(kotlin("test-junit5")) }
tasks.test { useJUnitPlatform() }
dependencies { testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.11.3"); testImplementation("org.junit.jupiter:junit-jupiter-api:5.11.3") }
