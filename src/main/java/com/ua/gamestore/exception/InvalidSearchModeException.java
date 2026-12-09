package com.ua.gamestore.exception;

public class InvalidSearchModeException extends RuntimeException {
    public InvalidSearchModeException(String mode) {
        super("Невідомий режим пошуку '" + mode + "'. Дозволені: fts, opensearch");
    }
}
