package com.ua.gamestore.search;

import com.ua.gamestore.domain.Game;

import java.util.List;

public interface GameSearchIndex {
    void index(Game game);

    void remove(Long id);

    void reindexAll(List<Game> games);

    List<Long> search(String query);
}
