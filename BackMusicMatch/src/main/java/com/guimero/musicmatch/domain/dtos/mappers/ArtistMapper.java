package com.guimero.musicmatch.domain.dtos.mappers;

import com.guimero.musicmatch.domain.dtos.ArtistDto;
import com.guimero.musicmatch.domain.entities.Artist;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ArtistMapper {
        ArtistDto convertArtistToDto(Artist artist);
        Artist convertDtoToArtist(ArtistDto artistDto);
    List<ArtistDto> convertArtistListToDtoList(List<Artist> artist);
}
