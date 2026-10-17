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
import com.guimero.musicmatch.infrastructure.errors.ChatNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportedMessageServiceImplTest {
    @Mock MessageRepository messageRepository;
    @Mock UserRepository userRepository;
    @Mock ReportedMessageRepository reportedMessageRepository;
    @Mock ReportedMessageMapper reportedMessageMapper;
    @InjectMocks ReportedMessageServiceImpl service;

    @Test
    void createDerivesReportParticipantsAndStartsPending() {
        User sender = user(1L, "sender@example.com");
        User receiver = user(2L, "receiver@example.com");
        Chat chat = chat(sender, receiver);
        Message message = new Message();
        message.setMessageId(8L);
        message.setChat(chat);
        message.setAuthor(sender);
        ReportedMessage report = new ReportedMessage();
        ReportedMessageReadDto expected = new ReportedMessageReadDto(
                10L, null, "abuse", false, null, 8L, 2L, "offensive", ModerationStatus.PENDING);
        when(reportedMessageMapper.convertCreateToReported(any(ReportedMessageCreateDto.class))).thenReturn(report);
        when(messageRepository.findById(8L)).thenReturn(Optional.of(message));
        when(userRepository.findByEmailIgnoreCase("receiver@example.com")).thenReturn(Optional.of(receiver));
        when(reportedMessageRepository.save(report)).thenReturn(report);
        when(reportedMessageMapper.convertReportedToRead(report)).thenReturn(expected);

        assertEquals(expected, service.create(new ReportedMessageCreateDto(8L, "abuse"), "receiver@example.com"));

        assertEquals(ModerationStatus.PENDING, report.getStatus());
        assertFalse(report.getReviewed());
        assertEquals(chat, report.getChat());
        assertEquals(message, report.getReportedMessage());
        assertEquals(receiver, report.getReporter());
        assertEquals(sender, report.getSender());
        assertEquals(receiver, report.getReceiver());
        assertNotNull(report.getDate());
    }

    @Test
    void createRejectsReporterOutsideTheChat() {
        User sender = user(1L, "sender@example.com");
        User receiver = user(2L, "receiver@example.com");
        Chat chat = chat(sender, receiver);
        Message message = new Message();
        message.setMessageId(8L);
        message.setChat(chat);
        message.setAuthor(sender);
        User outsider = user(3L, "outsider@example.com");
        when(reportedMessageMapper.convertCreateToReported(any(ReportedMessageCreateDto.class)))
                .thenReturn(new ReportedMessage());
        when(messageRepository.findById(8L)).thenReturn(Optional.of(message));
        when(userRepository.findByEmailIgnoreCase("outsider@example.com")).thenReturn(Optional.of(outsider));

        assertThrows(ChatNotFoundException.class,
                () -> service.create(new ReportedMessageCreateDto(8L, "abuse"), "outsider@example.com"));

        verify(reportedMessageRepository, never()).save(any());
    }

    @Test
    void updateStatusMarksActionedReportAsReviewed() {
        ReportedMessage report = new ReportedMessage();
        when(reportedMessageRepository.findById(11L)).thenReturn(Optional.of(report));
        when(reportedMessageRepository.save(report)).thenReturn(report);
        ReportedMessageReadDto expected = new ReportedMessageReadDto(
                11L, null, null, true, null, null, null, null, ModerationStatus.ACTIONED);
        when(reportedMessageMapper.convertReportedToRead(report)).thenReturn(expected);

        assertEquals(expected, service.updateStatus(11L, ModerationStatus.ACTIONED));

        assertEquals(ModerationStatus.ACTIONED, report.getStatus());
        assertTrue(report.getReviewed());
        verify(reportedMessageRepository).save(report);
    }

    @Test
    void updateStatusRejectsMissingStatus() {
        assertThrows(IllegalArgumentException.class, () -> service.updateStatus(11L, null));

        verify(reportedMessageRepository, never()).findById(any());
    }

    private Chat chat(User sender, User receiver) {
        Chat chat = new Chat();
        chat.setChatId(4L);
        chat.setSender(sender);
        chat.setReceiver(receiver);
        return chat;
    }

    private User user(Long id, String email) {
        return User.builder().userId(id).email(email).build();
    }
}
