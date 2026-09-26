package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.domain.dtos.chat.ChatReadDto;
import com.guimero.musicmatch.domain.dtos.mappers.ChatMapper;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import com.guimero.musicmatch.domain.repositories.MessageRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.infrastructure.errors.ChatNotFoundException;
import com.guimero.musicmatch.infrastructure.errors.ChatNotNullException;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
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

        Chat result = service.create(new com.guimero.musicmatch.domain.dtos.chat.ChatCreateDto(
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
                new com.guimero.musicmatch.domain.dtos.chat.ChatCreateDto(null, null, 1L, 2L)));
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
