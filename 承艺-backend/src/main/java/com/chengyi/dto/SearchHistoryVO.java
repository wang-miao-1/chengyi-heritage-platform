package com.chengyi.dto;

import java.time.LocalDateTime;

public record SearchHistoryVO(Long id, String keyword, LocalDateTime lastSearchedAt) {
}
