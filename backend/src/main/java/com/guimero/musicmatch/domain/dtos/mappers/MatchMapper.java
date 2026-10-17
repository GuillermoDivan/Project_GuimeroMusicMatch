package com.guimero.musicmatch.domain.dtos.mappers;

import com.guimero.musicmatch.domain.dtos.match.MatchCreateDto;
import com.guimero.musicmatch.domain.dtos.match.MatchReadDto;
import com.guimero.musicmatch.domain.entities.Match;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring",
        uses = {ChatMapper.class, UserMapper.class},
        injectionStrategy = InjectionStrategy.CONSTRUCTOR)
public interface MatchMapper {
    @Mapping(target = "chat", ignore = true)
    @Mapping(target = "matchId", ignore = true)
    @Mapping(target = "user1", ignore = true)
    @Mapping(target = "user2", ignore = true)
    @Mapping(target = "dateOfMatch", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "activeBeforeUserDeactivation", ignore = true)
    Match convertCreateToMatch(MatchCreateDto createDto);
    MatchReadDto convertMatchToRead(Match match);

    @Mapping(target = "active", ignore = true)
    @Mapping(target = "activeBeforeUserDeactivation", ignore = true)
    Match convertReadToMatch(MatchReadDto readDto);
}
