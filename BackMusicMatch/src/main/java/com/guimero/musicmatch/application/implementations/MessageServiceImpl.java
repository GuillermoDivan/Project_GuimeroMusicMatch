package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.domain.dtos.mappers.MessageMapper;
import com.guimero.musicmatch.domain.dtos.message.MessageReadDto;
import com.guimero.musicmatch.domain.dtos.message.MessageSendDto;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.Message;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.enums.MessageDeliveryStatus;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import com.guimero.musicmatch.domain.repositories.MessageRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.MessageService;
import com.guimero.musicmatch.application.services.MessageRateLimiter;
import com.guimero.musicmatch.infrastructure.errors.ChatNotFoundException;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {
    private final ChatRepository chatRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final MessageMapper messageMapper;
    private final MessageRateLimiter messageRateLimiter;

    @Transactional
    @Override
    public MessageReadDto send(Long chatId, MessageSendDto dto, String authorEmail) {
        if (dto == null || dto.content() == null || dto.content().isBlank()) {
            throw new IllegalArgumentException("El mensaje no puede estar vacío.");
        }
        if (dto.content().length() > 2000) {
            throw new IllegalArgumentException("El mensaje no puede superar los 2000 caracteres.");
        }
        Chat chat = activeChat(chatId);
        User author = userRepository.findByEmailIgnoreCase(authorEmail)
                .orElseThrow(() -> new UserNotFoundException(authorEmail));

        if (!isParticipant(chat, author)) {
            throw new ChatNotFoundException(chatId);
        }

        messageRateLimiter.check(authorEmail, chatId);

        Message message = new Message();
        message.setChat(chat);
        message.setAuthor(author);
        message.setContent(dto.content().trim());
        message.setCreatedAt(LocalDateTime.now());
        message.setDeliveryStatus(MessageDeliveryStatus.SENT);
        message = messageRepository.save(message);

        chat.setLastMessage(message.getContent());
        chat.setDate(message.getCreatedAt());
        chatRepository.save(chat);
        return messageMapper.convertMessageToRead(message);
    }

    @Transactional(readOnly = true)
    @Override
    public Page<MessageReadDto> findByChatId(Long chatId, Pageable pageable) {
        activeChat(chatId);

        return findMessages(chatId, pageable);
    }

    @Transactional
    @Override
    public MessageReadDto markDelivered(Long chatId, Long messageId, String userEmail) {
        Chat chat = activeChat(chatId);
        User user = userRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new UserNotFoundException(userEmail));
        if (!isParticipant(chat, user)) {
            throw new ChatNotFoundException(chatId);
        }

        Message message = messageRepository.findById(messageId)
                .filter(current -> current.getChat().getChatId().equals(chatId))
                .orElseThrow(() -> new ChatNotFoundException(chatId));
        if (message.getDeliveryStatus() == null || message.getDeliveryStatus() == MessageDeliveryStatus.SENT) {
            message.setDeliveryStatus(MessageDeliveryStatus.DELIVERED);
            message.setDeliveredAt(LocalDateTime.now());
            messageRepository.save(message);
        }
        return messageMapper.convertMessageToRead(message);
    }

    @Transactional
    @Override
    public void markRead(Long chatId, String userEmail) {
        Chat chat = activeChat(chatId);
        User reader = userRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new UserNotFoundException(userEmail));
        if (!isParticipant(chat, reader)) {
            throw new ChatNotFoundException(chatId);
        }

        LocalDateTime readAt = LocalDateTime.now();
        for (Message message : messageRepository.findByChatAndAuthorNotAndReadAtIsNull(chat, reader)) {
            message.setReadAt(readAt);
            message.setDeliveryStatus(MessageDeliveryStatus.READ);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Page<MessageReadDto> findByChatIdForAudit(Long chatId, Pageable pageable) {
        chatRepository.findById(chatId).orElseThrow(() -> new ChatNotFoundException(chatId));
        return findMessages(chatId, pageable);
    }

    private Page<MessageReadDto> findMessages(Long chatId, Pageable pageable) {

        Page<Message> messages = messageRepository.findByChat_ChatId(chatId, withNewestFirst(pageable));
        List<MessageReadDto> chronologicalContent = new ArrayList<>(
                messages.map(messageMapper::convertMessageToRead).getContent());
        Collections.reverse(chronologicalContent);
        return new PageImpl<>(chronologicalContent, messages.getPageable(), messages.getTotalElements());
    }

    private Chat activeChat(Long chatId) {
        return chatRepository.findById(chatId)
                .filter(chat -> Boolean.TRUE.equals(chat.getActive()))
                .orElseThrow(() -> new ChatNotFoundException(chatId));
    }

    private boolean isParticipant(Chat chat, User user) {
        return chat.getSender().getUserId().equals(user.getUserId())
                || chat.getReceiver().getUserId().equals(user.getUserId());
    }

    private Pageable withNewestFirst(Pageable pageable) {
        Sort sort = Sort.by(Sort.Direction.DESC, "createdAt")
                .and(Sort.by(Sort.Direction.DESC, "messageId"));
        return org.springframework.data.domain.PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}
