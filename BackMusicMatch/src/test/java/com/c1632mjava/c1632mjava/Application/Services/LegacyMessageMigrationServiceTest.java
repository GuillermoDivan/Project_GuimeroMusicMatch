package com.c1632mjava.c1632mjava.Application.Services;

import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.Message;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.MessageDeliveryStatus;
import com.c1632mjava.c1632mjava.Domain.Repositories.ChatRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.MessageRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LegacyMessageMigrationServiceTest {
    @Mock ChatRepository chatRepository;
    @Mock MessageRepository messageRepository;
    @InjectMocks LegacyMessageMigrationService service;

    @Test
    void migratesNonBlankLegacyMessagesInStableOrderAndClearsLegacyStorage() {
        User sender = User.builder().userId(1L).email("sender@example.com").build();
        Chat chat = new Chat();
        chat.setChatId(4L);
        chat.setSender(sender);
        chat.setDate(LocalDateTime.of(2025, 1, 1, 12, 0));
        chat.setPreviousMessages(new ArrayList<>(Arrays.asList("first", " ", null, "last")));
        when(chatRepository.findAll()).thenReturn(List.of(chat));
        when(messageRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.migrate();

        ArgumentCaptor<List<Message>> messagesCaptor = ArgumentCaptor.forClass(List.class);
        verify(messageRepository).saveAll(messagesCaptor.capture());
        List<Message> migrated = messagesCaptor.getValue();
        assertEquals(2, migrated.size());
        assertEquals("first", migrated.get(0).getContent());
        assertEquals("last", migrated.get(1).getContent());
        assertEquals(sender, migrated.get(0).getAuthor());
        assertEquals(MessageDeliveryStatus.SENT, migrated.get(1).getDeliveryStatus());
        assertTrue(chat.getPreviousMessages().isEmpty());
        verify(chatRepository).save(chat);
    }

    @Test
    void skipsChatsWithoutMigratableHistory() {
        Chat noHistory = new Chat();
        noHistory.setPreviousMessages(new ArrayList<>());
        Chat noSender = new Chat();
        noSender.setPreviousMessages(new ArrayList<>(List.of("legacy")));
        when(chatRepository.findAll()).thenReturn(List.of(noHistory, noSender));

        service.migrate();

        verify(messageRepository, org.mockito.Mockito.never()).saveAll(any());
        verify(chatRepository, org.mockito.Mockito.never()).save(any());
    }
}
