package com.chengyi.dto;

import java.time.LocalDateTime;

public record TagVO(Long id, String name, boolean enabled, Integer sort,
                    LocalDateTime createdAt, LocalDateTime updatedAt) {
}
