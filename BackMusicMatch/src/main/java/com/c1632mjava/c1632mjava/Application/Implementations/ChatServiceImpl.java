package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Domain.Dtos.Chat.ChatCreateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Chat.ChatReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.ChatMapper;
import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.UserMapper;
import com.c1632mjava.c1632mjava.Domain.Dtos.User.UserReadDto;
import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Repositories.ChatRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.MessageRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Domain.Services.ChatService;
import com.c1632mjava.c1632mjava.Domain.Services.UserService;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.*;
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
    private final UserService userService;
    private final UserMapper userMapper;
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
