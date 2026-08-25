package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.ReportedMessageMapper;
import com.c1632mjava.c1632mjava.Domain.Dtos.ReportedMessage.ReportedMessageCreateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.ReportedMessage.ReportedMessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.Message;
import com.c1632mjava.c1632mjava.Domain.Entities.ReportedMessage;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import com.c1632mjava.c1632mjava.Domain.Repositories.MessageRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.ReportedMessageRepository;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Domain.Services.ReportedMessageService;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.ChatNotFoundException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.MessageNotFoundException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class ReportedMessageServiceImpl implements ReportedMessageService {
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ReportedMessageRepository reportedMessageRepository;
    private final ReportedMessageMapper reportedMessageMapper;

    @Transactional
    @Override
    public ReportedMessageReadDto create(ReportedMessageCreateDto dto, String reporterEmail) {
        ReportedMessage reportedMessage = this.reportedMessageMapper
                .convertCreateToReported(dto);

        reportedMessage.setDate(LocalDateTime.now());
        reportedMessage.setReviewed(Boolean.FALSE);

        Message message = messageRepository.findById(dto.messageId())
                .orElseThrow(() -> new MessageNotFoundException(dto.messageId()));
        Chat chat = message.getChat();
        User reporter = userRepository.findByEmailIgnoreCase(reporterEmail)
                .orElseThrow(() -> new UserNotFoundException(reporterEmail));
        if (!isParticipant(chat, reporter)) {
            throw new ChatNotFoundException(chat.getChatId());
        }

        reportedMessage.setChat(chat);
        reportedMessage.setReportedMessage(message);
        reportedMessage.setReporter(reporter);
        reportedMessage.setSender(message.getAuthor());
        reportedMessage.setReceiver(message.getAuthor().getUserId().equals(chat.getSender().getUserId())
                ? chat.getReceiver() : chat.getSender());

        return this.reportedMessageMapper
                .convertReportedToRead(this.reportedMessageRepository.save(reportedMessage));
    }

    private boolean isParticipant(Chat chat, User user) {
        return chat.getSender().getUserId().equals(user.getUserId())
                || chat.getReceiver().getUserId().equals(user.getUserId());
    }
}
