package com.ua.gamestore.web;

import com.ua.gamestore.exception.GameNotFoundException;
import com.ua.gamestore.exception.ReviewNotFoundException;
import com.ua.gamestore.service.ReviewService;
import com.ua.gamestore.web.dto.ReplyDto;
import com.ua.gamestore.web.dto.ReplyRequest;
import com.ua.gamestore.web.dto.ReviewDto;
import com.ua.gamestore.web.dto.ReviewRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReviewController.class)
class ReviewControllerTest {
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReviewService reviewService;

    private static ReviewDto dto() {
        return new ReviewDto("abc", 5L, "Олена", 5, "Шедевр", NOW, List.of());
    }

    @Test
    void list_returnsReviews() throws Exception {
        when(reviewService.findForGame(5L, null)).thenReturn(List.of(dto()));

        mockMvc.perform(get("/api/games/5/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("abc"))
                .andExpect(jsonPath("$[0].rating").value(5));
    }

    @Test
    void list_passesMinRating() throws Exception {
        when(reviewService.findForGame(5L, 4)).thenReturn(List.of(dto()));

        mockMvc.perform(get("/api/games/5/reviews").param("minRating", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void add_valid_returns201() throws Exception {
        when(reviewService.add(eq(5L), any(ReviewRequest.class))).thenReturn(dto());

        mockMvc.perform(post("/api/games/5/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Олена\", \"rating\": 5, \"text\": \"Шедевр\" }"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("abc"));
    }

    @Test
    void add_invalid_returns400WithDetails() throws Exception {
        mockMvc.perform(post("/api/games/5/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"\", \"rating\": 0, \"text\": \"\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasItems(
                        "author: автор обов'язковий",
                        "rating: оцінка від 1 до 5",
                        "text: текст відгуку обов'язковий")));
        verifyNoInteractions(reviewService);
    }

    @Test
    void add_toMissingGame_returns404() throws Exception {
        when(reviewService.add(eq(9L), any(ReviewRequest.class))).thenThrow(new GameNotFoundException(9L));

        mockMvc.perform(post("/api/games/9/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Олена\", \"rating\": 5, \"text\": \"Текст\" }"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void reply_valid_returns201WithReplies() throws Exception {
        when(reviewService.addReply(eq("abc"), any(ReplyRequest.class))).thenReturn(
                new ReviewDto("abc", 5L, "Олена", 5, "Шедевр", NOW, List.of(new ReplyDto("Тарас", "Згоден", NOW))));

        mockMvc.perform(post("/api/reviews/abc/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Тарас\", \"text\": \"Згоден\" }"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.replies[0].author").value("Тарас"));
    }

    @Test
    void reply_blankText_returns400() throws Exception {
        mockMvc.perform(post("/api/reviews/abc/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Тарас\", \"text\": \" \" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]").value("text: текст відповіді обов'язковий"));
        verifyNoInteractions(reviewService);
    }

    @Test
    void withReplyBy_requiresAuthorParam() throws Exception {
        mockMvc.perform(get("/api/reviews"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void delete_existing_returns204() throws Exception {
        mockMvc.perform(delete("/api/reviews/abc"))
                .andExpect(status().isNoContent());
        verify(reviewService).delete("abc");
    }

    @Test
    void delete_missing_returns404() throws Exception {
        doThrow(new ReviewNotFoundException("nope")).when(reviewService).delete("nope");

        mockMvc.perform(delete("/api/reviews/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Відгук з id=nope не знайдено"));
    }
}
