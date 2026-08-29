package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageSendDto;
import com.c1632mjava.c1632mjava.Domain.Services.MessageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebSocketServiceImplTest {
    @Mock MessageService messageService;
    @InjectMocks WebSocketServiceImpl service;

    @Test
    void delegatesMessageOperationsToMessageService() {
        MessageSendDto send = new MessageSendDto("hello");
        MessageReadDto read = new MessageReadDto(1L, 2L, 3L, "hello", null, null, null, null);
        when(messageService.send(2L, send, "user@example.com")).thenReturn(read);
        when(messageService.markDelivered(2L, 1L, "user@example.com")).thenReturn(read);
        Page<MessageReadDto> history = new PageImpl<>(List.of(read));
        when(messageService.findByChatId(2L, PageRequest.of(0, 10))).thenReturn(history);

        assertEquals(read, service.sendMessage(send, 2L, "user@example.com"));
        assertEquals(read, service.markDelivered(2L, 1L, "user@example.com"));
        assertEquals(history, service.getHistoryChat(2L, PageRequest.of(0, 10)));
        verify(messageService).send(2L, send, "user@example.com");
        verify(messageService).markDelivered(2L, 1L, "user@example.com");
        verify(messageService).findByChatId(2L, PageRequest.of(0, 10));
    }
}
