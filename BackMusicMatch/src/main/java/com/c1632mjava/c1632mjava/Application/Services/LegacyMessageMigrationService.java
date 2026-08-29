package com.c1632mjava.c1632mjava.Application.Services;

import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.Message;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.MessageDeliveryStatus;
import com.c1632mjava.c1632mjava.Domain.Repositories.ChatRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.MessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class LegacyMessageMigrationService {
    private final ChatRepository chatRepository;
    private final MessageRepository messageRepository;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void migrate() {
        for (Chat chat : chatRepository.findAll()) {
            if (chat.getPreviousMessages() == null || chat.getPreviousMessages().isEmpty() || chat.getSender() == null) {
                continue;
            }

            LocalDateTime baseDate = chat.getDate() == null ? LocalDateTime.now() : chat.getDate();
            ArrayList<Message> migrated = new ArrayList<>();
            for (int index = 0; index < chat.getPreviousMessages().size(); index++) {
                String content = chat.getPreviousMessages().get(index);
                if (content == null || content.isBlank()) {
                    continue;
                }
                Message message = new Message();
                message.setChat(chat);
                message.setAuthor(chat.getSender());
                message.setContent(content);
                message.setCreatedAt(baseDate.plusNanos(index));
                message.setDeliveryStatus(MessageDeliveryStatus.SENT);
                migrated.add(message);
            }
            messageRepository.saveAll(migrated);
            chat.setPreviousMessages(new ArrayList<>());
            chatRepository.save(chat);
        }
    }
}
