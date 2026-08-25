package com.c1632mjava.c1632mjava.Domain.Services;

import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageSendDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MessageService {
    MessageReadDto send(Long chatId, MessageSendDto dto, String authorEmail);
    Page<MessageReadDto> findByChatId(Long chatId, Pageable pageable);
}
