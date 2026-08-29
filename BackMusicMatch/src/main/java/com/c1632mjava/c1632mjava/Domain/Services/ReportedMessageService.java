package com.c1632mjava.c1632mjava.Domain.Services;

import com.c1632mjava.c1632mjava.Domain.Dtos.ReportedMessage.ReportedMessageCreateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.ReportedMessage.ReportedMessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Entities.Enums.ModerationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ReportedMessageService {
    ReportedMessageReadDto create(ReportedMessageCreateDto dto, String reporterEmail);
    Page<ReportedMessageReadDto> findAll(Pageable pageable);
    ReportedMessageReadDto updateStatus(Long reportId, ModerationStatus status);
}
