package ie.ward.routine

import java.io.File

/**
 * Console version of the board — the same [RoutineBoard] state the Compose
 * UI renders, so the sample runs anywhere a JVM does:
 *
 *   --demo            scripted morning for Oscar and Padraig (no input)
 *   (no args)         interactive: type a step number to tap it, q to quit
 *   --save <file>     persist the board to <file> after every tap
 */
fun main(args: Array<String>) {
    val saveFile = args.indexOf("--save").takeIf { it >= 0 }
        ?.let { File(args.getOrElse(it + 1) { "routine-board.txt" }) }

    if ("--demo" in args) {
        demo()
        return
    }
    interactive(saveFile)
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

private fun demo() {
    // A fake clock the script advances, so the demo is instant and repeatable.
    var minute = 7 * 60 + 30 // 07:30
    for ((name, times) in listOf(
        "Oscar" to listOf(4, 9, 2, 3, 2),
        "Padraig" to listOf(6, 12, 1, 4, 3),
    )) {
        val board = RoutineBoard(name) { minute }
        println(render(board.board))
        for ((entry, took) in board.board.entries.zip(times)) {
            board.tap(entry.step.id)          // start
            minute += took
            board.tap(entry.step.id)          // finish
            println(render(board.board))
        }
        println("${board.board.childName} finished with ${board.board.totalStars} (${board.board.totalStars.count} stars)\n")
    }
}

private fun interactive(saveFile: File?) {
    var minute = 0
    val store = saveFile?.let(::FileBoardStore)
    val board = RoutineBoard("Oscar") { minute }
    store?.load("Oscar")?.let { board.restore(it); println("(restored saved board)") }

    println("Tap a step by number (tap again to finish it). +5 advances the clock 5 minutes, r resets, q quits.")
    while (true) {
        println(render(board.board))
        print("> ")
        val input = readlnOrNull()?.trim()?.lowercase() ?: break
        when {
            input == "q" || input.isEmpty() -> break
            input == "r" -> board.reset()
            input.startsWith("+") -> minute += input.drop(1).toIntOrNull() ?: 0
            else -> {
                val index = input.toIntOrNull()?.minus(1)
                val entry = index?.let { board.board.entries.getOrNull(it) }
                if (entry == null) println("Pick a number 1-${board.board.entries.size}, +N, r or q.")
                else board.tap(entry.step.id).onFailure { println("⚠ ${it.message}") }
            }
        }
        store?.save(board.board)
    }
    println("Bye! Final board:\n${render(board.board)}")
}
