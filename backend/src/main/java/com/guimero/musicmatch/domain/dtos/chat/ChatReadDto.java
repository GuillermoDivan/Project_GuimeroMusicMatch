package com.guimero.musicmatch.domain.dtos.chat;

import com.guimero.musicmatch.domain.dtos.user.UserReadDto;

import java.time.LocalDateTime;
import java.util.ArrayList;

public record ChatReadDto(
    Long chatId,
    String lastMessage,
    LocalDateTime date,
    ArrayList<String> previousMessages,
    UserReadDto sender,
    UserReadDto receiver,
    Long matchId,
    long unreadCount
) {
}
