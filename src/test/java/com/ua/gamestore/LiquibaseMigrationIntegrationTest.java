package com.ua.gamestore;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class LiquibaseMigrationIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void changelog_recordsAllChangeSets() {
        List<String> applied = jdbc.queryForList(
                "SELECT id FROM databasechangelog ORDER BY orderexecuted", String.class);

        assertThat(applied).containsExactly(
                "001-create-games",
                "002-seed-games",
                "003-create-budget-games-view",
                "003-create-count-games-by-genre-function",
                "004-seed-more-games",
                "005-fts-search-vector");
    }

    @Test
    void migration_addsSearchVectorWithGinIndexAndTrigger() {
        assertThat(count("SELECT count(*) FROM information_schema.columns "
                + "WHERE table_name = 'games' AND column_name = 'search_vector'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM pg_indexes "
                + "WHERE indexname = 'idx_games_search_vector' AND indexdef LIKE '%gin%'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM pg_trigger WHERE tgname = 'trg_games_search_vector'"))
                .isEqualTo(1);
    }

    @Test
    void migration_createsTableViewAndFunction() {
        assertThat(count("SELECT count(*) FROM information_schema.tables "
                + "WHERE table_schema = 'public' AND table_name = 'games'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM information_schema.views "
                + "WHERE table_schema = 'public' AND table_name = 'budget_games'")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM pg_proc WHERE proname = 'count_games_by_genre'"))
                .isEqualTo(1);
    }

    private Integer count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }
}
