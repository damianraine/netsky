package tv.netsky.core.util

fun floorMod(value: Int, modulus: Int): Int {
    if (modulus <= 0) return 0
    val remainder = value % modulus
    return if (remainder < 0) remainder + modulus else remainder
}

fun floorMod(value: Long, modulus: Long): Long {
    if (modulus <= 0L) return 0L
    val remainder = value % modulus
    return if (remainder < 0) remainder + modulus else remainder
}
