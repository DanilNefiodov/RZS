package com.ua.gamestore.repository.jpa;

import com.ua.gamestore.domain.Game;
import com.ua.gamestore.repository.GameRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
@Primary
@Profile("!inmemory")
public class JpaGameRepositoryAdapter implements GameRepository {
    private static final Sort BY_ID = Sort.by("id");

    private final GameJpaRepository jpa;

    public JpaGameRepositoryAdapter(GameJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Game> findAll() {
        return jpa.findAll(BY_ID);
    }

    @Override
    public List<Game> findByGenre(String genre) {
        return jpa.findByGenreIgnoreCase(genre, BY_ID);
    }

    @Override
    public Page<Game> findPage(String genre, String platform, Pageable pageable) {
        return jpa.search(lower(genre), lower(platform), pageable);
    }

    @Override
    public List<Game> searchFullText(String query) {
        return jpa.searchFullText(query);
    }

    @Override
    public List<BudgetGameRow> findBudgetGames() {
        return jpa.findBudgetGamesView().stream()
                .map(r -> new BudgetGameRow(
                        ((Number) r[0]).longValue(),
                        (String) r[1],
                        (String) r[2],
                        (BigDecimal) r[3],
                        (String) r[4]))
                .toList();
    }

    @Override
    public long countByGenreFunction(String genre) {
        return jpa.countByGenreFunction(genre);
    }

    @Override
    public Optional<Game> findById(Long id) {
        return jpa.findById(id);
    }

    @Override
    public Game save(Game game) {
        return jpa.save(game);
    }

    @Override
    public boolean deleteById(Long id) {
        if (!jpa.existsById(id)) {
            return false;
        }
        jpa.deleteById(id);
        return true;
    }

    @Override
    public void deleteAll() {
        jpa.deleteAllInBatch();
    }

    private static String lower(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }
}
