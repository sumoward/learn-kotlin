package ie.ward.routine

import java.io.File
import java.io.IOException
import java.io.PrintStream
import java.nio.file.InvalidPathException
import kotlin.system.exitProcess

/**
 * Console version of the board — the same [RoutineBoard] state the Compose
 * UI renders, so the sample runs anywhere a JVM does:
 *
 *   --demo            scripted morning for Oscar and Padraig (no input)
 *   (no args)         interactive: type a step number to tap it, q to quit
 *   --save <file>     persist the board and simulated clock to <file>
 */
fun main(args: Array<String>) {
    val status = runCli(args, ::readlnOrNull, System.out, System.err)
    if (status != 0) exitProcess(status)
}

internal fun runCli(args: Array<String>, readLine: () -> String?, output: PrintStream, errors: PrintStream): Int {
    fun usage(message: String): Int {
        errors.println(message)
        errors.println("Usage: learn-kotlin [--demo | --save <path>]")
        return 2
    }

    if (args.isEmpty()) return interactive(null, readLine, output, errors)
    return when (args[0]) {
        "--demo" -> {
            if (args.size != 1) return usage("--demo does not take other arguments.")
            demo(output)
            0
        }
        "--save" -> {
            val path = args.getOrNull(1)?.takeIf { it.isNotBlank() && !it.startsWith("--") }
                ?: return usage("--save requires a path.")
            if (args.size != 2) return usage("Unexpected argument: ${args[2]}")
            val file = File(path)
            try {
                file.toPath()
            } catch (_: InvalidPathException) {
                return usage("Invalid save path.")
            }
            interactive(file, readLine, output, errors)
        }
        else -> usage("Unknown argument: ${args[0]}")
    }
}

private fun render(board: ChildBoard): String = buildString {
    appendLine("🌅 ${board.childName}'s morning board — ${board.doneCount}/${board.entries.size} done, ${board.progressPercent}%, ${board.totalStars}")
    board.entries.forEachIndexed { i, e ->
        val marker = when (e.state) {
            StepState.Todo -> "⬜"
            is StepState.Doing -> "⏳"
            is StepState.Done -> "✅"
        }
        appendLine("  ${i + 1}. $marker ${e.step.emoji} ${e.step.title} (target ${e.step.target.inWholeMinutes}m) — ${e.state.label()}")
    }
    board.nextStep?.let { appendLine("  Next up: ${it.step.emoji} ${it.step.title}") }
        ?: appendLine("  🎉 All done — shoes on, out the door!")
}

private fun demo(output: PrintStream) {
    // A fake clock the script advances, so the demo is instant and repeatable.
    var minute = 7 * 60 + 30 // 07:30
    for ((name, times) in listOf(
        "Oscar" to listOf(4, 9, 2, 3, 2),
        "Padraig" to listOf(6, 12, 1, 4, 3),
    )) {
        val board = RoutineBoard(name) { minute }
        output.println(render(board.board))
        for ((entry, took) in board.board.entries.zip(times)) {
            board.tap(entry.step.id)          // start
            minute += took
            board.tap(entry.step.id)          // finish
            output.println(render(board.board))
        }
        output.println("${board.board.childName} finished with ${board.board.totalStars} (${board.board.totalStars.count} stars)\n")
    }
}

private fun interactive(saveFile: File?, readLine: () -> String?, output: PrintStream, errors: PrintStream): Int {
    var minute = 0
    val store = saveFile?.let(::FileBoardStore)
    val board = RoutineBoard("Oscar") { minute }
    try {
        store?.loadSnapshot("Oscar")?.let { snapshot ->
            board.restore(snapshot.board)
            // Older saves only record when a step started, not how far the clock had advanced.
            minute = snapshot.clockMinute ?: snapshot.board.entries.mapNotNull {
                (it.state as? StepState.Doing)?.startedAtMinute
            }.maxOrNull() ?: 0
            output.println("(restored saved board)")
        }
    } catch (e: IOException) {
        errors.println("Could not load saved board: ${e.message}")
        return 1
    }

    output.println("Tap a step by number (tap again to finish it). +5 advances the clock 5 minutes, r resets, q quits.")
    while (true) {
        output.println(render(board.board))
        output.print("> ")
        val input = readLine()?.trim()?.lowercase() ?: break
        when {
            input == "q" || input.isEmpty() -> break
            input == "r" -> board.reset()
            input.startsWith("+") -> {
                val advance = input.drop(1).takeIf { digits -> digits.all { it in '0'..'9' } }?.toIntOrNull()
                if (advance == null || advance > Int.MAX_VALUE - minute) {
                    output.println("Use +N with a non-negative number of minutes that fits on the clock.")
                    continue
                }
                minute += advance
            }
            else -> {
                val index = input.toIntOrNull()?.takeIf { it > 0 }?.minus(1)
                val entry = index?.let { board.board.entries.getOrNull(it) }
                if (entry == null) {
                    output.println("Pick a number 1-${board.board.entries.size}, +N, r or q.")
                    continue
                }
                board.tap(entry.step.id)
            }
        }
        try {
            store?.save(board.board, minute)
        } catch (e: IOException) {
            errors.println("Could not save board: ${e.message}")
            return 1
        }
    }
    output.println("Bye! Final board:\n${render(board.board)}")
    return 0
}
