package com.ua.gamestore.service;

import com.ua.gamestore.web.dto.ReviewDto;
import com.ua.gamestore.web.dto.ReviewRequest;

import java.util.List;

public interface ReviewService {
    List<ReviewDto> findForGame(Long gameId);

    ReviewDto add(Long gameId, ReviewRequest request);
}
