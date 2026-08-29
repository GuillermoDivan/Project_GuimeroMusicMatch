package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageSendDto;
import com.c1632mjava.c1632mjava.Domain.Services.MessageService;
import com.c1632mjava.c1632mjava.Domain.Services.WebSocketService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WebSocketServiceImpl implements WebSocketService {
    private final MessageService messageService;

    @Override
    public MessageReadDto sendMessage(MessageSendDto message, Long chatId, String authorEmail) {
        return messageService.send(chatId, message, authorEmail);
    }

    @Override
    public MessageReadDto markDelivered(Long chatId, Long messageId, String userEmail) {
        return messageService.markDelivered(chatId, messageId, userEmail);
    }

    @Override
    public Page<MessageReadDto> getHistoryChat(Long chatId, Pageable pageable) {
        return messageService.findByChatId(chatId, pageable);
    }
}
