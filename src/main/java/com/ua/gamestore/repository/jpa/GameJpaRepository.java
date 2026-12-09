package com.ua.gamestore.repository.jpa;

import com.ua.gamestore.domain.Game;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface GameJpaRepository extends JpaRepository<Game, Long> {
    List<Game> findByGenreIgnoreCase(String genre, Sort sort);

    @Query(value = """
            SELECT g FROM Game g
            WHERE (:genre IS NULL OR LOWER(g.genre) = CAST(:genre AS string))
              AND (:platform IS NULL OR LOWER(g.platform) = CAST(:platform AS string))
            """,
            countQuery = """
            SELECT count(g) FROM Game g
            WHERE (:genre IS NULL OR LOWER(g.genre) = CAST(:genre AS string))
              AND (:platform IS NULL OR LOWER(g.platform) = CAST(:platform AS string))
            """)
    Page<Game> search(@Param("genre") String genre,
                      @Param("platform") String platform,
                      Pageable pageable);

    @Query(value = """
            SELECT * FROM games
            WHERE search_vector @@ plainto_tsquery('simple', :q)
            ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
            """, nativeQuery = true)
    List<Game> searchFullText(@Param("q") String q);

    @Query(value = "SELECT id, title, platform, price, cover_url FROM budget_games ORDER BY price, id",
            nativeQuery = true)
    List<Object[]> findBudgetGamesView();

    @Query(value = "SELECT count_games_by_genre(:genre)", nativeQuery = true)
    long countByGenreFunction(@Param("genre") String genre);
}
