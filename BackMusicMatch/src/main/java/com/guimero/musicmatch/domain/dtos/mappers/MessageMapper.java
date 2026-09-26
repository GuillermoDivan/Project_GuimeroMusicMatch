package com.guimero.musicmatch.domain.dtos.mappers;

import com.guimero.musicmatch.domain.dtos.message.MessageReadDto;
import com.guimero.musicmatch.domain.entities.Message;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface MessageMapper {
    @Mapping(target = "chatId", source = "chat.chatId")
    @Mapping(target = "authorId", source = "author.userId")
    MessageReadDto convertMessageToRead(Message message);
}
