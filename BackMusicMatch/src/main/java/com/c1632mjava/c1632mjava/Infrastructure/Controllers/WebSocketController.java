package com.c1632mjava.c1632mjava.Infrastructure.Controllers;

import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageHistoryRequest;
import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Message.MessageSendDto;
import com.c1632mjava.c1632mjava.Domain.Services.WebSocketService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequiredArgsConstructor
public class WebSocketController {
    private final WebSocketService webSocketService;
    private final SimpMessagingTemplate messagingTemplate;

    @MessageMapping("/send/{chatId}")
    public void sendMessage(@DestinationVariable Long chatId,
                            @Payload MessageSendDto message,
                            Principal principal) {
        MessageReadDto sentMessage = webSocketService.sendMessage(message, chatId, principal.getName());
        this.messagingTemplate.convertAndSend("/topic/chat/" + chatId, sentMessage);
    }

    @MessageMapping("/delivered/{chatId}/{messageId}")
    public void markDelivered(@DestinationVariable Long chatId,
                              @DestinationVariable Long messageId,
                              Principal principal) {
        MessageReadDto deliveredMessage = webSocketService.markDelivered(chatId, messageId, principal.getName());
        this.messagingTemplate.convertAndSend("/topic/chat/" + chatId, deliveredMessage);
    }

    @MessageMapping("/history/{chatId}")
    public void getChatHistory(@DestinationVariable Long chatId,
                               @Payload(required = false) MessageHistoryRequest request,
                               SimpMessageHeaderAccessor headerAccessor) {
        int page = request == null || request.page() == null ? 0 : Math.max(request.page(), 0);
        int size = request == null || request.size() == null ? 30 : Math.max(1, Math.min(request.size(), 100));
        Page<MessageReadDto> history = webSocketService.getHistoryChat(chatId, PageRequest.of(page, size));
        Principal principal = headerAccessor.getUser();
        if (principal != null) {
            messagingTemplate.convertAndSendToUser(principal.getName(), "/queue/history", history);
        }
    }
}
