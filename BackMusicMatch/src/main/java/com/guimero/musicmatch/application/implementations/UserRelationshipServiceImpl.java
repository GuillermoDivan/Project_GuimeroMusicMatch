package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.domain.dtos.mappers.UserMapper;
import com.guimero.musicmatch.domain.dtos.user.UserReadDto;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.Match;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import com.guimero.musicmatch.domain.repositories.MatchRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.UserRelationshipService;
import com.guimero.musicmatch.infrastructure.errors.MatchNotFoundException;
import com.guimero.musicmatch.infrastructure.errors.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserRelationshipServiceImpl implements UserRelationshipService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final MatchRepository matchRepository;
    private final ChatRepository chatRepository;

    @Override
    @Transactional
    public boolean banUser(Long banningUserId, Long matchId) {
        User loggedUser = userRepository.findById(banningUserId)
                .orElseThrow(() -> new UserNotFoundException(banningUserId));
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new MatchNotFoundException(matchId));

        Long bannedUserId;
        if (match.getUser1().getUserId().equals(loggedUser.getUserId())) {
            bannedUserId = match.getUser2().getUserId();
        } else if (match.getUser2().getUserId().equals(loggedUser.getUserId())) {
            bannedUserId = match.getUser1().getUserId();
        } else {
            throw new UserNotFoundException(loggedUser.getUserId());
        }
        if (Boolean.FALSE.equals(match.getActive())) {
            throw new MatchNotFoundException(matchId);
        }

        if (loggedUser.getBannedUsers() == null) {
            loggedUser.setBannedUsers(new ArrayList<>());
        }
        if (!loggedUser.getBannedUsers().contains(bannedUserId)) {
            match.setActive(false);
            match.setActiveBeforeUserDeactivation(false);
            Chat chat = match.getChat();
            if (chat != null) {
                chat.setActive(false);
                chat.setActiveBeforeUserDeactivation(false);
                chatRepository.save(chat);
            }
            loggedUser.getBannedUsers().add(bannedUserId);
            matchRepository.save(match);
            userRepository.save(loggedUser);
        }
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserReadDto> findAllBannedByUserId(Long id) {
        User loggedUser = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
        List<Long> bannedIds = loggedUser.getBannedUsers() == null
                ? List.of()
                : loggedUser.getBannedUsers();

        List<UserReadDto> bannedUsers = new ArrayList<>();
        for (Long bannedId : bannedIds) {
            User bannedUser = userRepository.findById(bannedId)
                    .orElseThrow(() -> new UserNotFoundException(bannedId));
            bannedUsers.add(userMapper.convertUserToRead(bannedUser));
        }
        return bannedUsers;
    }

    @Override
    @Transactional
    public boolean unbanUser(Long loggedUserId, Long unbanUserId) {
        User userToUpdate = userRepository.findById(loggedUserId)
                .orElseThrow(() -> new UserNotFoundException(loggedUserId));
        if (userToUpdate.getBannedUsers() == null) {
            userToUpdate.setBannedUsers(new ArrayList<>());
        }
        if (!userRepository.existsById(unbanUserId)
                || !userToUpdate.getBannedUsers().contains(unbanUserId)) {
            throw new UserNotFoundException(unbanUserId);
        }

        userToUpdate.getBannedUsers().remove(unbanUserId);
        userRepository.save(userToUpdate);

        User unbannedUser = userRepository.findById(unbanUserId)
                .orElseThrow(() -> new UserNotFoundException(unbanUserId));
        matchRepository.findBetweenUsers(userToUpdate, unbannedUser).ifPresent(match -> {
            match.setActive(true);
            match.setActiveBeforeUserDeactivation(false);
            Chat chat = match.getChat();
            if (chat != null) {
                chat.setActive(true);
                chat.setActiveBeforeUserDeactivation(false);
                chatRepository.save(chat);
            }
            matchRepository.save(match);
        });
        return true;
    }
}
