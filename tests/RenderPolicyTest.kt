package com.mire.bounce

/** Run with the standalone Kotlin compiler; no Android dependencies. */
fun main() {
    val normal = RenderPolicy(false)
    check(!normal.lowGraphics)
    check(normal.frameIntervalNs(true) == 16_666_667L)
    check(normal.frameIntervalNs(false) == 33_333_333L)
    repeat(45) { normal.observeFrame(12_000_000L) }
    repeat(44) { normal.observeFrame(25_000_000L) }
    check(!normal.lowGraphics) // no premature switching
    normal.observeFrame(25_000_000L)
    check(normal.lowGraphics)
    check(normal.frameIntervalNs(true) == 33_333_333L)
    repeat(180) { normal.observeFrame(8_000_000L) }
    check(normal.lowGraphics) // stays stable during the session
    normal.setMode(1)
    repeat(180) { normal.observeFrame(80_000_000L) }
    check(!normal.lowGraphics) // manual Smooth mode
    normal.setMode(2)
    check(normal.lowGraphics)
    normal.setMode(0)
    check(!normal.lowGraphics) // explicitly re-enable Auto
    repeat(90) { normal.observeFrame(16_000_000L) }
    check(!normal.lowGraphics)
    val older = RenderPolicy(true)
    check(older.lowGraphics)
    older.setMode(1)
    check(!older.lowGraphics)
    older.setMode(0)
    check(older.lowGraphics)
    println("PASS: RenderPolicy modes, frame targets, auto threshold and stable fallback")
}
