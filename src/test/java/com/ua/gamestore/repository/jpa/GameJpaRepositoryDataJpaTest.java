package com.ua.gamestore.repository.jpa;

import com.ua.gamestore.AbstractIntegrationTest;
import com.ua.gamestore.domain.Game;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class GameJpaRepositoryDataJpaTest extends AbstractIntegrationTest {
    @Autowired
    private GameJpaRepository repository;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void emptyTable() {
        repository.deleteAllInBatch();
    }

    private Game persist(String title, String platform, String genre, String price, String description) {
        Game game = em.persist(new Game(null, title, "Студія", new BigDecimal(price), 2020,
                platform, genre, 12, "/covers/test.jpg", description));
        em.flush();
        return game;
    }

    private Game persist(String title, String platform, String genre, String price) {
        return persist(title, platform, genre, price, "Опис гри " + title);
    }

    @Test
    void findAll_page_returnsRequestedSizeAndTotals() {
        for (int i = 1; i <= 25; i++) {
            persist("Гра " + i, "PC", "Шутер", "100.00");
        }

        Page<Game> first = repository.findAll(PageRequest.of(0, 10, Sort.by("id")));
        Page<Game> last = repository.findAll(PageRequest.of(2, 10, Sort.by("id")));

        assertThat(first.getContent()).hasSize(10);
        assertThat(first.getTotalElements()).isEqualTo(25);
        assertThat(first.getTotalPages()).isEqualTo(3);
        assertThat(last.getContent()).hasSize(5);
        assertThat(last.isLast()).isTrue();
    }

    @Test
    void findAll_sortedByPriceDesc() {
        persist("Дешева", "PC", "Шутер", "99.00");
        persist("Дорога", "PC", "Шутер", "1999.00");
        persist("Середня", "PC", "Шутер", "599.00");

        Page<Game> page = repository.findAll(PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));

        assertThat(page.getContent()).extracting(Game::getTitle)
                .containsExactly("Дорога", "Середня", "Дешева");
    }

    @Test
    void search_withoutFilters_returnsAll() {
        persist("Перша", "PC", "Шутер", "100.00");
        persist("Друга", "PlayStation 5", "Гонки", "100.00");

        assertThat(repository.search(null, null, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(2);
    }

    @Test
    void search_filtersByPlatformAndGenre() {
        persist("PC шутер", "PC", "Шутер", "100.00");
        persist("PC гонки", "PC", "Гонки", "100.00");
        persist("PS шутер", "PlayStation 5", "Шутер", "100.00");

        Page<Game> pcOnly = repository.search(null, "pc", PageRequest.of(0, 10, Sort.by("title")));
        Page<Game> pcShooters = repository.search("шутер", "pc", PageRequest.of(0, 10));

        assertThat(pcOnly.getContent()).extracting(Game::getTitle).containsExactly("PC гонки", "PC шутер");
        assertThat(pcShooters.getContent()).extracting(Game::getTitle).containsExactly("PC шутер");
    }

    @Test
    void findByGenreIgnoreCase_derivedQuery() {
        persist("Б", "PC", "Стратегія", "100.00");
        persist("А", "PC", "стратегія", "100.00");
        persist("В", "PC", "Шутер", "100.00");

        assertThat(repository.findByGenreIgnoreCase("СТРАТЕГІЯ", Sort.by("title")))
                .extracting(Game::getTitle).containsExactly("А", "Б");
    }

    @Test
    void searchFullText_findsByWord_notSubstring() {
        persist("Космічна станція", "PC", "Шутер", "100.00", "Виживання на орбіті");

        assertThat(repository.searchFullText("станція")).hasSize(1);
        assertThat(repository.searchFullText("стан")).isEmpty();
    }

    @Test
    void searchFullText_severalWordsNarrowResult() {
        persist("Космічна станція", "PC", "Шутер", "100.00", "Виживання на орбіті");
        persist("Космічна одіссея", "PC", "Шутер", "100.00", "Подорож до зірок");

        assertThat(repository.searchFullText("космічна")).hasSize(2);
        assertThat(repository.searchFullText("космічна зірок")).extracting(Game::getTitle)
                .containsExactly("Космічна одіссея");
    }

    @Test
    void searchFullText_moreRelevantGameIsFirst() {
        persist("Острів", "PC", "Пригоди", "100.00", "Пригода на острові, де живе дракон");
        persist("Дракон", "PC", "Пригоди", "100.00", "Дракон охороняє скарб, дракон летить над горами");

        assertThat(repository.searchFullText("дракон")).extracting(Game::getTitle)
                .containsExactly("Дракон", "Острів");
    }
}
