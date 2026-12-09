package com.ua.gamestore.repository;

import com.ua.gamestore.AbstractIntegrationTest;
import com.ua.gamestore.domain.Game;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;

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
    void findPage_returnsRequestedSliceWithTotals() {
        for (int i = 1; i <= 5; i++) {
            givenGame("Гра " + i, "Шутер", "PC", String.valueOf(i * 100));
        }

        Page<Game> page = repository.findPage(null, null, PageRequest.of(1, 2, Sort.by("id")));

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getNumber()).isEqualTo(1);
        assertThat(page.getTotalElements()).isEqualTo(5);
        assertThat(page.getTotalPages()).isEqualTo(3);
    }

    @Test
    void findPage_sortsByPriceDescending() {
        givenGame("Дешева", "Шутер", "PC", "100.00");
        givenGame("Дорога", "Шутер", "PC", "900.00");
        givenGame("Середня", "Шутер", "PC", "500.00");

        Page<Game> page = repository.findPage(null, null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));

        assertThat(page.getContent()).extracting(Game::getTitle)
                .containsExactly("Дорога", "Середня", "Дешева");
    }

    @Test
    void findPage_filtersByGenreAndPlatformIgnoringCase() {
        givenGame("Шутер на PC", "Шутер", "PC", "100.00");
        givenGame("Шутер на PS5", "Шутер", "PlayStation 5", "200.00");
        givenGame("Стратегія на PC", "Стратегія", "PC", "300.00");

        Page<Game> byGenre = repository.findPage("шутер", null, PageRequest.of(0, 10));
        Page<Game> byBoth = repository.findPage("ШУТЕР", "pc", PageRequest.of(0, 10));

        assertThat(byGenre.getTotalElements()).isEqualTo(2);
        assertThat(byBoth.getContent()).extracting(Game::getTitle).containsExactly("Шутер на PC");
    }

    @Test
    void findByGenre_derivedQueryIgnoresCase() {
        givenGame("A", "Рольова гра", "PC", "100.00");
        givenGame("B", "Шутер", "PC", "100.00");

        assertThat(repository.findByGenre("рольова гра")).extracting(Game::getTitle).containsExactly("A");
    }

    @Test
    void findBudgetGames_readsViewWithPriceBelow500() {
        givenGame("Дешева", "Шутер", "PC", "249.00");
        givenGame("Межа", "Шутер", "PC", "500.00");
        givenGame("Дорога", "Шутер", "PC", "1299.00");

        List<GameRepository.BudgetGameRow> rows = repository.findBudgetGames();

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).title()).isEqualTo("Дешева");
        assertThat(rows.get(0).price()).isEqualByComparingTo("249.00");
    }

    @Test
    void countByGenreFunction_countsInDatabase() {
        givenGame("A", "Шутер", "PC", "100.00");
        givenGame("B", "Шутер", "PC", "200.00");
        givenGame("C", "Стратегія", "PC", "300.00");

        assertThat(repository.countByGenreFunction("шутер")).isEqualTo(2);
        assertThat(repository.countByGenreFunction("Гонки")).isZero();
    }

    private Game givenDescribed(String title, String description) {
        return repository.save(new Game(null, title, "Студія", new BigDecimal("100.00"),
                2020, "PC", "Шутер", 12, "/covers/test.jpg", description));
    }

    @Test
    void searchFullText_findsByWordFromTitleAndDescription() {
        givenDescribed("Космічна станція", "Виживання на орбіті");
        givenDescribed("Лицарський замок", "Облога фортеці");

        assertThat(repository.searchFullText("космічна")).extracting(Game::getTitle)
                .containsExactly("Космічна станція");
        assertThat(repository.searchFullText("облога")).extracting(Game::getTitle)
                .containsExactly("Лицарський замок");
    }

    @Test
    void searchFullText_matchesWholeWordsNotSubstrings() {
        givenDescribed("Космічна станція", "Виживання на орбіті");

        assertThat(repository.searchFullText("косм")).isEmpty();
    }

    @Test
    void searchFullText_severalWordsNarrowResult() {
        givenDescribed("Космічна станція", "Виживання на орбіті");
        givenDescribed("Космічна одіссея", "Подорож до зірок");

        assertThat(repository.searchFullText("космічна орбіті")).extracting(Game::getTitle)
                .containsExactly("Космічна станція");
    }

    @Test
    void searchFullText_ranksMoreRelevantFirst() {
        givenDescribed("Острів", "Пригода на острові дракон");
        givenDescribed("Дракон", "Дракон охороняє скарб, дракон летить над горами");

        assertThat(repository.searchFullText("дракон")).extracting(Game::getTitle)
                .containsExactly("Дракон", "Острів");
    }

    @Test
    void searchFullText_vectorIsUpdatedOnUpdate() {
        Game game = givenDescribed("Стара назва", "Опис");
        game.setTitle("Нова назва");
        repository.save(game);

        assertThat(repository.searchFullText("нова")).hasSize(1);
        assertThat(repository.searchFullText("стара")).isEmpty();
    }

    @Test
    void deleteById_reportsWhetherSomethingWasDeleted() {
        Game game = givenGame("A", "Шутер", "PC", "100.00");

        assertThat(repository.deleteById(game.getId())).isTrue();
        assertThat(repository.deleteById(game.getId())).isFalse();
    }
}
