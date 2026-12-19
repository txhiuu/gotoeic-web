package com.nhom5.toeicbackend.dto;

import java.util.List;

/**
 * Response tổng hợp cho GET /api/stats/me.
 */
public record StudentStatsDto(
        String period,
        String timezone,
        StudentOverviewStatsDto overview,
        SkillStatsDto listening,
        SkillStatsDto reading,
        SpeakingWritingStatsDto speakingWriting,
        List<PartStatsDto> parts,
        PartStatsDto weakestPart,
        String weakestPartNote,
        List<TrendPointDto> trends,
        List<StudentRecentAttemptDto> recentAttempts
) {}
