package com.guimero.musicmatch.application.implementations;

import java.net.URI;

import com.guimero.musicmatch.domain.dtos.ArtistDto;
import com.guimero.musicmatch.domain.dtos.GenreDto;
import com.guimero.musicmatch.domain.dtos.mappers.ArtistMapper;
import com.guimero.musicmatch.domain.dtos.mappers.GenreMapper;
import com.guimero.musicmatch.domain.dtos.mappers.UserMapper;
import com.guimero.musicmatch.domain.dtos.user.UserReadDto;
import com.guimero.musicmatch.domain.dtos.user.UserUpdateDto;
import com.guimero.musicmatch.domain.entities.Artist;
import com.guimero.musicmatch.domain.entities.Genre;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.ArtistRepository;
import com.guimero.musicmatch.domain.repositories.GenreRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.UserProfileService;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserProfileServiceImpl implements UserProfileService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final ArtistRepository artistRepository;
    private final ArtistMapper artistMapper;
    private final GenreRepository genreRepository;
    private final GenreMapper genreMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public Page<UserReadDto> findAllUsers(boolean active, Pageable paging) {
        return userRepository.findAllByActive(active, paging).map(userMapper::convertUserToRead);
    }

    @Override
    public UserReadDto findUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
        return userMapper.convertUserToRead(user);
    }

    @Override
    public UserReadDto findUserByEmail(String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        return userMapper.convertUserToRead(user);
    }

    @Override
    public UserReadDto updateUser(UserUpdateDto userUpdateDto) {
        User user = userRepository.findById(userUpdateDto.userId())
                .orElseThrow(() -> new UserNotFoundException(userUpdateDto.userId()));

        if (user.isActive()) {
            if (userUpdateDto.name() != null) {
                user.setName(userUpdateDto.name());
            }
            if (userUpdateDto.password() != null && !userUpdateDto.password().isBlank()) {
                user.setPassword(passwordEncoder.encode(userUpdateDto.password()));
            }
            if (userUpdateDto.birthdate() != null) {
                user.setBirthdate(userUpdateDto.birthdate());
            }
            if (userUpdateDto.photo() != null) {
                validatePhotoReference(userUpdateDto.photo());
                user.setPhoto(userUpdateDto.photo());
            }
            if (userUpdateDto.gender() != null) {
                user.setGender(userUpdateDto.gender());
            }
            if (userUpdateDto.pronouns() != null) {
                user.setPronouns(userUpdateDto.pronouns());
            }
            if (userUpdateDto.description() != null) {
                user.setDescription(userUpdateDto.description());
            }
            if (userUpdateDto.socialBattery() != null) {
                user.setSocialBattery(userUpdateDto.socialBattery());
            }
            if (userUpdateDto.currentSong() != null) {
                user.setCurrentSong(userUpdateDto.currentSong());
            }
            userRepository.save(user);
        }
        return userMapper.convertUserToRead(user);
    }

    @Override
    public UserReadDto addLikedArtistToUser(List<ArtistDto> artistDtoList, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
        user.setArtists(null);

        ArrayList<Artist> artists = new ArrayList<>();
        for (ArtistDto artistDto : artistDtoList) {
            Artist artist = artistMapper.convertDtoToArtist(artistDto);
            if (!artistRepository.existsById(artist.getArtistId())) {
                artist = artistRepository.save(artist);
            }
            artists.add(artist);
        }
        user.setArtists(artists);
        return userMapper.convertUserToRead(userRepository.save(user));
    }

    @Override
    public UserReadDto addLikedGenreToUser(List<GenreDto> genreDtoList, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
        user.setGenres(null);

        ArrayList<Genre> genres = new ArrayList<>();
        for (GenreDto genreDto : genreDtoList) {
            Genre genre = genreMapper.convertDtoToGenre(genreDto);
            if (!genreRepository.existsById(genre.getGenreId())) {
                genre = genreRepository.save(genre);
            }
            genres.add(genre);
        }
        user.setGenres(genres);
        return userMapper.convertUserToRead(userRepository.save(user));
    }

    private void validatePhotoReference(String photo) {
        if (photo.matches("/media/profile-images/[0-9a-fA-F-]{36}\\.(jpg|png|webp)")
                || "/default-avatar.svg".equals(photo)) {
            return;
        }
        try {
            URI uri = URI.create(photo);
            if (!("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) {
                throw new IllegalArgumentException("La fotografía debe ser una URL HTTP válida.");
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("La fotografía debe ser una URL HTTP válida.");
        }
    }
}
