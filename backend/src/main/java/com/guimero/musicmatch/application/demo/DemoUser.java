package com.guimero.musicmatch.application.demo;

import com.guimero.musicmatch.domain.entities.enums.Gender;
import com.guimero.musicmatch.domain.entities.enums.SocialBattery;
import java.time.LocalDate;
import java.util.List;

record DemoUser(
        String email,
        String name,
        String spotifyId,
        Gender gender,
        LocalDate birthdate,
        String description,
        String currentSong,
        SocialBattery socialBattery,
        List<String> artists,
        List<String> genres
) {}
