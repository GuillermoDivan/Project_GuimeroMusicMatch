package com.c1632mjava.c1632mjava.Domain.Dtos.Message;

import java.time.LocalDateTime;

public record MessageReadDto(
        Long messageId,
        Long chatId,
        Long authorId,
        String content,
        LocalDateTime createdAt) {
}
