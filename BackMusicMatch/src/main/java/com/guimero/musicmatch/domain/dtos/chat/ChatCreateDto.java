package com.guimero.musicmatch.domain.dtos.chat;

import java.util.ArrayList;

public record ChatCreateDto(
        String lastMessage,
        ArrayList<String> previousMessages,
        Long senderId,
        Long receiverId
) {
}
