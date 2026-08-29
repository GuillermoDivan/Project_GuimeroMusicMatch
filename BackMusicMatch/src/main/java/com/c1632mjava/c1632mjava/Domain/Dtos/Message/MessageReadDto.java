package com.c1632mjava.c1632mjava.Domain.Dtos.Message;

import com.c1632mjava.c1632mjava.Domain.Entities.Enums.MessageDeliveryStatus;
import java.time.LocalDateTime;

public record MessageReadDto(
        Long messageId,
        Long chatId,
        Long authorId,
        String content,
        LocalDateTime createdAt,
        MessageDeliveryStatus deliveryStatus,
        LocalDateTime deliveredAt,
        LocalDateTime readAt) {
}
