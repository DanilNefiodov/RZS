package com.ua.gamestore.repository.mongo;

import com.ua.gamestore.domain.Review;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ReviewMongoRepository extends MongoRepository<Review, String> {
    List<Review> findByGameIdOrderByCreatedAtDesc(Long gameId);
}
