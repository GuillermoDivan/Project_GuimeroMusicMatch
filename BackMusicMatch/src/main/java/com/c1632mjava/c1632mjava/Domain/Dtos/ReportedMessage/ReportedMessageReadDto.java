package com.c1632mjava.c1632mjava.Domain.Dtos.ReportedMessage;

import com.c1632mjava.c1632mjava.Domain.Dtos.Chat.ChatReadDto;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.ModerationStatus;

import java.time.LocalDateTime;

public record ReportedMessageReadDto(
        Long reportedMessageId,
        LocalDateTime date,
        String reason,
        Boolean reviewed,
        ChatReadDto chat,
        Long messageId,
        Long reporterId,
        String messageContent,
        ModerationStatus status) {
}
