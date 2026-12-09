package com.ua.gamestore.config;

import com.ua.gamestore.repository.GameRepository;
import com.ua.gamestore.search.GameSearchIndex;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class SearchIndexRunner implements ApplicationRunner {
    private final GameRepository repository;
    private final GameSearchIndex searchIndex;

    public SearchIndexRunner(GameRepository repository, GameSearchIndex searchIndex) {
        this.repository = repository;
        this.searchIndex = searchIndex;
    }

    @Override
    public void run(ApplicationArguments args) {
        searchIndex.reindexAll(repository.findAll());
    }
}
