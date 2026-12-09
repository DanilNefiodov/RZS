package com.ua.gamestore.web.dto;

import java.time.Instant;
import java.util.List;

public record ReviewDto(
        String id,
        Long gameId,
        String author,
        int rating,
        String text,
        Instant createdAt,
        List<ReplyDto> replies
) {
}
