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
}
