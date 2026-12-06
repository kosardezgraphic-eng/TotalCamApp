#!/usr/bin/env bash
# Offline fallback: run the actual assertion bodies without downloading JUnit.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${KOTLIN_HOME:?Set KOTLIN_HOME to a Kotlin 2.0.21 compiler distribution}"
: "${JAVA_HOME:?Set JAVA_HOME to Java 17}"
export JAVA_HOME
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
python3 - "$work" <<'PY'
from pathlib import Path
import sys
out = Path(sys.argv[1])
source = Path('core/surveying/src/test/kotlin/com/totalstation/engine/SurveyTest.kt').read_text()
(out / 'SurveyTest.kt').write_text(source.replace('import org.junit.jupiter.api.Test', '').replace('@Test ', ''))
(out / 'EngineRunner.kt').write_text('''import com.totalstation.engine.SurveyTest
fun main() {
    val instance = SurveyTest()
    val methods = SurveyTest::class.java.declaredMethods.filter {
        java.lang.reflect.Modifier.isPublic(it.modifiers) && it.parameterCount == 0
    }.sortedBy { it.name }
    check(methods.isNotEmpty())
    methods.forEach { method ->
        try { method.invoke(instance); println("PASS ${method.name}") }
        catch (e: java.lang.reflect.InvocationTargetException) { throw e.targetException }
    }
    println("${methods.size} engine assertion tests passed")
}
''')
PY
"$KOTLIN_HOME/bin/kotlinc" core/surveying/src/main/kotlin/com/totalstation/engine/*.kt "$work"/*.kt \
  -cp "$KOTLIN_HOME/lib/kotlin-test.jar" -include-runtime -d "$work/tests.jar"
"$JAVA_HOME/bin/java" -cp "$work/tests.jar:$KOTLIN_HOME/lib/kotlin-test.jar" EngineRunnerKt
