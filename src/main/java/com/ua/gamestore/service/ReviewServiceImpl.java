package com.ua.gamestore.service;

import com.ua.gamestore.domain.Review;
import com.ua.gamestore.exception.GameNotFoundException;
import com.ua.gamestore.repository.GameRepository;
import com.ua.gamestore.repository.ReviewStore;
import com.ua.gamestore.web.dto.ReviewDto;
import com.ua.gamestore.web.dto.ReviewRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class ReviewServiceImpl implements ReviewService {
    private final ReviewStore reviews;
    private final GameRepository games;
    private final Clock clock;

    @Autowired
    public ReviewServiceImpl(ReviewStore reviews, GameRepository games) {
        this(reviews, games, Clock.systemUTC());
    }

    ReviewServiceImpl(ReviewStore reviews, GameRepository games, Clock clock) {
        this.reviews = reviews;
        this.games = games;
        this.clock = clock;
    }

    @Override
    public List<ReviewDto> findForGame(Long gameId) {
        requireGame(gameId);
        return reviews.findByGameNewestFirst(gameId).stream()
                .map(ReviewServiceImpl::toDto)
                .toList();
    }

    @Override
    public ReviewDto add(Long gameId, ReviewRequest request) {
        requireGame(gameId);
        Review review = new Review(null, gameId, request.author(), request.rating(),
                request.text(), Instant.now(clock));
        return toDto(reviews.save(review));
    }

    private void requireGame(Long gameId) {
        if (games.findById(gameId).isEmpty()) {
            throw new GameNotFoundException(gameId);
        }
    }

    private static ReviewDto toDto(Review r) {
        return new ReviewDto(r.getId(), r.getGameId(), r.getAuthor(), r.getRating(),
                r.getText(), r.getCreatedAt());
    }
}
