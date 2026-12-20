package com.tango.app.data

/** One row of the bundled word list, plus values derived once at load time. */
data class Word(
    val rank: Int,
    val lemma: String,
    val zipf: Double,
    val coveragePct: Double,
    /** This word's own part of the coverage: coverage_pct(rank) - coverage_pct(rank - 1). */
    val coverageShare: Double,
    val forms: String,
    val ja: String,
    val jaSource: String,
    val isVulgar: Boolean,
    /** Pronunciation taken from the 【…】 part of [ja], or empty. */
    val pron: String,
) {
    val section: Int get() = (rank - 1) / SECTION_SIZE

    companion object {
        const val SECTION_SIZE = 100
    }
}
