package com.c1632mjava.c1632mjava.Domain.Dtos.Mappers;

import com.c1632mjava.c1632mjava.Domain.Dtos.User.*;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", uses = {ArtistMapper.class, GenreMapper.class})
public interface UserMapper {
    @Mapping(target = "Artists", source = "artists")
    @Mapping(target = "Genres", source = "genres")
    @Mapping(target = "spotifyLinked", expression = "java(user.getSpotifyId() != null && !user.getSpotifyId().isBlank())")
    UserReadDto convertUserToRead(User user);

    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "socialBattery", ignore = true)
    @Mapping(target = "currentSong", ignore = true)
    @Mapping(target = "Artists", ignore = true)
    @Mapping(target = "Genres", ignore = true)
    @Mapping(target = "bannedUsers", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "spotifyId", ignore = true)
    @Mapping(target = "role", ignore = true)
    User convertCreateToUser(UserCreateDto userCreateDto);

    @Mapping(target = "email", ignore = true)
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "spotifyId", ignore = true)
    @Mapping(target = "role", ignore = true)
    User convertReadToUser(UserReadDto userReadDto);
     }
