package com.nowshowing.tv.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** UI-3: user-visible copy comes from strings.xml. Interpolated templates ("... ${x}") are exempt until they get format strings. */
class StringsGuardTest {
    @Test fun noPlainTextLiteralsInUi() {
        val lit = Regex("""\bText\("[^"$\\]*[A-Za-z][^"$\\]*"""")
        val offenders = File("src/main/java/com/nowshowing/tv/ui").walkTopDown().filter { it.extension == "kt" }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, l -> if (lit.containsMatchIn(l)) "${f.name}:${i + 1}" else null } }.toList()
        assertTrue("Plain Text literals, move to strings.xml: $offenders", offenders.isEmpty())
    }
}
