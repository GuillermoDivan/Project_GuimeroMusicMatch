package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.domain.dtos.message.MessageReadDto;
import com.guimero.musicmatch.domain.dtos.message.MessageSendDto;
import com.guimero.musicmatch.domain.services.MessageService;
import com.guimero.musicmatch.domain.services.WebSocketService;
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
