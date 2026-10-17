package com.guimero.musicmatch.domain.services;

import com.guimero.musicmatch.domain.dtos.user.UserReadDto;

import java.util.List;

public interface UserRelationshipService {
    boolean banUser(Long banningUserId, Long matchId);
    List<UserReadDto> findAllBannedByUserId(Long id);
    boolean unbanUser(Long loggedUserId, Long unbanUserId);
}
