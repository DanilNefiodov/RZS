package com.ua.gamestore.search.opensearch;

import com.ua.gamestore.domain.Game;

public record GameDocument(
        String id,
        String title,
        String developer,
        String genre,
        String platform,
        String description
) {
    public static GameDocument from(Game game) {
        return new GameDocument(String.valueOf(game.getId()), game.getTitle(), game.getDeveloper(),
                game.getGenre(), game.getPlatform(), game.getDescription());
    }
}
