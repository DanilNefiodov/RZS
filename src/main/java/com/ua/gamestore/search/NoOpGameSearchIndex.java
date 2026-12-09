package com.ua.gamestore.search;

import com.ua.gamestore.domain.Game;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "gamestore.opensearch.enabled", havingValue = "false")
public class NoOpGameSearchIndex implements GameSearchIndex {
    @Override
    public void index(Game game) {
    }

    @Override
    public void remove(Long id) {
    }

    @Override
    public void reindexAll(List<Game> games) {
    }

    @Override
    public List<Long> search(String query) {
        return List.of();
    }
}
