package com.chengyi.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PortfolioVO(
        PublicAuthorVO user,
        LocalDateTime joinedAt,
        PortfolioStatsVO stats,
        List<PortfolioBadgeVO> badges,
        PageResult<WorkVO> works
) {
}
