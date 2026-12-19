package com.nhom5.toeicbackend.dto;

import java.util.List;

/**
 * Response tổng hợp cho GET /api/leaderboard.
 */
public record LeaderboardResponseDto(
        int limit,
        int totalRankedStudents,
        String rankingPolicy,
        String rankingDescription,
        List<String> tieBreakerRules,
        List<LeaderboardEntryDto> entries
) {}
