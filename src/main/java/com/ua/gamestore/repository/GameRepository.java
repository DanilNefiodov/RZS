package com.ua.gamestore.repository;

import com.ua.gamestore.domain.Game;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface GameRepository {
    List<Game> findAll();

    List<Game> findByGenre(String genre);

    Page<Game> findPage(String genre, String platform, Pageable pageable);

    List<Game> searchFullText(String query);

    List<BudgetGameRow> findBudgetGames();

    long countByGenreFunction(String genre);

    Optional<Game> findById(Long id);

    Game save(Game game);

    boolean deleteById(Long id);

    void deleteAll();

    record BudgetGameRow(Long id, String title, String platform, BigDecimal price, String coverUrl) {
    }
}
