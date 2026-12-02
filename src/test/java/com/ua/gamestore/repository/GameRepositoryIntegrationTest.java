package com.ua.gamestore.repository;

import com.ua.gamestore.AbstractIntegrationTest;
import com.ua.gamestore.domain.Game;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class GameRepositoryIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private GameRepository repository;

    @BeforeEach
    void clear() {
        repository.deleteAll();
    }

    private Game givenGame(String title, String genre, String platform, String price) {
        return repository.save(new Game(null, title, "Студія", new BigDecimal(price),
                2020, platform, genre, 12, "/covers/test.jpg", "Опис"));
    }

    @Test
    void save_assignsIdFromDatabase() {
        Game saved = givenGame("Нова гра", "Шутер", "PC", "100.00");

        assertThat(saved.getId()).isNotNull();
        assertThat(repository.findById(saved.getId())).isPresent();
    }

    @Test
    void findByGenre_derivedQueryIgnoresCase() {
        givenGame("A", "Рольова гра", "PC", "100.00");
        givenGame("B", "Шутер", "PC", "100.00");

        assertThat(repository.findByGenre("рольова гра")).extracting(Game::getTitle).containsExactly("A");
    }

    @Test
    void deleteById_reportsWhetherSomethingWasDeleted() {
        Game game = givenGame("A", "Шутер", "PC", "100.00");

        assertThat(repository.deleteById(game.getId())).isTrue();
        assertThat(repository.deleteById(game.getId())).isFalse();
    }
}
