package com.ua.gamestore.repository.mongo;

import com.ua.gamestore.domain.Review;
import com.ua.gamestore.repository.ReviewStore;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@Profile("!inmemory")
public class MongoReviewStore implements ReviewStore {
    private final ReviewMongoRepository mongo;

    public MongoReviewStore(ReviewMongoRepository mongo) {
        this.mongo = mongo;
    }

    @Override
    public List<Review> findByGameNewestFirst(Long gameId) {
        return mongo.findByGameIdOrderByCreatedAtDesc(gameId);
    }

    @Override
    public Review save(Review review) {
        return mongo.save(review);
    }

    @Override
    public void deleteAll() {
        mongo.deleteAll();
    }
}
