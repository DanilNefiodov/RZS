package com.ua.gamestore.search.opensearch;

import com.ua.gamestore.domain.Game;
import com.ua.gamestore.search.GameSearchIndex;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.opensearch.client.opensearch._types.Refresh;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;

@Component
@ConditionalOnProperty(name = "gamestore.opensearch.enabled", havingValue = "true", matchIfMissing = true)
public class OpenSearchGameIndex implements GameSearchIndex {
    private static final Logger log = LoggerFactory.getLogger(OpenSearchGameIndex.class);

    static final String INDEX = "games";

    private final OpenSearchClient client;

    public OpenSearchGameIndex(OpenSearchClient client) {
        this.client = client;
    }

    private void ensureIndexExists() throws IOException {
        if (!client.indices().exists(e -> e.index(INDEX)).value()) {
            client.indices().create(c -> c.index(INDEX));
            log.info("Створено індекс OpenSearch '{}'", INDEX);
        }
    }

    @Override
    public void index(Game game) {
        GameDocument doc = GameDocument.from(game);
        try {
            client.index(i -> i.index(INDEX).id(doc.id()).document(doc).refresh(Refresh.True));
        } catch (IOException e) {
            throw new UncheckedIOException("Не вдалося заіндексувати гру id=" + game.getId(), e);
        }
    }

    @Override
    public void remove(Long id) {
        try {
            client.delete(d -> d.index(INDEX).id(String.valueOf(id)).refresh(Refresh.True));
        } catch (OpenSearchException e) {
            if (!"index_not_found_exception".equals(e.error().type())) {
                throw e;
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Не вдалося видалити з індексу гру id=" + id, e);
        }
    }

    @Override
    public void reindexAll(List<Game> games) {
        try {
            ensureIndexExists();
        } catch (IOException e) {
            throw new UncheckedIOException("Не вдалося підготувати індекс OpenSearch", e);
        }
        games.forEach(this::index);
        log.info("Заіндексовано ігор у OpenSearch: {}", games.size());
    }

    @Override
    public List<Long> search(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        try {
            SearchResponse<GameDocument> response = client.search(s -> s
                            .index(INDEX)
                            .query(q -> q.bool(b -> b
                                    .should(sh -> sh.matchBoolPrefix(m -> m.field("title").query(query).boost(2.0f)))
                                    .should(sh -> sh.matchBoolPrefix(m -> m.field("description").query(query)))
                                    .should(sh -> sh.matchBoolPrefix(m -> m.field("developer").query(query))))),
                    GameDocument.class);
            return response.hits().hits().stream()
                    .map(Hit::source)
                    .filter(Objects::nonNull)
                    .map(doc -> Long.valueOf(doc.id()))
                    .toList();
        } catch (OpenSearchException e) {
            if ("index_not_found_exception".equals(e.error().type())) {
                return List.of();
            }
            throw e;
        } catch (IOException e) {
            throw new UncheckedIOException("Помилка пошуку в OpenSearch за запитом: " + query, e);
        }
    }
}
