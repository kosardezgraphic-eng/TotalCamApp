#!/usr/bin/env bash
# Offline assertion runner; the normal Gradle build uses JUnit 5.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${KOTLIN_HOME:?Set KOTLIN_HOME to Kotlin 2.0.21}"
: "${JAVA_HOME:?Set JAVA_HOME to Java 17}"
export JAVA_HOME
coroutines="${COROUTINES_JAR:-$KOTLIN_HOME/lib/kotlinx-coroutines-core-jvm.jar}"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
python3 - "$work" <<'PY'
from pathlib import Path
import sys
out=Path(sys.argv[1])
source=Path('core/domain/src/test/kotlin/com/totalstation/sim/domain/MeasureTargetTest.kt').read_text()
(out/'MeasureTargetTest.kt').write_text(source.replace('import org.junit.jupiter.api.Test','').replace('@Test ',''))
(out/'DomainRunner.kt').write_text('''import com.totalstation.sim.domain.MeasureTargetTest
fun main() {
    val instance=MeasureTargetTest()
    val methods=MeasureTargetTest::class.java.declaredMethods.filter {
        java.lang.reflect.Modifier.isPublic(it.modifiers) && it.parameterCount==0
    }.sortedBy { it.name }
    check(methods.isNotEmpty())
    methods.forEach { method ->
        try { method.invoke(instance); println("PASS ${method.name}") }
        catch(e: java.lang.reflect.InvocationTargetException) { throw e.targetException }
    }
    println("${methods.size} domain assertion tests passed")
}
''')
PY
"$KOTLIN_HOME/bin/kotlinc" core/surveying/src/main/kotlin/com/totalstation/engine/*.kt \
  core/domain/src/main/kotlin/com/totalstation/sim/domain/*.kt "$work"/*.kt \
  -cp "$KOTLIN_HOME/lib/kotlin-test.jar:$coroutines" -include-runtime -d "$work/tests.jar"
"$JAVA_HOME/bin/java" -cp "$work/tests.jar:$KOTLIN_HOME/lib/kotlin-test.jar:$coroutines" DomainRunnerKt
