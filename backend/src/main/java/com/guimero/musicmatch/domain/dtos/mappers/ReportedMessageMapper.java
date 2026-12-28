package com.guimero.musicmatch.domain.dtos.mappers;

import com.guimero.musicmatch.domain.dtos.reportedmessage.ReportedMessageCreateDto;
import com.guimero.musicmatch.domain.dtos.reportedmessage.ReportedMessageReadDto;
import com.guimero.musicmatch.domain.entities.ReportedMessage;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring",
        uses = {ChatMapper.class},
        injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface ReportedMessageMapper {
    @Mapping(target = "chat", ignore = true)
    @Mapping(target = "reportedMessage", ignore = true)
    @Mapping(target = "reporter", ignore = true)
    @Mapping(target = "sender", ignore = true)
    @Mapping(target = "receiver", ignore = true)
    @Mapping(target = "reportedMessageId", ignore = true)
    @Mapping(target = "date", ignore = true)
    @Mapping(target = "reviewed", ignore = true)
    @Mapping(target = "status", ignore = true)
    ReportedMessage convertCreateToReported(ReportedMessageCreateDto dto);

    @Mapping(target = "messageId", source = "reportedMessage.messageId")
    @Mapping(target = "reporterId", source = "reporter.userId")
    @Mapping(target = "messageContent", source = "reportedMessage.content")
    ReportedMessageReadDto convertReportedToRead(ReportedMessage reportedMessage);
}
