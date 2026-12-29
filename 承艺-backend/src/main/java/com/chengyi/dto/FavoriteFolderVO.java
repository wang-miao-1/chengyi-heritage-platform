package com.chengyi.dto;

import java.time.LocalDateTime;

public record FavoriteFolderVO(Long id, String name, LocalDateTime createdAt) {
}
