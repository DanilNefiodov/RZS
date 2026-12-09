package com.ua.gamestore.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record ReviewRequest(
        @NotBlank(message = "автор обов'язковий")
        String author,

        @Min(value = 1, message = "оцінка від 1 до 5")
        @Max(value = 5, message = "оцінка від 1 до 5")
        int rating,

        @NotBlank(message = "текст відгуку обов'язковий")
        String text
) {
}
