package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Domain.Dtos.Chat.ChatReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.ChatMapper;
import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.UserMapper;
import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Repositories.ChatRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.MessageRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Domain.Services.UserService;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.ChatNotFoundException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.ChatNotNullException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatServiceImplTest {
    @Mock ChatMapper chatMapper;
    @Mock ChatRepository chatRepository;
    @Mock UserService userService;
    @Mock UserMapper userMapper;
    @Mock UserRepository userRepository;
    @Mock MessageRepository messageRepository;
    @InjectMocks ChatServiceImpl service;

    @Test
    void createInitializesActiveChatAndUsers() {
        User sender = user(1L);
        User receiver = user(2L);
        Chat mapped = new Chat();
        when(chatMapper.convertCreateToChat(any())).thenReturn(mapped);
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.of(receiver));
        when(chatRepository.save(mapped)).thenReturn(mapped);

        Chat result = service.create(new com.c1632mjava.c1632mjava.Domain.Dtos.Chat.ChatCreateDto(
                null, null, 1L, 2L));

        assertEquals(mapped, result);
        assertEquals(sender, mapped.getSender());
        assertEquals(receiver, mapped.getReceiver());
        assertEquals(true, mapped.getActive());
        assertEquals(true, mapped.getPreviousMessages().isEmpty());
    }

    @Test
    void createRejectsNullOrMissingUsers() {
        assertThrows(ChatNotNullException.class, () -> service.create(null));
        when(chatMapper.convertCreateToChat(any())).thenReturn(new Chat());
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> service.create(
                new com.c1632mjava.c1632mjava.Domain.Dtos.Chat.ChatCreateDto(null, null, 1L, 2L)));
        verify(chatRepository, never()).save(any());
    }

    @Test
    void findByIdRequiresPositiveActiveChat() {
        Chat chat = chat(4L, true);
        ChatReadDto expected = new ChatReadDto(4L, null, null, null, null, null, null, 0L);
        when(chatRepository.findById(4L)).thenReturn(Optional.of(chat));
        when(chatMapper.convertChatToRead(chat)).thenReturn(expected);

        assertEquals(expected, service.findById(4L));
        assertThrows(ChatNotFoundException.class, () -> service.findById(5L));
        when(chatRepository.findById(6L)).thenReturn(Optional.of(chat(6L, false)));
        assertThrows(ChatNotFoundException.class, () -> service.findById(6L));
        assertThrows(RuntimeException.class, () -> service.findById(0L));
    }

    @Test
    void findAllByUserIdAddsUnreadMessageCount() {
        User user = user(1L);
        Chat chat = chat(4L, true);
        ChatReadDto mapped = new ChatReadDto(4L, "hello", null, null, null, null, null, 0L);
        ChatReadDto expected = new ChatReadDto(4L, "hello", null, null, null, null, null, 3L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(chatRepository.findAllActiveByUser(user, user, PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(chat)));
        when(chatMapper.convertChatToRead(chat)).thenReturn(mapped);
        when(messageRepository.countByChatAndAuthorNotAndReadAtIsNull(chat, user)).thenReturn(3L);

        assertEquals(List.of(expected), service.findAllByUserId(1L, PageRequest.of(0, 10)).getContent());
        assertThrows(UserNotFoundException.class,
                () -> service.findAllByUserId(2L, PageRequest.of(0, 10)));
    }

    private Chat chat(Long id, boolean active) {
        Chat chat = new Chat();
        chat.setChatId(id);
        chat.setActive(active);
        chat.setPreviousMessages(new ArrayList<>());
        return chat;
    }

    private User user(Long id) {
        return User.builder().userId(id).email(id + "@example.com").build();
    }
}
