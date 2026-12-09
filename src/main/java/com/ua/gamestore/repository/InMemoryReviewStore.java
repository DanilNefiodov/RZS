package com.ua.gamestore.repository;

import com.ua.gamestore.domain.Review;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

@Repository
@Profile("inmemory")
public class InMemoryReviewStore implements ReviewStore {
    private final Map<String, Review> storage = new ConcurrentHashMap<>();

    @Override
    public List<Review> findByGameNewestFirst(Long gameId) {
        return newestFirst(r -> gameId.equals(r.getGameId()));
    }

    @Override
    public List<Review> findByGameWithMinRating(Long gameId, int minRating) {
        return newestFirst(r -> gameId.equals(r.getGameId()) && r.getRating() >= minRating);
    }

    @Override
    public List<Review> findByReplyAuthor(String author) {
        return newestFirst(r -> r.getReplies().stream().anyMatch(reply -> author.equals(reply.getAuthor())));
    }

    private List<Review> newestFirst(Predicate<Review> filter) {
        return storage.values().stream()
                .filter(filter)
                .sorted(Comparator.comparing(Review::getCreatedAt).reversed())
                .toList();
    }

    @Override
    public Optional<Review> findById(String id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public Review save(Review review) {
        if (review.getId() == null) {
            review.setId(UUID.randomUUID().toString());
        }
        storage.put(review.getId(), review);
        return review;
    }

    @Override
    public boolean deleteById(String id) {
        return storage.remove(id) != null;
    }

    @Override
    public void deleteAll() {
        storage.clear();
    }
}
