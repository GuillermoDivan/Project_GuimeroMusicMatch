package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Domain.Dtos.*;
import com.c1632mjava.c1632mjava.Domain.Dtos.Mappers.*;
import com.c1632mjava.c1632mjava.Domain.Dtos.User.*;
import com.c1632mjava.c1632mjava.Domain.Entities.*;
import com.c1632mjava.c1632mjava.Domain.Repositories.*;
import com.c1632mjava.c1632mjava.Domain.Services.UserService;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.MatchNotFoundException;
import com.c1632mjava.c1632mjava.Infrastructure.Errors.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    public final UserRepository userRepository;
    public final UserMapper userMapper;
    private final ArtistRepository artistRepository;
    private final ArtistMapper artistMapper;
    private final GenreRepository genreRepository;
    private final GenreMapper genreMapper;
    private final MatchRepository matchRepository;
    private final ChatRepository chatRepository;
    private final MatchPreferencesRepository matchPreferencesRepository;
    private final PasswordEncoder passwordEncoder;


    @Override
    public Page<UserReadDto> findAllUsers(boolean active, Pageable paging) {
        return userRepository.findAllByActive(active, paging).
                map(userMapper::convertUserToRead);
    }

    @Override
    public UserReadDto findUserById(Long id)
            throws UserNotFoundException {
        User user = this.userRepository.findById(id)
                .orElseThrow( () -> new UserNotFoundException(id));
        return userMapper.convertUserToRead(user);
    }

    @Override
    public UserReadDto findUserByEmail(String email)
            throws UserNotFoundException {
        User user = userRepository.findByEmail(email)
                .orElse(null);
        return userMapper.convertUserToRead(user);
    }

    @Override
    public UserReadDto updateUser(UserUpdateDto userUpdateDto)
            throws UserNotFoundException {
        User user = this.userRepository.findById(userUpdateDto.userId())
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

            this.userRepository.save(user);
        }
        return userMapper.convertUserToRead(user);
    }

    @Override
    @Transactional
    public Boolean toggleUser(Long id)
            throws UserNotFoundException {
        User userToToggle = this.userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
        boolean activating = !userToToggle.isActive();
        userToToggle.setActive(activating);
        this.userRepository.save(userToToggle);
        matchPreferencesRepository.findByUserId(id).ifPresent(preferences -> {
            preferences.setActive(activating);
            matchPreferencesRepository.save(preferences);
        });

        List<Match> matches = matchRepository.findAllByUser1OrUser2(userToToggle, userToToggle);
        for (Match match : matches) {
            if (!activating) {
                if (Boolean.TRUE.equals(match.getActive())) {
                    match.setActiveBeforeUserDeactivation(true);
                    match.setActive(false);
                    if (match.getChat() != null) {
                        match.getChat().setActiveBeforeUserDeactivation(true);
                        match.getChat().setActive(false);
                        chatRepository.save(match.getChat());
                    }
                }
            } else if (Boolean.TRUE.equals(match.getActiveBeforeUserDeactivation())
                    && match.getUser1().isActive() && match.getUser2().isActive()) {
                match.setActive(true);
                match.setActiveBeforeUserDeactivation(false);
                if (match.getChat() != null) {
                    match.getChat().setActive(true);
                    match.getChat().setActiveBeforeUserDeactivation(false);
                    chatRepository.save(match.getChat());
                }
            }
            matchRepository.save(match);
        }
        return userToToggle.isActive();
    }

    @Override
    public UserReadDto addLikedArtistToUser(List<ArtistDto> artistDtoList, Long userId)
            throws UserNotFoundException {
        ArrayList<Artist> editedArtistList = new ArrayList<>();
        User user = userRepository.findById(userId)
                .orElseThrow( () -> new UserNotFoundException(userId));
        user.setArtists(null);

        for (ArtistDto artistDto : artistDtoList) {
            Artist artist = artistMapper.convertDtoToArtist(artistDto);
            if (!artistRepository.existsById(artist.getArtistId())) {
                artist = artistRepository.save(artist);
            }
            editedArtistList.add(artist);
        }

        user.setArtists(editedArtistList);
        user = userRepository.save(user);
        return userMapper.convertUserToRead(user);
    }

    @Override
    public UserReadDto addLikedGenreToUser(List<GenreDto> genreDtoList, Long userId)
            throws UserNotFoundException {
        ArrayList<Genre> editedGenreList = new ArrayList<>();
        User user = userRepository.findById(userId)
                .orElseThrow( () -> new UserNotFoundException(userId));
        user.setGenres(null);

        for (GenreDto genreDto : genreDtoList) {
            Genre genre = genreMapper.convertDtoToGenre(genreDto);
            if (!genreRepository.existsById(genre.getGenreId())) {
                genre = genreRepository.save(genre);
            }
            editedGenreList.add(genre);
        }

        user.setGenres(editedGenreList);
        user = userRepository.save(user);
        return userMapper.convertUserToRead(user);
    }

    @Override
    @Transactional
    public boolean banUser (Long banningUserId, Long matchId)
            throws MatchNotFoundException, UserNotFoundException{
        User loggedUser = userRepository.findById(banningUserId)
                .orElseThrow(() -> new UserNotFoundException(banningUserId));
        Match matchToBan = matchRepository.findById(matchId)
                .orElseThrow( () -> new MatchNotFoundException(matchId));
        Long bannedUserId = 0L;
        if (matchToBan.getUser1().getUserId().equals(loggedUser.getUserId())) {
            bannedUserId = matchToBan.getUser2().getUserId();
        }
        if (matchToBan.getUser2().getUserId().equals(loggedUser.getUserId())) {
            bannedUserId = matchToBan.getUser1().getUserId();
        }
        if (!matchToBan.getUser1().getUserId().equals(loggedUser.getUserId())
                && !matchToBan.getUser2().getUserId().equals(loggedUser.getUserId())) {
            throw new UserNotFoundException(loggedUser.getUserId());
        }
        if (Boolean.FALSE.equals(matchToBan.getActive())) {
            throw new MatchNotFoundException(matchId);
        }

        if (loggedUser.getBannedUsers() == null) {
            loggedUser.setBannedUsers(new ArrayList<>());
        }
        if (!loggedUser.getBannedUsers().contains(bannedUserId)) {
            matchToBan.setActive(false);
            matchToBan.setActiveBeforeUserDeactivation(false);
            if (matchToBan.getChat() != null) {
                matchToBan.getChat().setActive(false);
                matchToBan.getChat().setActiveBeforeUserDeactivation(false);
                chatRepository.save(matchToBan.getChat());
            }
            loggedUser.getBannedUsers().add(bannedUserId);
            matchRepository.save(matchToBan);
            userRepository.save(loggedUser);
        }
        return true;
    }

    @Override
    public List <UserReadDto> findAllBannedByUserId(Long id){
        List <UserReadDto> bannedUsers = new ArrayList<>();
        UserReadDto loggedUser = findUserById(id);
        List <Long> bannedListIds = loggedUser.bannedUsers() == null ? List.of() : loggedUser.bannedUsers();
        for (Long bannedUserId : bannedListIds){
            UserReadDto bannedUser = findUserById(bannedUserId);
            bannedUsers.add(bannedUser);
        }
        return bannedUsers;
    }

    @Override
    @Transactional
    public boolean unbanUser (Long loggedUserId, Long unbanUserId) {
        User userToUpdate = userRepository.findById(loggedUserId)
                .orElseThrow(() -> new UserNotFoundException(loggedUserId));
        if(userToUpdate.getBannedUsers() == null){
            userToUpdate.setBannedUsers(new ArrayList<>());
        }

        if (!userRepository.existsById(unbanUserId) ||
                !userToUpdate.getBannedUsers().contains(unbanUserId)) {
            throw new UserNotFoundException(unbanUserId);
        }

        userToUpdate.getBannedUsers().remove(unbanUserId);
        userRepository.save(userToUpdate);

        User unbannedUser = userRepository.findById(unbanUserId)
                .orElseThrow(() -> new UserNotFoundException(unbanUserId));
        matchRepository.findBetweenUsers(userToUpdate, unbannedUser).ifPresent(match -> {
            match.setActive(true);
            match.setActiveBeforeUserDeactivation(false);
            if (match.getChat() != null) {
                match.getChat().setActive(true);
                match.getChat().setActiveBeforeUserDeactivation(false);
                chatRepository.save(match.getChat());
            }
            matchRepository.save(match);
        });
        return true;
    }

    private void validatePhotoReference(String photo) {
        if (photo.matches("/media/profile-images/[0-9a-fA-F-]{36}\\.(jpg|png|webp)")
                || "/default-avatar.svg".equals(photo)) {
            return;
        }
        try {
            java.net.URI uri = java.net.URI.create(photo);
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
