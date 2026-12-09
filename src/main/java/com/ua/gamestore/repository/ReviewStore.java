package com.ua.gamestore.repository;

import com.ua.gamestore.domain.Review;

import java.util.List;
import java.util.Optional;

public interface ReviewStore {
    List<Review> findByGameNewestFirst(Long gameId);

    List<Review> findByGameWithMinRating(Long gameId, int minRating);

    List<Review> findByReplyAuthor(String author);

    Optional<Review> findById(String id);

    Review save(Review review);

    boolean deleteById(String id);

    void deleteAll();
}
