package com.ua.gamestore.repository;

import com.ua.gamestore.domain.Review;

import java.util.List;

public interface ReviewStore {
    List<Review> findByGameNewestFirst(Long gameId);

    Review save(Review review);

    void deleteAll();
}
