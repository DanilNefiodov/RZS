package com.ua.gamestore.repository.mongo;

import com.ua.gamestore.AbstractIntegrationTest;
import com.ua.gamestore.domain.Reply;
import com.ua.gamestore.domain.Review;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataMongoTest
@Import(MongoReviewStore.class)
@TestMethodOrder(MethodOrderer.Random.class)
class MongoReviewStoreIntegrationTest extends AbstractIntegrationTest {
    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    @Autowired
    private MongoReviewStore store;

    @BeforeEach
    void clean() {
        store.deleteAll();
    }

    private Review review(long gameId, String author, int rating, Instant createdAt) {
        return store.save(new Review(null, gameId, author, rating, "Текст від " + author, createdAt));
    }

    @Test
    void save_assignsIdAndFindByIdReturnsDocument() {
        Review saved = review(1L, "Олена", 5, NOW);

        assertThat(saved.getId()).isNotBlank();
        assertThat(store.findById(saved.getId())).get()
                .extracting(Review::getAuthor, Review::getRating, Review::getCreatedAt)
                .containsExactly("Олена", 5, NOW);
    }

    @Test
    void findByGameNewestFirst_returnsOnlyThatGameSortedByDate() {
        review(1L, "Стара", 4, NOW.minus(2, ChronoUnit.DAYS));
        review(1L, "Нова", 3, NOW);
        review(2L, "Інша гра", 5, NOW);

        assertThat(store.findByGameNewestFirst(1L)).extracting(Review::getAuthor)
                .containsExactly("Нова", "Стара");
    }

    @Test
    void findByGameWithMinRating_filtersByRating() {
        review(1L, "Погано", 2, NOW.minusSeconds(30));
        review(1L, "Добре", 4, NOW.minusSeconds(20));
        review(1L, "Чудово", 5, NOW.minusSeconds(10));

        assertThat(store.findByGameWithMinRating(1L, 4)).extracting(Review::getAuthor)
                .containsExactly("Чудово", "Добре");
    }

    @Test
    void replies_areStoredInsideDocument() {
        Review saved = review(1L, "Олена", 5, NOW);
        saved.getReplies().add(new Reply("Тарас", "Згоден", NOW.plusSeconds(5)));
        saved.getReplies().add(new Reply("Ірина", "А мені не сподобалось", NOW.plusSeconds(10)));
        store.save(saved);

        List<Reply> replies = store.findById(saved.getId()).orElseThrow().getReplies();
        assertThat(replies).extracting(Reply::getAuthor).containsExactly("Тарас", "Ірина");
    }

    @Test
    void findByReplyAuthor_queriesNestedField() {
        Review first = review(1L, "Олена", 5, NOW.minusSeconds(60));
        first.getReplies().add(new Reply("Тарас", "Згоден", NOW));
        store.save(first);
        Review second = review(2L, "Ірина", 4, NOW);
        second.getReplies().add(new Reply("Тарас", "Теж так думаю", NOW));
        store.save(second);
        Review third = review(1L, "Петро", 3, NOW);
        third.getReplies().add(new Reply("Олена", "Ні", NOW));
        store.save(third);

        assertThat(store.findByReplyAuthor("Тарас")).extracting(Review::getAuthor)
                .containsExactly("Ірина", "Олена");
        assertThat(store.findByReplyAuthor("Нікого")).isEmpty();
    }

    @Test
    void deleteById_reportsWhetherDocumentExisted() {
        Review saved = review(1L, "Олена", 5, NOW);

        assertThat(store.deleteById(saved.getId())).isTrue();
        assertThat(store.findById(saved.getId())).isEmpty();
        assertThat(store.deleteById(saved.getId())).isFalse();
    }
}
