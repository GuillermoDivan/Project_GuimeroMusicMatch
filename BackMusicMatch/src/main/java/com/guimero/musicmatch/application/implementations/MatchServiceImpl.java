package com.guimero.musicmatch.application.implementations;

import com.guimero.musicmatch.domain.dtos.chat.ChatCreateDto;
import com.guimero.musicmatch.domain.dtos.mappers.MatchMapper;
import com.guimero.musicmatch.domain.dtos.match.MatchCreateDto;
import com.guimero.musicmatch.domain.dtos.match.MatchReadDto;
import com.guimero.musicmatch.domain.dtos.user.UserReadDto;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.Match;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.MatchRepository;
import com.guimero.musicmatch.domain.repositories.UserRepository;
import com.guimero.musicmatch.domain.services.ChatService;
import com.guimero.musicmatch.domain.services.MatchService;
import com.guimero.musicmatch.infrastructure.errors.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MatchServiceImpl implements MatchService {
    private final ChatService chatService;
    private final MatchMapper matchMapper;
    private final MatchRepository matchRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    @Override
    public MatchReadDto findMatchById(Long id) throws MatchNotFoundException {
        this.validId(id, "match");

        Optional<Match> optionalMatch = this.matchRepository.findById(id);

        if(optionalMatch.isEmpty()){
            throw new MatchNotFoundException(id);
        }

        Boolean isActive = optionalMatch.get().getActive();

        if(Boolean.FALSE.equals(isActive)){
            throw new MatchNotFoundException(id);
        }

        return this.matchMapper.convertMatchToRead(optionalMatch.get());
    }

    @Transactional(readOnly = true)
    @Override
    public Page<MatchReadDto> findAllMatchesByUserId(Long userId, Pageable paging) {
        this.validId(userId, "usuario");

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        Page<Match> matches = this.matchRepository.findAllByUser1AndActiveIsTrueOrUser2AndActiveIsTrue(user, user, paging);
        return matches.map(this.matchMapper::convertMatchToRead);
    }

    @Transactional
    @Override
    public MatchReadDto createMatch(MatchCreateDto dto) {
        if(dto == null){
            throw new MatchNotNullException();
        }

        Match match = this.matchMapper.convertCreateToMatch(dto);
        match.setDateOfMatch(LocalDateTime.now());
        match.setActive(Boolean.TRUE);
        match.setActiveBeforeUserDeactivation(false);

        User user1 = userRepository.findById(dto.user1())
                .orElseThrow(() -> new UserNotFoundException(dto.user1()));
        match.setUser1(user1);

        User user2 = userRepository.findById(dto.user2())
                .orElseThrow(() -> new UserNotFoundException(dto.user2()));
        match.setUser2(user2);

        if (matchRepository.findBetweenUsers(user1, user2).isPresent()) {
            throw new MatchNotNullException();
        }

        ChatCreateDto chatCreateDto = new ChatCreateDto(null, null, dto.user1(), dto.user2());

        Chat chat = this.chatService.create(chatCreateDto);
        match.setChat(chat);
        chat.setMatch(match);

        match =matchRepository.save(match);
        return  matchMapper.convertMatchToRead(match);
    }

    @Override
    public boolean existsBetween(Long firstUserId, Long secondUserId) {
        User first = userRepository.findById(firstUserId)
                .orElseThrow(() -> new UserNotFoundException(firstUserId));
        User second = userRepository.findById(secondUserId)
                .orElseThrow(() -> new UserNotFoundException(secondUserId));
        return matchRepository.findBetweenUsers(first, second).isPresent();
    }

    @Transactional
    @Override
    public void deleteMatch(Long id) {
        this.validId(id, "match");

        Optional<Match> optionalMatch = this.matchRepository.findById(id);

        if(optionalMatch.isEmpty()){
            throw new MatchNotFoundException(id);
        }

        Match match = optionalMatch.get();

        if(Boolean.FALSE.equals(match.getActive())){
            throw new MatchNotFoundException(id);
        }

        match.setActive(Boolean.FALSE);
        match.setActiveBeforeUserDeactivation(false);
        if (match.getChat() != null) {
            match.getChat().setActive(Boolean.FALSE);
            match.getChat().setActiveBeforeUserDeactivation(false);
        }
        matchRepository.save(match);
    }

    private void validId(Long id, String subject){
        if(id == null){
            throw new IdNotNullException(subject);
        }

        if(id < 1){
            throw new IdLessThanOneException(subject);
        }
    }
}
