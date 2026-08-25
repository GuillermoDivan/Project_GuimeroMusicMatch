package com.c1632mjava.c1632mjava.Application.Implementations;

import com.c1632mjava.c1632mjava.Domain.Dtos.Match.MatchCreateDto;
import com.c1632mjava.c1632mjava.Domain.Dtos.Match.MatchReadDto;
import com.c1632mjava.c1632mjava.Domain.Repositories.UserRepository;
import com.c1632mjava.c1632mjava.Domain.Services.MatchAlgorithmService;
import com.c1632mjava.c1632mjava.Domain.Services.MatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MatchAlgorithmServiceImpl implements MatchAlgorithmService {

    public final UserRepository userRepository;
    public final MatchService matchService;

    @Override
    public List<MatchReadDto> generateAlgorithm(Long userId) {
        List<MatchReadDto> result = new ArrayList<>();
        var matchCreateDtoLists = userRepository.generateAlgorithm(userId);
        for (var matchCreateLists : matchCreateDtoLists) {
                var matchCreateDto = new MatchCreateDto(
                        new BigDecimal(matchCreateLists[2].toString()).floatValue(),
                        ((Number) matchCreateLists[0]).longValue(),
                        ((Number) matchCreateLists[1]).longValue());
                if (matchService.existsBetween(matchCreateDto.user1(), matchCreateDto.user2())) {
                    continue;
                }
                var matchRead = matchService.createMatch(matchCreateDto);
                result.add(matchRead);
        }


        return result;
    }
}
