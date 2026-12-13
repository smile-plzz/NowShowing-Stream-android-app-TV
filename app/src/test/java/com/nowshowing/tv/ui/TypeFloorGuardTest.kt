package com.nowshowing.tv.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the 16 sp TV type floor in source literals across all of ui/. */
class TypeFloorGuardTest {
    @Test fun noSubFloorFontSizeLiterals() {
        val root = File("src/main/java/com/nowshowing/tv/ui")
        val bad = Regex("""fontSize = (\d+(\.\d+)?)\.sp""")
        val offenders = root.walkTopDown()
            .filter { it.extension == "kt" }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, l ->
                bad.find(l)?.takeIf { it.groupValues[1].toFloat() < 16f }?.let { "${f.name}:${i + 1}" }
            } }
            .toList()
        assertTrue("Sub-16sp literals: $offenders", offenders.isEmpty())
    }
}
