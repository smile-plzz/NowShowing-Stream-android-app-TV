package com.nowshowing.tv.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the 16 sp TV type floor in source literals. Player/ is exempt (overlay HUD, ADR-9). */
class TypeFloorGuardTest {
    @Test fun noSubFloorFontSizeLiteralsOutsidePlayer() {
        val root = File("src/main/java/com/nowshowing/tv/ui")
        val bad = Regex("""fontSize = (\d+(\.\d+)?)\.sp""")
        val offenders = root.walkTopDown()
            .filter { it.extension == "kt" && !it.path.replace('\\', '/').contains("/player/") }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, l ->
                bad.find(l)?.takeIf { it.groupValues[1].toFloat() < 16f }?.let { "${f.name}:${i + 1}" }
            } }
            .toList()
        assertTrue("Sub-16sp literals: $offenders", offenders.isEmpty())
    }
}
