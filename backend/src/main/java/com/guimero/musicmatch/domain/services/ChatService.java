package com.guimero.musicmatch.domain.services;

import com.guimero.musicmatch.domain.dtos.chat.ChatCreateDto;
import com.guimero.musicmatch.domain.dtos.chat.ChatReadDto;
import com.guimero.musicmatch.domain.entities.Chat;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ChatService {
    Chat create(ChatCreateDto dto);
    ChatReadDto findById(Long id);
    Page<ChatReadDto> findAllByUserId(Long userId, Pageable paging);
}