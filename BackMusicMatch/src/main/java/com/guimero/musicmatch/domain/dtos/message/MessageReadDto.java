package com.guimero.musicmatch.domain.dtos.message;

import com.guimero.musicmatch.domain.entities.enums.MessageDeliveryStatus;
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
