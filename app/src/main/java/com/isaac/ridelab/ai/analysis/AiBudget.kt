package com.isaac.ridelab.ai.analysis

/**
 * Explicit user-selectable token and turn guardrails for both Lite and SQL Agent modes.
 */
enum class AiTokenTier(
    val maxTotalTokens: Long,
    val maxTurns: Int,
    val maxToolCalls: Int,
    val maxOutputTokens: Int,
    val maxSnapshotBytes: Int,
    val maxSqlResultChars: Int
) {
    ECONOMY(
        maxTotalTokens = 4_000L,
        maxTurns = 4,
        maxToolCalls = 4,
        maxOutputTokens = 1_024,
        maxSnapshotBytes = 3_200,
        maxSqlResultChars = 3_000
    ),
    BALANCED(
        maxTotalTokens = 12_000L,
        maxTurns = 6,
        maxToolCalls = 8,
        maxOutputTokens = 2_048,
        maxSnapshotBytes = 6_000,
        maxSqlResultChars = 5_000
    ),
    DEEP(
        maxTotalTokens = 32_000L,
        maxTurns = 10,
        maxToolCalls = 14,
        maxOutputTokens = 3_072,
        maxSnapshotBytes = 9_000,
        maxSqlResultChars = 8_000
    )
}
