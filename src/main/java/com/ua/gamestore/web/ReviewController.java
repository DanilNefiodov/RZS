package com.ua.gamestore.web;

import com.ua.gamestore.service.ReviewService;
import com.ua.gamestore.web.dto.ReplyRequest;
import com.ua.gamestore.web.dto.ReviewDto;
import com.ua.gamestore.web.dto.ReviewRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ReviewController {
    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/api/games/{gameId}/reviews")
    public List<ReviewDto> list(@PathVariable Long gameId,
                                @RequestParam(required = false) Integer minRating) {
        return reviewService.findForGame(gameId, minRating);
    }

    @PostMapping("/api/games/{gameId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto add(@PathVariable Long gameId, @Valid @RequestBody ReviewRequest request) {
        return reviewService.add(gameId, request);
    }

    @GetMapping("/api/reviews")
    public List<ReviewDto> withReplyBy(@RequestParam String replyAuthor) {
        return reviewService.findWithReplyBy(replyAuthor);
    }

    @GetMapping("/api/reviews/{id}")
    public ReviewDto get(@PathVariable String id) {
        return reviewService.findById(id);
    }

    @PostMapping("/api/reviews/{id}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto reply(@PathVariable String id, @Valid @RequestBody ReplyRequest request) {
        return reviewService.addReply(id, request);
    }

    @DeleteMapping("/api/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        reviewService.delete(id);
    }
}
