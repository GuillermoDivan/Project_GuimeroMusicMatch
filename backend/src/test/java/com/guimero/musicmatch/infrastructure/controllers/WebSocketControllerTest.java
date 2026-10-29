package com.guimero.musicmatch.infrastructure.controllers;

import com.guimero.musicmatch.domain.dtos.message.MessageHistoryRequest;
import com.guimero.musicmatch.domain.dtos.message.MessageReadDto;
import com.guimero.musicmatch.domain.dtos.message.MessageSendDto;
import com.guimero.musicmatch.domain.services.MessageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebSocketControllerTest {
    @Mock MessageService messages;
    @Mock SimpMessagingTemplate template;
    @InjectMocks WebSocketController controller;

    @Test
    void sendsAndReceiptsPreserveAuthorAndTopic() {
        var send = new MessageSendDto("Hola ' ; -- <script>texto</script>");
        var read = new MessageReadDto(1L, 2L, 3L, send.content(), null, null, null, null);
        when(messages.send(2L, send, "member@example.com")).thenReturn(read);
        when(messages.markDelivered(2L, 1L, "member@example.com")).thenReturn(read);
        controller.sendMessage(2L, send, () -> "member@example.com");
        controller.markDelivered(2L, 1L, () -> "member@example.com");
        verify(template, times(2)).convertAndSend("/topic/chat/2", read);
        verify(messages).send(2L, send, "member@example.com");
        verify(messages).markDelivered(2L, 1L, "member@example.com");
    }

    @Test
    void historyPreservesPageClampsAndPrivateQueue() {
        var headers = SimpMessageHeaderAccessor.create();
        headers.setUser(() -> "member@example.com");
        Page<MessageReadDto> page = new PageImpl<>(List.of());
        for (var request : new MessageHistoryRequest[]{null, new MessageHistoryRequest(null, null),
                new MessageHistoryRequest(-1, 1000), new MessageHistoryRequest(2, 0)}) {
            var paging = request == null || request.page() == null ? PageRequest.of(0, 30)
                    : PageRequest.of(Math.max(0, request.page()), Math.max(1, Math.min(100, request.size())));
            when(messages.findByChatId(2L, paging)).thenReturn(page);
            controller.getChatHistory(2L, request, headers);
            verify(messages, atLeastOnce()).findByChatId(2L, paging);
        }
        verify(template, times(4)).convertAndSendToUser("member@example.com", "/queue/history", page);
        headers.setUser(null);
        controller.getChatHistory(2L, null, headers);
        verifyNoMoreInteractions(template);
    }

    @Test
    void serviceRejectionIsNotBroadcastOrHidden() {
        var send = new MessageSendDto("hola");
        doThrow(new IllegalArgumentException("denied")).when(messages).send(2L, send, "outsider");
        assertThrows(IllegalArgumentException.class, () -> controller.sendMessage(2L, send, () -> "outsider"));
        verifyNoInteractions(template);
    }
}
