package com.mire.bounce

/** A traversable solid bridge with a separate lower passage. The tile grid
 * provides both collision surfaces; this metadata only locates the themed
 * recessed arch and the route-validation gate. */
internal data class SplitPassage(val left: Int, val right: Int, val top: Int, val floor: Int)
internal val SPLIT_PASSAGES = listOf(
    listOf(SplitPassage(22, 31, 8, 12)), // 01
    listOf(SplitPassage(43, 53, 8, 12)), // 02
    listOf(SplitPassage(44, 54, 8, 12)), // 03
    listOf(SplitPassage(18, 29, 7, 11)), // 04
    listOf(SplitPassage(46, 58, 8, 12)), // 05
    listOf(SplitPassage(35, 45, 11, 15)), // 06
    listOf(SplitPassage(46, 57, 10, 14)), // 07
    listOf(SplitPassage(17, 29, 7, 11)), // 08
    listOf(SplitPassage(36, 48, 6, 11)), // 09
    listOf(SplitPassage(48, 61, 5, 10)), // 10
    listOf(SplitPassage(34, 45, 11, 15), SplitPassage(91, 100, 10, 14)), // 11
    listOf(SplitPassage(39, 51, 7, 12)), // 12
    listOf(SplitPassage(54, 66, 10, 15), SplitPassage(97, 107, 8, 12)), // 13
    listOf(SplitPassage(18, 30, 8, 13), SplitPassage(106, 116, 10, 14)), // 14
    listOf(SplitPassage(52, 65, 7, 12), SplitPassage(104, 115, 5, 9)), // 15
    listOf(SplitPassage(18, 31, 7, 12)), // 16
    listOf(SplitPassage(39, 51, 9, 14), SplitPassage(106, 118, 11, 16)), // 17
    listOf(SplitPassage(25, 39, 7, 12), SplitPassage(110, 121, 8, 12)), // 18
    listOf(SplitPassage(29, 42, 6, 11), SplitPassage(115, 127, 5, 10)), // 19
    listOf(SplitPassage(29, 43, 5, 10), SplitPassage(111, 124, 11, 16)), // 20
    listOf(SplitPassage(36, 49, 12, 17), SplitPassage(92, 105, 6, 11)), // 21
    listOf(SplitPassage(18, 32, 8, 13), SplitPassage(96, 109, 10, 15)), // 22
    listOf(SplitPassage(57, 71, 9, 14), SplitPassage(116, 129, 12, 17)), // 23
    listOf(SplitPassage(19, 34, 7, 12), SplitPassage(109, 123, 5, 10)), // 24
    listOf(SplitPassage(37, 51, 12, 17), SplitPassage(94, 108, 8, 13)), // 25
    listOf(SplitPassage(30, 44, 11, 16), SplitPassage(97, 111, 7, 12)), // 26
    listOf(SplitPassage(25, 40, 9, 14), SplitPassage(112, 127, 9, 14)), // 27
    listOf(SplitPassage(14, 29, 13, 18), SplitPassage(88, 103, 11, 16)), // 28
    listOf(SplitPassage(19, 34, 8, 13), SplitPassage(113, 128, 9, 14)), // 29
    listOf(SplitPassage(25, 41, 9, 14), SplitPassage(102, 118, 9, 14)), // 30
)
