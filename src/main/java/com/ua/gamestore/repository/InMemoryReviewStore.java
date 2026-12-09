package com.ua.gamestore.repository;

import com.ua.gamestore.domain.Review;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Repository
@Profile("inmemory")
public class InMemoryReviewStore implements ReviewStore {
    private final Map<String, Review> storage = new ConcurrentHashMap<>();

    @Override
    public List<Review> findByGameNewestFirst(Long gameId) {
        return storage.values().stream()
                .filter(r -> gameId.equals(r.getGameId()))
                .sorted(Comparator.comparing(Review::getCreatedAt).reversed())
                .toList();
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
    public void deleteAll() {
        storage.clear();
    }
}
