package com.c1632mjava.c1632mjava.Domain.Dtos.Mappers;

import com.c1632mjava.c1632mjava.Domain.Dtos.Chat.ChatCreateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Chat.ChatReadDto;
import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring",
        uses = {UserMapper.class},
        injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface ChatMapper {
    @Mapping(target = "sender", ignore = true)
    @Mapping(target = "receiver", ignore = true)
    @Mapping(target = "match", ignore = true)
    @Mapping(target = "chatId", ignore = true)
    @Mapping(target = "date", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "activeBeforeUserDeactivation", ignore = true)
    Chat convertCreateToChat(ChatCreateDto dto);

    @Mapping(target = "active", ignore = true)
    @Mapping(target = "activeBeforeUserDeactivation", ignore = true)
    @Mapping(target = "match", ignore = true)
    Chat convertReadToChat(ChatReadDto dto);

    @Mapping(target = "matchId", source = "match.matchId")
    @Mapping(target = "unreadCount", ignore = true)
    ChatReadDto convertChatToRead(Chat chat);
}
