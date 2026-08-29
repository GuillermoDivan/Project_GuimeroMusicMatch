package com.c1632mjava.c1632mjava.Domain.Dtos.Mappers;

import com.c1632mjava.c1632mjava.Domain.Dtos.ReportedMessage.ReportedMessageCreateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.ReportedMessage.ReportedMessageReadDto;
import com.c1632mjava.c1632mjava.Domain.Entities.ReportedMessage;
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
