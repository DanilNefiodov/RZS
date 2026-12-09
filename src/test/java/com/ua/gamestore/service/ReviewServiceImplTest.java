package com.ua.gamestore.service;

import com.ua.gamestore.domain.Game;
import com.ua.gamestore.domain.Review;
import com.ua.gamestore.exception.GameNotFoundException;
import com.ua.gamestore.exception.ReviewNotFoundException;
import com.ua.gamestore.repository.GameRepository;
import com.ua.gamestore.repository.ReviewStore;
import com.ua.gamestore.web.dto.ReplyDto;
import com.ua.gamestore.web.dto.ReplyRequest;
import com.ua.gamestore.web.dto.ReviewDto;
import com.ua.gamestore.web.dto.ReviewRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReviewServiceImplTest {
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final ReviewStore reviews = mock(ReviewStore.class);
    private final GameRepository games = mock(GameRepository.class);
    private final ReviewService service =
            new ReviewServiceImpl(reviews, games, Clock.fixed(NOW, ZoneOffset.UTC));

    private void gameExists(long id) {
        when(games.findById(id)).thenReturn(Optional.of(new Game(id, "Portal 2", "Valve",
                new BigDecimal("249.00"), 2011, "PC", "Головоломка", 12, "/c.jpg", "Опис")));
    }

    @Test
    void add_savesReviewWithGameIdAndCurrentTime() {
        gameExists(5L);
        when(reviews.save(any(Review.class))).thenAnswer(inv -> {
            Review r = inv.getArgument(0);
            r.setId("abc");
            return r;
        });

        ReviewDto dto = service.add(5L, new ReviewRequest("Олена", 5, "Шедевр"));

        ArgumentCaptor<Review> saved = ArgumentCaptor.forClass(Review.class);
        verify(reviews).save(saved.capture());
        assertThat(saved.getValue().getGameId()).isEqualTo(5L);
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(dto).isEqualTo(new ReviewDto("abc", 5L, "Олена", 5, "Шедевр", NOW, List.of()));
    }

    @Test
    void add_toMissingGame_throwsAndSavesNothing() {
        when(games.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.add(9L, new ReviewRequest("Олена", 5, "Текст")))
                .isInstanceOf(GameNotFoundException.class);
        verify(reviews, never()).save(any());
    }

    @Test
    void findForGame_mapsReviewsInStoreOrder() {
        gameExists(5L);
        when(reviews.findByGameNewestFirst(5L)).thenReturn(List.of(
                new Review("2", 5L, "Тарас", 4, "Новий", NOW),
                new Review("1", 5L, "Олена", 5, "Старий", NOW.minusSeconds(60))));

        assertThat(service.findForGame(5L, null)).extracting(ReviewDto::author)
                .containsExactly("Тарас", "Олена");
    }

    @Test
    void findForGame_withMinRating_usesRatingQuery() {
        gameExists(5L);
        when(reviews.findByGameWithMinRating(5L, 4)).thenReturn(List.of(
                new Review("2", 5L, "Тарас", 5, "Шедевр", NOW)));

        assertThat(service.findForGame(5L, 4)).extracting(ReviewDto::author).containsExactly("Тарас");
        verify(reviews, never()).findByGameNewestFirst(any());
    }

    @Test
    void findForGame_missingGame_throws() {
        when(games.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findForGame(9L, null)).isInstanceOf(GameNotFoundException.class);
    }

    @Test
    void addReply_appendsReplyAndSavesWholeDocument() {
        Review review = new Review("abc", 5L, "Олена", 5, "Шедевр", NOW.minusSeconds(60));
        when(reviews.findById("abc")).thenReturn(Optional.of(review));
        when(reviews.save(review)).thenReturn(review);

        ReviewDto dto = service.addReply("abc", new ReplyRequest("Тарас", "Згоден"));

        assertThat(dto.replies()).containsExactly(new ReplyDto("Тарас", "Згоден", NOW));
        verify(reviews).save(review);
    }

    @Test
    void addReply_missingReview_throws() {
        when(reviews.findById("nope")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addReply("nope", new ReplyRequest("Тарас", "Згоден")))
                .isInstanceOf(ReviewNotFoundException.class)
                .hasMessage("Відгук з id=nope не знайдено");
    }

    @Test
    void delete_missingReview_throws() {
        when(reviews.deleteById("nope")).thenReturn(false);

        assertThatThrownBy(() -> service.delete("nope")).isInstanceOf(ReviewNotFoundException.class);
    }

    @Test
    void delete_existingReview_succeeds() {
        when(reviews.deleteById("abc")).thenReturn(true);

        service.delete("abc");

        verify(reviews).deleteById("abc");
    }
}
