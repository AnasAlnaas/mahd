package ly.mahd.app.logic

import kotlin.math.ceil

/** How to draw something at its true length on a screen, kept apart from Android code so it can be unit tested. */
object TrueSize {
    private const val CM_PER_INCH = 2.54f

    /** The first and last week with a picture: before, there is nothing to measure; after, it is wider than a phone. */
    val WEEKS = 4..12

    /**
     * Dots in one real centimetre. [xdpi] is what the phone says about its own screen; a few phones say nonsense, and then
     * the rounded density that Android itself uses ([densityDpi]) is nearer the truth.
     */
    fun dotsPerCm(xdpi: Float, densityDpi: Int): Float =
        (if (xdpi in densityDpi * 0.7f..densityDpi * 1.4f) xdpi else densityDpi.toFloat()) / CM_PER_INCH

    /**
     * How many millimetres the ruler under a thing of [lengthCm] shows: whole centimetres, or as much as there is
     * [roomCm] for. Null when the thing itself does not fit.
     */
    fun rulerMm(lengthCm: Double, roomCm: Float): Int? {
        val wanted = ceil(lengthCm + 0.4).toInt().coerceAtLeast(2) * 10
        return minOf(wanted, (roomCm * 10).toInt()).takeIf { it >= lengthCm * 10 }
    }
}
