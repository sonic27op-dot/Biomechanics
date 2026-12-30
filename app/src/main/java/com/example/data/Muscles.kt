package com.example.data

const val EXPECTED_MUSCLE_COUNT = 66

val ALL_MUSCLES: List<MuscleDef> = PROXIMAL_MUSCLES + DISTAL_MUSCLES

val MUSCLE_BY_ID: Map<String, MuscleDef> = ALL_MUSCLES.associateBy { it.id }

fun computeMuscleAudit(): AuditResult {
    val counts = ALL_MUSCLES.groupingBy { it.id }.eachCount()
    val dupes = counts.filterValues { it > 1 }.keys.toList()
    val uniqueCount = counts.size
    val grouped = MuscleRegion.entries.associateWith { region ->
        ALL_MUSCLES.filter { it.region == region }
    }
    return AuditResult(
        totalCount = ALL_MUSCLES.size,
        uniqueCount = uniqueCount,
        expectedCount = EXPECTED_MUSCLE_COUNT,
        missingCount = (EXPECTED_MUSCLE_COUNT - uniqueCount).coerceAtLeast(0),
        duplicateIds = dupes,
        byRegion = grouped
    )
}
