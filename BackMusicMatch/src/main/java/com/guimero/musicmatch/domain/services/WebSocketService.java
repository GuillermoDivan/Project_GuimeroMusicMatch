package com.guimero.musicmatch.domain.services;

import com.guimero.musicmatch.domain.dtos.message.MessageReadDto;
import com.guimero.musicmatch.domain.dtos.message.MessageSendDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface WebSocketService {
    MessageReadDto sendMessage(MessageSendDto message, Long chatId, String authorEmail);
    MessageReadDto markDelivered(Long chatId, Long messageId, String userEmail);
    Page<MessageReadDto> getHistoryChat(Long chatId, Pageable pageable);
}
