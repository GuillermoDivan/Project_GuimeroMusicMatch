package com.guimero.musicmatch.domain.services;

import com.guimero.musicmatch.domain.dtos.ArtistDto;
import com.guimero.musicmatch.domain.dtos.GenreDto;
import com.guimero.musicmatch.domain.dtos.user.UserReadDto;
import com.guimero.musicmatch.domain.dtos.user.UserUpdateDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface UserProfileService {
    Page<UserReadDto> findAllUsers(boolean active, Pageable paging);
    UserReadDto findUserById(Long id);
    UserReadDto findUserByEmail(String email);
    UserReadDto updateUser(UserUpdateDto userUpdateDto);
    UserReadDto addLikedArtistToUser(List<ArtistDto> artistDtoList, Long userId);
    UserReadDto addLikedGenreToUser(List<GenreDto> genreDtoList, Long userId);
}
