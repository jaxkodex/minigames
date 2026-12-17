package pe.net.libre.minigames.sinkingmine.logic

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The rules must stay plain Kotlin so they can move to Kotlin Multiplatform unchanged. */
class LogicPurityTest {
    @Test
    fun logicPackageHasNoAndroidImports() {
        // fx/ is animation state, but it's stepped with the rules and tested on the JVM too.
        val dirs = listOf("logic", "fx").map { File("src/main/java/pe/net/libre/minigames/sinkingmine/$it") }
        val sources = dirs.flatMap { dir ->
            dir.walk().filter { it.extension == "kt" }.toList()
                .also { assertTrue("no sources found in ${dir.absolutePath}", it.isNotEmpty()) }
        }
        val offenders = sources.flatMap { file ->
            file.readLines()
                .filter { it.startsWith("import android") || it.startsWith("import androidx") }
                .map { "${file.name}: $it" }
        }
        assertTrue("Android imports in logic/ or fx/:\n" + offenders.joinToString("\n"), offenders.isEmpty())
    }
}
