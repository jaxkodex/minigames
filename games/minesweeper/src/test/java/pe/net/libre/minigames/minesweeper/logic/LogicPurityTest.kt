package pe.net.libre.minigames.minesweeper.logic

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The rules must stay plain Kotlin so they can move to Kotlin Multiplatform unchanged. */
class LogicPurityTest {
    @Test
    fun logicPackageHasNoAndroidImports() {
        val dir = File("src/main/java/pe/net/libre/minigames/minesweeper/logic")
        val sources = dir.walk().filter { it.extension == "kt" }.toList()
        assertTrue("no sources found in ${dir.absolutePath}", sources.isNotEmpty())
        val offenders = sources.flatMap { file ->
            file.readLines()
                .filter { it.startsWith("import android") || it.startsWith("import androidx") }
                .map { "${file.name}: $it" }
        }
        assertTrue("Android imports in logic/:\n" + offenders.joinToString("\n"), offenders.isEmpty())
    }
}
