package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.domain.dtos.chat.ChatCreateDto;
import com.guimero.musicmatch.domain.dtos.chat.ChatReadDto;
import com.guimero.musicmatch.domain.dtos.mappers.ChatMapper;
import com.guimero.musicmatch.domain.dtos.user.UserReadDto;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import com.guimero.musicmatch.domain.repositories.MessageRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.ChatService;
import com.guimero.musicmatch.infrastructure.errors.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {
    private final ChatMapper chatMapper;
    private final ChatRepository chatRepository;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;

    @Transactional
    @Override
    public Chat create(ChatCreateDto dto) {
        if(dto == null){
            throw new ChatNotNullException();
        }

        Chat chat = this.chatMapper.convertCreateToChat(dto);
        if (chat.getPreviousMessages() == null) {
            chat.setPreviousMessages(new ArrayList<>());
        }
        chat.setDate(LocalDateTime.now());
        chat.setActive(Boolean.TRUE);

        User sender = userRepository.findById(dto.senderId())
                .orElseThrow(() -> new UserNotFoundException(dto.senderId()));
        chat.setSender(sender);

        User receiver = userRepository.findById(dto.receiverId())
                .orElseThrow(() -> new UserNotFoundException(dto.receiverId()));

        chat.setReceiver(receiver);

        return this.chatRepository.save(chat);
    }

    @Transactional(readOnly = true)
    @Override
    public ChatReadDto findById(Long id) {
        this.validId(id, "chat");

        Optional<Chat> optionalChat = this.chatRepository.findById(id);

        if(optionalChat.isEmpty()){
            throw new ChatNotFoundException(id);
        }

        if(optionalChat.get().getActive().equals(Boolean.FALSE)){
            throw new ChatNotFoundException(id);
        }

        return this.chatMapper.convertChatToRead(optionalChat.get());
    }

    @Transactional(readOnly = true)
    @Override
    public Page<ChatReadDto> findAllByUserId(Long userId, Pageable paging) {
        this.validId(userId, "usuario");

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        Page<Chat> chats = this.chatRepository.findAllActiveByUser(user, user, paging);

        return chats.map(chat -> {
            ChatReadDto dto = this.chatMapper.convertChatToRead(chat);
            return new ChatReadDto(dto.chatId(), dto.lastMessage(), dto.date(), dto.previousMessages(),
                    dto.sender(), dto.receiver(), dto.matchId(),
                    messageRepository.countByChatAndAuthorNotAndReadAtIsNull(chat, user));
        });
    }

    private void validId(Long id, String subject){
        if(id == null){
            throw new IdNotNullException(subject);
        }

        if(id < 1){
            throw new IdLessThanOneException(subject);
        }
    }
}
