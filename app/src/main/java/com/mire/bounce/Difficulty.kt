package com.mire.bounce

/** Lives are spare attempts; 0 means one attempt with no respawn. */
internal enum class Difficulty(val title: String, val lives: Int, val description: String) {
    EASY("Easy", 5, "5 spare lives"),
    NORMAL("Normal", 3, "3 spare lives"),
    HARD("Hard", 1, "1 spare life"),
    HARDCORE("Hardcore", 0, "0 lives · No retries");

    companion object {
        val MODES = values().toList()
        fun restore(saved: String?, legacyLives: Int = 3): Difficulty {
            return MODES.firstOrNull { it.name == saved } ?: when (legacyLives) {
                5 -> EASY
                1, 2 -> HARD
                0 -> HARDCORE
                else -> NORMAL
            }
        }
    }
}
