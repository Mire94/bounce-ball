package com.mire.bounce

/** Stable save keys and explicit world indexes. All skins are cosmetic:
 * no radius, speed, jump, traction, damage or other physics modifiers. */
internal enum class BallSkin(
    val key: String, val title: String, val chapter: Int, val accent: Int,
    val trail: Int, val trailLight: Int, val shadow: Int
) {
    BLUE_SPIRIT("blue_spirit", "Blue Spirit", 0, 0xff70ddff.toInt(), 0xff299bff.toInt(), 0xff7befff.toInt(), 0xff06368f.toInt()),
    TIDE_PEARL("tide_pearl", "Tide Pearl", 1, 0xff99ffce.toInt(), 0xff16bc99.toInt(), 0xffa3ffe2.toInt(), 0xff075b67.toInt()),
    LANTERN_HEART("lantern_heart", "Lantern Heart", 2, 0xffffd38c.toInt(), 0xffed8334.toInt(), 0xffffcf80.toInt(), 0xff783110.toInt()),
    FROST_QUARTZ("frost_quartz", "Frost Quartz", 3, 0xffc5edff.toInt(), 0xff73bfff.toInt(), 0xffe3faff.toInt(), 0xff416aa8.toInt()),
    FOUNDRY_CORE("foundry_core", "Foundry Core", 4, 0xffffca72.toInt(), 0xffd79a37.toInt(), 0xffffdc97.toInt(), 0xff35414d.toInt()),
    SKYLINE_PULSE("skyline_pulse", "Skyline Pulse", 5, 0xffd2a0ff.toInt(), 0xff9871f4.toInt(), 0xff6df8ff.toInt(), 0xff231b55.toInt());

    companion object {
        val ALL = values().toList()
        fun fromKey(key: String?): BallSkin = ALL.firstOrNull { it.key == key } ?: BLUE_SPIRIT
    }
}

/** Unlocks are derived from the existing per-level permanent ring masks.
 * No separate unlock flags, no duplicate ring credit, no dependence on the
 * "Unlock all levels" option. Completed replays can fill missing slots. */
internal class SkinAlbum(private val ringTotals: IntArray, private val levelsPerWorld: Int) {
    private val goals = IntArray(BallSkin.ALL.size)
    private val owned = IntArray(BallSkin.ALL.size)
    private val labels = Array(BallSkin.ALL.size) { "" }

    init {
        require(levelsPerWorld > 0 && ringTotals.size == goals.size * levelsPerWorld)
        require(ringTotals.all { it in 1..30 })
        for (i in ringTotals.indices) goals[i / levelsPerWorld] += ringTotals[i]
    }

    fun update(savedMasks: IntArray) {
        require(savedMasks.size == ringTotals.size)
        owned.fill(0)
        for (i in ringTotals.indices) {
            val validBits = (1 shl ringTotals[i]) - 1
            owned[i / levelsPerWorld] += Integer.bitCount(savedMasks[i] and validBits)
        }
        for (i in labels.indices) labels[i] = "${owned[i]}/${goals[i]} rings"
    }

    fun collected(skin: BallSkin): Int = owned[skin.chapter]
    fun required(skin: BallSkin): Int = goals[skin.chapter]
    fun ringLabel(skin: BallSkin): String = labels[skin.chapter]
    fun isUnlocked(skin: BallSkin): Boolean =
        skin == BallSkin.BLUE_SPIRIT || collected(skin) == required(skin)

    fun restore(key: String?): BallSkin = BallSkin.fromKey(key).takeIf { isUnlocked(it) } ?: BallSkin.BLUE_SPIRIT
    fun fraction(skin: BallSkin): Float =
        if (skin == BallSkin.BLUE_SPIRIT) 1f else collected(skin).toFloat() / required(skin)
}
