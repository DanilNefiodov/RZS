package com.ua.gamestore.exception;

public class ReviewNotFoundException extends RuntimeException {
    public ReviewNotFoundException(String id) {
        super("Відгук з id=" + id + " не знайдено");
    }
}
