package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Application.Services.MessageRateLimiter;
import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageSendDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.MessageMapper;
import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.Message;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Repositories.ChatRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.MessageRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.ChatNotFoundException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MessageServiceImplTest {
    @Mock ChatRepository chatRepository;
    @Mock MessageRepository messageRepository;
    @Mock UserRepository userRepository;
    @Mock MessageMapper messageMapper;
    @Mock MessageRateLimiter messageRateLimiter;
    @InjectMocks MessageServiceImpl service;

    @Test
    void sendTrimsContentPersistsSentMessageAndUpdatesChatPreview() {
        User author = user(1L, "author@example.com");
        Chat chat = chat(4L, author, user(2L, "other@example.com"));
        MessageReadDto expected = new MessageReadDto(8L, 4L, 1L, "hello", null, null, null, null);
        when(chatRepository.findById(4L)).thenReturn(Optional.of(chat));
        when(userRepository.findByEmailIgnoreCase("author@example.com")).thenReturn(Optional.of(author));
        when(messageRepository.save(any(Message.class))).thenAnswer(invocation -> {
            Message saved = invocation.getArgument(0);
            saved.setMessageId(8L);
            return saved;
        });
        when(messageMapper.convertMessageToRead(any(Message.class))).thenReturn(expected);

        assertEquals(expected, service.send(4L, new MessageSendDto("  hello  "), "author@example.com"));

        ArgumentCaptor<Message> messageCaptor = ArgumentCaptor.forClass(Message.class);
        verify(messageRepository).save(messageCaptor.capture());
        assertEquals("hello", messageCaptor.getValue().getContent());
        assertEquals(author, messageCaptor.getValue().getAuthor());
        assertEquals("hello", chat.getLastMessage());
        verify(chatRepository).save(chat);
        verify(messageRateLimiter).check("author@example.com", 4L);
    }

    @Test
    void sendRejectsInactiveChatBeforeWritingMessage() {
        Chat chat = chat(4L, user(1L, "author@example.com"), user(2L, "other@example.com"));
        chat.setActive(false);
        when(chatRepository.findById(4L)).thenReturn(Optional.of(chat));

        assertThrows(ChatNotFoundException.class,
                () -> service.send(4L, new MessageSendDto("hello"), "author@example.com"));

        verify(messageRepository, never()).save(any());
        verify(messageRateLimiter, never()).check(any(), any());
    }

    @Test
    void sendRejectsNonParticipant() {
        Chat chat = chat(4L, user(1L, "author@example.com"), user(2L, "other@example.com"));
        when(chatRepository.findById(4L)).thenReturn(Optional.of(chat));
        User outsider = user(3L, "outsider@example.com");
        when(userRepository.findByEmailIgnoreCase("outsider@example.com")).thenReturn(Optional.of(outsider));

        assertThrows(ChatNotFoundException.class,
                () -> service.send(4L, new MessageSendDto("hello"), "outsider@example.com"));

        verify(messageRepository, never()).save(any());
        verify(messageRateLimiter, never()).check(any(), any());
    }

    @Test
    void sendRejectsBlankAndOversizedContent() {
        assertThrows(IllegalArgumentException.class,
                () -> service.send(4L, new MessageSendDto("   "), "author@example.com"));
        assertThrows(IllegalArgumentException.class,
                () -> service.send(4L, new MessageSendDto("x".repeat(2001)), "author@example.com"));

        verify(chatRepository, never()).findById(any());
    }

    @Test
    void findHistoryReturnsNewestPageInChronologicalDisplayOrder() {
        Chat chat = chat(4L, user(1L, "author@example.com"), user(2L, "other@example.com"));
        Message first = message(1L, chat, "first");
        Message second = message(2L, chat, "second");
        MessageReadDto firstDto = new MessageReadDto(1L, 4L, 1L, "first", null, null, null, null);
        MessageReadDto secondDto = new MessageReadDto(2L, 4L, 1L, "second", null, null, null, null);
        PageRequest pageRequest = PageRequest.of(0, 2);
        when(chatRepository.findById(4L)).thenReturn(Optional.of(chat));
        when(messageRepository.findByChat_ChatId(any(), any()))
                .thenReturn(new PageImpl<>(java.util.List.of(second, first), pageRequest, 2));
        when(messageMapper.convertMessageToRead(first)).thenReturn(firstDto);
        when(messageMapper.convertMessageToRead(second)).thenReturn(secondDto);

        Page<MessageReadDto> result = service.findByChatId(4L, pageRequest);

        assertEquals(java.util.List.of(firstDto, secondDto), result.getContent());
    }

    @Test
    void markDeliveredUpdatesSentMessageAndLeavesAlreadyDeliveredMessageUnchanged() {
        User reader = user(1L, "reader@example.com");
        Chat chat = chat(4L, reader, user(2L, "other@example.com"));
        Message message = message(8L, chat, "hello");
        message.setDeliveryStatus(com.c1632mjava.c1632mjava.Domain.Entities.Enums.MessageDeliveryStatus.SENT);
        MessageReadDto expected = new MessageReadDto(8L, 4L, 1L, "hello", null,
                com.c1632mjava.c1632mjava.Domain.Entities.Enums.MessageDeliveryStatus.DELIVERED, null, null);
        when(chatRepository.findById(4L)).thenReturn(Optional.of(chat));
        when(userRepository.findByEmailIgnoreCase("reader@example.com")).thenReturn(Optional.of(reader));
        when(messageRepository.findById(8L)).thenReturn(Optional.of(message));
        when(messageMapper.convertMessageToRead(message)).thenReturn(expected);

        assertEquals(expected, service.markDelivered(4L, 8L, "reader@example.com"));
        assertEquals(com.c1632mjava.c1632mjava.Domain.Entities.Enums.MessageDeliveryStatus.DELIVERED,
                message.getDeliveryStatus());
        verify(messageRepository).save(message);

        message.setDeliveryStatus(com.c1632mjava.c1632mjava.Domain.Entities.Enums.MessageDeliveryStatus.DELIVERED);
        service.markDelivered(4L, 8L, "reader@example.com");
        verify(messageRepository, org.mockito.Mockito.times(1)).save(message);
    }

    @Test
    void markDeliveredRejectsMissingUserAndMessageFromAnotherChat() {
        Chat chat = chat(4L, user(1L, "reader@example.com"), user(2L, "other@example.com"));
        when(chatRepository.findById(4L)).thenReturn(Optional.of(chat));
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());
        assertThrows(UserNotFoundException.class, () -> service.markDelivered(4L, 8L, "missing@example.com"));

        User reader = chat.getSender();
        Message message = message(8L, chat(5L, reader, user(3L, "third@example.com")), "hello");
        when(userRepository.findByEmailIgnoreCase("reader@example.com")).thenReturn(Optional.of(reader));
        when(messageRepository.findById(8L)).thenReturn(Optional.of(message));
        assertThrows(ChatNotFoundException.class, () -> service.markDelivered(4L, 8L, "reader@example.com"));
    }

    @Test
    void markReadMarksUnreadMessagesFromOtherAuthors() {
        User reader = user(1L, "reader@example.com");
        Chat chat = chat(4L, reader, user(2L, "other@example.com"));
        Message message = message(8L, chat, "hello");
        when(chatRepository.findById(4L)).thenReturn(Optional.of(chat));
        when(userRepository.findByEmailIgnoreCase("reader@example.com")).thenReturn(Optional.of(reader));
        when(messageRepository.findByChatAndAuthorNotAndReadAtIsNull(chat, reader))
                .thenReturn(java.util.List.of(message));

        service.markRead(4L, "reader@example.com");

        assertEquals(com.c1632mjava.c1632mjava.Domain.Entities.Enums.MessageDeliveryStatus.READ,
                message.getDeliveryStatus());
        org.junit.jupiter.api.Assertions.assertNotNull(message.getReadAt());
    }

    @Test
    void auditHistoryRequiresExistingChatButDoesNotRequireParticipation() {
        Chat chat = chat(4L, user(1L, "one@example.com"), user(2L, "two@example.com"));
        Message message = message(8L, chat, "hello");
        PageRequest pageRequest = PageRequest.of(0, 10);
        MessageReadDto dto = new MessageReadDto(8L, 4L, 1L, "hello", null, null, null, null);
        when(chatRepository.findById(4L)).thenReturn(Optional.of(chat));
        when(messageRepository.findByChat_ChatId(any(), any()))
                .thenReturn(new PageImpl<>(java.util.List.of(message), pageRequest, 1));
        when(messageMapper.convertMessageToRead(message)).thenReturn(dto);

        assertEquals(java.util.List.of(dto), service.findByChatIdForAudit(4L, pageRequest).getContent());
        when(chatRepository.findById(5L)).thenReturn(Optional.empty());
        assertThrows(ChatNotFoundException.class, () -> service.findByChatIdForAudit(5L, pageRequest));
    }

    private Chat chat(Long id, User sender, User receiver) {
        Chat chat = new Chat();
        chat.setChatId(id);
        chat.setActive(true);
        chat.setSender(sender);
        chat.setReceiver(receiver);
        return chat;
    }

    private User user(Long id, String email) {
        return User.builder().userId(id).email(email).build();
    }

    private Message message(Long id, Chat chat, String content) {
        Message message = new Message();
        message.setMessageId(id);
        message.setChat(chat);
        message.setAuthor(chat.getSender());
        message.setContent(content);
        return message;
    }
}
