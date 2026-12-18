package com.playbox.app.games.point24

/** 24 点允许的四种二元运算。 */
enum class Point24Operator(val symbol: String) {
    ADD("+"),
    SUBTRACT("−"),
    MULTIPLY("×"),
    DIVIDE("÷");

    /**
     * 计算 `left operator right` 的精确结果。
     * 除以 0 没有定义，返回 null，由调用方决定如何提示或跳过该分支。
     */
    fun apply(left: Fraction, right: Fraction): Fraction? = when (this) {
        ADD -> left + right
        SUBTRACT -> left - right
        MULTIPLY -> left * right
        DIVIDE -> if (right.isZero) null else left / right
    }
}

/** 一步合成：left op right = result。 */
data class Point24Step(
    val left: Fraction,
    val operator: Point24Operator,
    val right: Fraction,
    val result: Fraction,
) {
    /** 供提示与“上一步”展示的算式，例如 "8 ÷ 3 = 8/3"。 */
    val text: String
        get() = "${left.display} ${operator.symbol} ${right.display} = ${result.display}"
}

/** 从某一组数字出发的完整解法；[steps] 按实际合成顺序排列，为空表示输入本身已经是 24。 */
data class Point24Solution(
    val steps: List<Point24Step>,
)

/**
 * 24 点精确求解器。
 *
 * 采用“两两合并”的穷举：每一步从当前数字中任选两张牌（有序，以覆盖减法和除法的两个方向）做一次运算并放回，
 * 直到只剩一个数。任意加括号的算式都等价于某种两两合并顺序，因此搜索是完备的。
 * 4 个数字时最坏分支约 48 × 24 × 8 ≈ 9216 次，结果全部为精确分数，求解耗时在毫秒级。
 */
object Point24Solver {

    /**
     * 搜索一组数字（可以是整数，也可以是合成后的分数）能否得到 24。
     *
     * @return 找到的完整解法，其中第一步一定是当前输入中的两张牌；无解时返回 null。
     */
    fun solve(values: List<Fraction>): Point24Solution? {
        if (values.isEmpty()) return null
        val steps = search(values) ?: return null
        return Point24Solution(steps)
    }

    /** 只判断是否有解。 */
    fun isSolvable(values: List<Fraction>): Boolean = search(values) != null

    /** 整数牌面的求解便捷入口。 */
    fun solveNumbers(numbers: List<Int>): Point24Solution? = solve(numbers.map { Fraction.of(it) })

    /** 整数牌面的可解性判断便捷入口。 */
    fun isSolvableNumbers(numbers: List<Int>): Boolean = isSolvable(numbers.map { Fraction.of(it) })

    private fun search(values: List<Fraction>): List<Point24Step>? {
        if (values.size == 1) {
            return if (values[0] == Fraction.TARGET) emptyList() else null
        }
        val count = values.size
        for (leftIndex in 0 until count) {
            for (rightIndex in 0 until count) {
                if (leftIndex == rightIndex) continue
                val left = values[leftIndex]
                val right = values[rightIndex]
                for (operator in Point24Operator.entries) {
                    val result = operator.apply(left, right) ?: continue
                    val next = ArrayList<Fraction>(count - 1)
                    for (index in 0 until count) {
                        if (index != leftIndex && index != rightIndex) next.add(values[index])
                    }
                    next.add(result)
                    val rest = search(next) ?: continue
                    return buildList {
                        add(Point24Step(left = left, operator = operator, right = right, result = result))
                        addAll(rest)
                    }
                }
            }
        }
        return null
    }
}
