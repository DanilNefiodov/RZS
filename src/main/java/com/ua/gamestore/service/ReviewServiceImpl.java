package com.ua.gamestore.service;

import com.ua.gamestore.domain.Reply;
import com.ua.gamestore.domain.Review;
import com.ua.gamestore.exception.GameNotFoundException;
import com.ua.gamestore.exception.ReviewNotFoundException;
import com.ua.gamestore.repository.GameRepository;
import com.ua.gamestore.repository.ReviewStore;
import com.ua.gamestore.web.dto.ReplyDto;
import com.ua.gamestore.web.dto.ReplyRequest;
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
    public List<ReviewDto> findForGame(Long gameId, Integer minRating) {
        requireGame(gameId);
        List<Review> found = minRating == null
                ? reviews.findByGameNewestFirst(gameId)
                : reviews.findByGameWithMinRating(gameId, minRating);
        return found.stream().map(ReviewServiceImpl::toDto).toList();
    }

    @Override
    public ReviewDto add(Long gameId, ReviewRequest request) {
        requireGame(gameId);
        Review review = new Review(null, gameId, request.author(), request.rating(),
                request.text(), Instant.now(clock));
        return toDto(reviews.save(review));
    }

    @Override
    public ReviewDto findById(String id) {
        return toDto(requireReview(id));
    }

    @Override
    public ReviewDto addReply(String reviewId, ReplyRequest request) {
        Review review = requireReview(reviewId);
        review.getReplies().add(new Reply(request.author(), request.text(), Instant.now(clock)));
        return toDto(reviews.save(review));
    }

    @Override
    public List<ReviewDto> findWithReplyBy(String author) {
        return reviews.findByReplyAuthor(author).stream().map(ReviewServiceImpl::toDto).toList();
    }

    @Override
    public void delete(String id) {
        if (!reviews.deleteById(id)) {
            throw new ReviewNotFoundException(id);
        }
    }

    private void requireGame(Long gameId) {
        if (games.findById(gameId).isEmpty()) {
            throw new GameNotFoundException(gameId);
        }
    }

    private Review requireReview(String id) {
        return reviews.findById(id).orElseThrow(() -> new ReviewNotFoundException(id));
    }

    private static ReviewDto toDto(Review r) {
        List<ReplyDto> replies = r.getReplies().stream()
                .map(reply -> new ReplyDto(reply.getAuthor(), reply.getText(), reply.getCreatedAt()))
                .toList();
        return new ReviewDto(r.getId(), r.getGameId(), r.getAuthor(), r.getRating(),
                r.getText(), r.getCreatedAt(), replies);
    }
}
