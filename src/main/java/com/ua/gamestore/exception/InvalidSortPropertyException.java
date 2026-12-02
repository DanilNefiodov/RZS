package com.ua.gamestore.exception;

import java.util.Collection;

public class InvalidSortPropertyException extends RuntimeException {
    public InvalidSortPropertyException(String property, Collection<String> allowed) {
        super("Неможливо сортувати за полем '" + property + "'. Дозволені поля: "
                + String.join(", ", allowed));
    }
}
