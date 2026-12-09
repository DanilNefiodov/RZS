package com.ua.gamestore.repository.mongo;

import com.ua.gamestore.domain.Review;
import com.ua.gamestore.repository.ReviewStore;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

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
    public List<Review> findByGameWithMinRating(Long gameId, int minRating) {
        return mongo.findByGameIdAndRatingGreaterThanEqualOrderByCreatedAtDesc(gameId, minRating);
    }

    @Override
    public List<Review> findByReplyAuthor(String author) {
        return mongo.findByRepliesAuthorOrderByCreatedAtDesc(author);
    }

    @Override
    public Optional<Review> findById(String id) {
        return mongo.findById(id);
    }

    @Override
    public Review save(Review review) {
        return mongo.save(review);
    }

    @Override
    public boolean deleteById(String id) {
        if (!mongo.existsById(id)) {
            return false;
        }
        mongo.deleteById(id);
        return true;
    }

    @Override
    public void deleteAll() {
        mongo.deleteAll();
    }
}
