package com.bunker.config;

import com.bunker.game.CardDeck;
import com.bunker.game.GameEngine;
import com.bunker.game.Scenario;
import com.bunker.game.TraitType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.List;
import java.util.Map;

@Configuration
public class GameConfig {

    /** Shape of cards/deck.json. */
    record DeckFile(Map<TraitType, List<String>> traits, List<Scenario> scenarios) {
    }

    @Bean
    CardDeck cardDeck(ObjectMapper objectMapper) throws IOException {
        try (InputStream in = new ClassPathResource("cards/deck.json").getInputStream()) {
            DeckFile file = objectMapper.readValue(in, DeckFile.class);
            return new CardDeck(file.traits(), file.scenarios());
        }
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    GameEngine gameEngine(CardDeck cardDeck, Clock clock) {
        return new GameEngine(cardDeck, new SecureRandom(), clock);
    }
}
