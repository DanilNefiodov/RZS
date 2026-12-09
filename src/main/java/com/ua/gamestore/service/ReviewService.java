package com.ua.gamestore.service;

import com.ua.gamestore.web.dto.ReplyRequest;
import com.ua.gamestore.web.dto.ReviewDto;
import com.ua.gamestore.web.dto.ReviewRequest;

import java.util.List;

public interface ReviewService {
    List<ReviewDto> findForGame(Long gameId, Integer minRating);

    ReviewDto add(Long gameId, ReviewRequest request);

    ReviewDto findById(String id);

    ReviewDto addReply(String reviewId, ReplyRequest request);

    List<ReviewDto> findWithReplyBy(String author);

    void delete(String id);
}
