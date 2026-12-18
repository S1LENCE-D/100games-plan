package com.playbox.app.games.point24

/**
 * 24 点专用的精确有理数。
 *
 * 24 点里经常出现 8/3、1/3 这类中间结果，用浮点数会带来精度误差（例如 8 / (3 - 8 / 3) 可能算成 23.999…），
 * 因此从求解器到玩家操作全程使用分数。构造后始终保证：
 * - 分母为正；
 * - 分子分母互质；
 * - 零统一表示为 0/1。
 */
class Fraction private constructor(
    val numerator: Int,
    val denominator: Int,
) {
    val isZero: Boolean get() = numerator == 0

    val isInteger: Boolean get() = denominator == 1

    /** 展示形式：分母为 1 时显示整数，否则显示 "n/d"。 */
    val display: String
        get() = if (denominator == 1) numerator.toString() else "$numerator/$denominator"

    operator fun plus(other: Fraction): Fraction = of(
        numerator = numerator * other.denominator + other.numerator * denominator,
        denominator = denominator * other.denominator,
    )

    operator fun minus(other: Fraction): Fraction = of(
        numerator = numerator * other.denominator - other.numerator * denominator,
        denominator = denominator * other.denominator,
    )

    operator fun times(other: Fraction): Fraction = of(
        numerator = numerator * other.numerator,
        denominator = denominator * other.denominator,
    )

    /** 除法；除数为 0 时抛出 [IllegalArgumentException]，调用方应先用 [isZero] 判断或在运算前拦截。 */
    operator fun div(other: Fraction): Fraction {
        require(!other.isZero) { "除数不能为 0" }
        return of(
            numerator = numerator * other.denominator,
            denominator = denominator * other.numerator,
        )
    }

    override fun equals(other: Any?): Boolean =
        other is Fraction && numerator == other.numerator && denominator == other.denominator

    override fun hashCode(): Int = 31 * numerator + denominator

    override fun toString(): String = display

    companion object {
        val ZERO: Fraction = Fraction(0, 1)
        val ONE: Fraction = Fraction(1, 1)
        val TARGET: Fraction = Fraction(24, 1)

        /**
         * 构造并约分一个分数。分母为负时会自动把符号移到分子上。
         *
         * @throws IllegalArgumentException 当 [denominator] 为 0 时。
         */
        fun of(numerator: Int, denominator: Int = 1): Fraction {
            require(denominator != 0) { "分母不能为 0" }
            if (numerator == 0) return ZERO
            val sign = if (denominator < 0) -1 else 1
            val divisor = gcd(abs(numerator), abs(denominator))
            return Fraction(
                numerator = numerator / divisor * sign,
                denominator = denominator / divisor * sign,
            )
        }

        private fun abs(value: Int): Int = if (value < 0) -value else value

        /** 辗转相除法求最大公约数；入参保证为正数。 */
        private fun gcd(first: Int, second: Int): Int {
            var a = first
            var b = second
            while (b != 0) {
                val remainder = a % b
                a = b
                b = remainder
            }
            return if (a == 0) 1 else a
        }
    }
}
