package com.guimero.musicmatch.domain.services;

import com.guimero.musicmatch.domain.dtos.message.MessageReadDto;
import com.guimero.musicmatch.domain.dtos.message.MessageSendDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MessageService {
    MessageReadDto send(Long chatId, MessageSendDto dto, String authorEmail);
    Page<MessageReadDto> findByChatId(Long chatId, Pageable pageable);
    MessageReadDto markDelivered(Long chatId, Long messageId, String userEmail);
    void markRead(Long chatId, String userEmail);
    Page<MessageReadDto> findByChatIdForAudit(Long chatId, Pageable pageable);
}
