package com.tacke.benchmark.data.model

/**
 * GPU 基准测试分数。
 *
 * 部分测试项目（例如旧显卡跑 Speed Way / Solar Bay Extreme）没有成绩，
 * 3DMark 会返回 maxValue=0 以及 "median":"NaN"，因此两个字段都允许为空，
 * 避免把无效数据当成正常分数继续参与计算。
 */
data class BenchmarkScores(
    val maxScore: Int? = null,
    val medianScore: Double? = null
) {
    val validMaxScore: Int?
        get() = maxScore?.takeIf { it > 0 }

    val validMedianScore: Double?
        get() = medianScore?.takeIf { it.isFinite() && it > 0.0 }

    val hasAnyScore: Boolean
        get() = validMaxScore != null || validMedianScore != null
}
