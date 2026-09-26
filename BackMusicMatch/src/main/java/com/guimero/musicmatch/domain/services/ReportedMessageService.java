package com.guimero.musicmatch.domain.services;

import com.guimero.musicmatch.domain.dtos.reportedmessage.ReportedMessageCreateDto;
import com.guimero.musicmatch.domain.dtos.reportedmessage.ReportedMessageReadDto;
import com.guimero.musicmatch.domain.entities.enums.ModerationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ReportedMessageService {
    ReportedMessageReadDto create(ReportedMessageCreateDto dto, String reporterEmail);
    Page<ReportedMessageReadDto> findAll(Pageable pageable);
    ReportedMessageReadDto updateStatus(Long reportId, ModerationStatus status);
}
