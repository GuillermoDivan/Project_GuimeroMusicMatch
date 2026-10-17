package com.guimero.musicmatch.domain.dtos.match;

import com.guimero.musicmatch.domain.dtos.chat.ChatReadDto;
import com.guimero.musicmatch.domain.dtos.user.UserReadDto;

import java.time.LocalDateTime;

public record MatchReadDto(
    Long matchId,
    Float compatibilityPercentage,
    LocalDateTime dateOfMatch,
    UserReadDto user1,
    UserReadDto user2,
    ChatReadDto chat
) {
}
