package com.guimero.musicmatch.domain.dtos.mappers;

import com.guimero.musicmatch.domain.dtos.GenreDto;
import com.guimero.musicmatch.domain.entities.Genre;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface GenreMapper {
        GenreDto convertGenreToDto(Genre genre);
        Genre convertDtoToGenre(GenreDto genreDto);
    List<GenreDto> convertGenreListToDtoList(List<Genre> genre);
}
