package com.ua.gamestore.repository;

import com.ua.gamestore.domain.Game;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface GameRepository {
    List<Game> findAll();

    List<Game> findByGenre(String genre);

    Page<Game> findPage(String genre, String platform, Pageable pageable);

    Optional<Game> findById(Long id);

    Game save(Game game);

    boolean deleteById(Long id);

    void deleteAll();
}
