package com.c1632mjava.c1632mjava.Domain.Services;

import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageSendDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface WebSocketService {
    MessageReadDto sendMessage(MessageSendDto message, Long chatId, String authorEmail);
    Page<MessageReadDto> getHistoryChat(Long chatId, Pageable pageable);
}
