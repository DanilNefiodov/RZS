package com.ua.gamestore.web;

import com.ua.gamestore.AbstractIntegrationTest;
import com.ua.gamestore.domain.Game;
import com.ua.gamestore.domain.Review;
import com.ua.gamestore.repository.GameRepository;
import com.ua.gamestore.repository.ReviewStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.Random.class)
class ReviewApiIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GameRepository games;

    @Autowired
    private ReviewStore reviews;

    @BeforeEach
    void clean() {
        reviews.deleteAll();
        games.deleteAll();
    }

    private long givenGame() {
        return games.save(new Game(null, "Hollow Knight", "Team Cherry", new BigDecimal("349.00"),
                2017, "PC", "Метроїдванія", 7, "/covers/hollow-knight.jpg", "Опис")).getId();
    }

    private void addReview(long gameId, String author, int rating, String text) throws Exception {
        mockMvc.perform(post("/api/games/{id}/reviews", gameId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "author": "%s", "rating": %d, "text": "%s" }
                                """.formatted(author, rating, text)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.gameId").value(gameId));
    }

    @Test
    void add_thenList_roundTrip() throws Exception {
        long id = givenGame();
        addReview(id, "Олена", 5, "Найкраща метроїдванія");

        mockMvc.perform(get("/api/games/{id}/reviews", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].author").value("Олена"))
                .andExpect(jsonPath("$[0].rating").value(5))
                .andExpect(jsonPath("$[0].text").value("Найкраща метроїдванія"));
    }

    @Test
    void list_returnsNewestFirst() throws Exception {
        long id = givenGame();
        Instant now = Instant.now();
        reviews.save(new Review(null, id, "Олена", 5, "Старий відгук", now.minus(2, ChronoUnit.DAYS)));
        reviews.save(new Review(null, id, "Тарас", 4, "Новий відгук", now));
        reviews.save(new Review(null, id, "Ірина", 3, "Середній відгук", now.minus(1, ChronoUnit.DAYS)));

        mockMvc.perform(get("/api/games/{id}/reviews", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].author").value("Тарас"))
                .andExpect(jsonPath("$[1].author").value("Ірина"))
                .andExpect(jsonPath("$[2].author").value("Олена"));
    }

    @Test
    void list_returnsOnlyReviewsOfThatGame() throws Exception {
        long first = givenGame();
        long second = givenGame();
        addReview(first, "Олена", 5, "Чудово");
        addReview(second, "Тарас", 3, "Непогано");

        mockMvc.perform(get("/api/games/{id}/reviews", first))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].author").value("Олена"));
    }

    @Test
    void add_toMissingGame_returns404AndSavesNothing() throws Exception {
        mockMvc.perform(post("/api/games/{id}/reviews", 999999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Олена\", \"rating\": 5, \"text\": \"Текст\" }"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Гру з id=999999 не знайдено"));
    }

    @Test
    void add_withRatingOutOfRange_returns400() throws Exception {
        long id = givenGame();

        mockMvc.perform(post("/api/games/{id}/reviews", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Олена\", \"rating\": 6, \"text\": \"\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.length()").value(2));

        mockMvc.perform(get("/api/games/{id}/reviews", id))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void list_withMinRating_returnsOnlyHighRated() throws Exception {
        long id = givenGame();
        Instant now = Instant.now();
        reviews.save(new Review(null, id, "Олена", 2, "Слабко", now.minusSeconds(20)));
        reviews.save(new Review(null, id, "Тарас", 5, "Шедевр", now));

        mockMvc.perform(get("/api/games/{id}/reviews", id).param("minRating", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].author").value("Тарас"));
    }

    @Test
    void delete_removesReview_thenReturns404() throws Exception {
        long id = givenGame();
        String reviewId = reviews.save(new Review(null, id, "Олена", 5, "Текст", Instant.now())).getId();

        mockMvc.perform(delete("/api/reviews/{id}", reviewId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/games/{id}/reviews", id))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(delete("/api/reviews/{id}", reviewId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Відгук з id=" + reviewId + " не знайдено"));
    }

    @Test
    void reply_isStoredInsideReview() throws Exception {
        long id = givenGame();
        String reviewId = reviews.save(new Review(null, id, "Олена", 5, "Текст", Instant.now())).getId();

        mockMvc.perform(post("/api/reviews/{id}/replies", reviewId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Тарас\", \"text\": \"Згоден\" }"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.replies.length()").value(1))
                .andExpect(jsonPath("$.replies[0].author").value("Тарас"));

        mockMvc.perform(get("/api/reviews/{id}", reviewId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replies[0].text").value("Згоден"));
    }

    @Test
    void reply_toMissingReview_returns404() throws Exception {
        mockMvc.perform(post("/api/reviews/{id}/replies", "missing")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Тарас\", \"text\": \"Згоден\" }"))
                .andExpect(status().isNotFound());
    }

    @Test
    void findByReplyAuthor_returnsReviewsWithHisReplies() throws Exception {
        long id = givenGame();
        String withReply = reviews.save(new Review(null, id, "Олена", 5, "Текст", Instant.now())).getId();
        reviews.save(new Review(null, id, "Ірина", 4, "Без відповідей", Instant.now()));

        mockMvc.perform(post("/api/reviews/{id}/replies", withReply)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Тарас\", \"text\": \"Згоден\" }"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/reviews").param("replyAuthor", "Тарас"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].author").value("Олена"));
    }
}
