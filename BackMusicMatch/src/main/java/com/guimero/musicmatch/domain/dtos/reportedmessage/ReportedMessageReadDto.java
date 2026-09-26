package com.guimero.musicmatch.domain.dtos.reportedmessage;

import com.guimero.musicmatch.domain.dtos.chat.ChatReadDto;
import com.guimero.musicmatch.domain.entities.enums.ModerationStatus;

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
