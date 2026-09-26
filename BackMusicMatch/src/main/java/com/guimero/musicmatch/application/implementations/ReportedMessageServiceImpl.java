package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.domain.dtos.mappers.ReportedMessageMapper;
import com.guimero.musicmatch.domain.dtos.reportedmessage.ReportedMessageCreateDto;
import com.guimero.musicmatch.domain.dtos.reportedmessage.ReportedMessageReadDto;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.Message;
import com.guimero.musicmatch.domain.entities.ReportedMessage;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.entities.enums.ModerationStatus;
import com.guimero.musicmatch.domain.repositories.MessageRepository;
import com.guimero.musicmatch.domain.repositories.ReportedMessageRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.ReportedMessageService;
import com.guimero.musicmatch.infrastructure.errors.ChatNotFoundException;
import com.guimero.musicmatch.infrastructure.errors.MessageNotFoundException;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
        reportedMessage.setStatus(ModerationStatus.PENDING);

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

    @Transactional(readOnly = true)
    @Override
    public Page<ReportedMessageReadDto> findAll(Pageable pageable) {
        return reportedMessageRepository.findAllByOrderByDateDesc(pageable)
                .map(reportedMessageMapper::convertReportedToRead);
    }

    @Transactional
    @Override
    public ReportedMessageReadDto updateStatus(Long reportId, ModerationStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("El estado de moderación es obligatorio.");
        }
        ReportedMessage report = reportedMessageRepository.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("No existe el reporte solicitado."));
        report.setStatus(status);
        report.setReviewed(status == ModerationStatus.DISMISSED || status == ModerationStatus.ACTIONED);
        return reportedMessageMapper.convertReportedToRead(reportedMessageRepository.save(report));
    }

    private boolean isParticipant(Chat chat, User user) {
        return chat.getSender().getUserId().equals(user.getUserId())
                || chat.getReceiver().getUserId().equals(user.getUserId());
    }
}
