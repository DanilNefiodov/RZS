package com.ua.gamestore.repository;

import com.ua.gamestore.domain.Game;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

@Repository
@Profile("inmemory")
public class InMemoryGameRepository implements GameRepository {
    private static final BigDecimal BUDGET_PRICE_LIMIT = new BigDecimal("500");

    private static final Map<String, Function<Game, Comparable<?>>> SORT_KEYS = Map.of(
            "id", Game::getId,
            "title", Game::getTitle,
            "developer", Game::getDeveloper,
            "price", Game::getPrice,
            "releaseYear", Game::getReleaseYear,
            "platform", Game::getPlatform,
            "genre", Game::getGenre,
            "ageRating", Game::getAgeRating);

    private final Map<Long, Game> storage = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public List<Game> findAll() {
        return new ArrayList<>(storage.values());
    }

    @Override
    public List<Game> findByGenre(String genre) {
        return storage.values().stream()
                .filter(g -> genre.equalsIgnoreCase(g.getGenre()))
                .toList();
    }

    @Override
    public Page<Game> findPage(String genre, String platform, Pageable pageable) {
        List<Game> all = storage.values().stream()
                .filter(g -> genre == null || genre.equalsIgnoreCase(g.getGenre()))
                .filter(g -> platform == null || platform.equalsIgnoreCase(g.getPlatform()))
                .sorted(comparatorFor(pageable.getSort()))
                .toList();
        int from = (int) Math.min(pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }

    @Override
    public List<Game> searchFullText(String query) {
        List<String> words = words(query);
        if (words.isEmpty()) {
            return List.of();
        }
        return storage.values().stream()
                .filter(g -> words(g.getTitle() + " " + g.getDescription()).containsAll(words))
                .sorted(Comparator.comparingLong((Game g) -> hits(g, words)).reversed()
                        .thenComparing(Game::getId))
                .toList();
    }

    private static long hits(Game game, List<String> words) {
        return words(game.getTitle() + " " + game.getDescription()).stream()
                .filter(words::contains)
                .count();
    }

    private static List<String> words(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(w -> !w.isBlank())
                .toList();
    }

    @Override
    public List<BudgetGameRow> findBudgetGames() {
        return storage.values().stream()
                .filter(g -> g.getPrice().compareTo(BUDGET_PRICE_LIMIT) < 0)
                .sorted(Comparator.comparing(Game::getPrice).thenComparing(Game::getId))
                .map(g -> new BudgetGameRow(g.getId(), g.getTitle(), g.getPlatform(),
                        g.getPrice(), g.getCoverUrl()))
                .toList();
    }

    @Override
    public long countByGenreFunction(String genre) {
        return storage.values().stream()
                .filter(g -> genre.equalsIgnoreCase(g.getGenre()))
                .count();
    }

    @Override
    public Optional<Game> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public Game save(Game game) {
        if (game.getId() == null) {
            game.setId(sequence.incrementAndGet());
        }
        storage.put(game.getId(), game);
        return game;
    }

    @Override
    public boolean deleteById(Long id) {
        return storage.remove(id) != null;
    }

    @Override
    public void deleteAll() {
        storage.clear();
    }

    private static Comparator<Game> comparatorFor(Sort sort) {
        Comparator<Game> result = (a, b) -> 0;
        for (Sort.Order order : sort) {
            Function<Game, Comparable<?>> key = SORT_KEYS.get(order.getProperty());
            if (key == null) {
                continue;
            }
            Comparator<Game> byKey = (a, b) -> compareNullsLast(key.apply(a), key.apply(b));
            result = result.thenComparing(order.isDescending() ? byKey.reversed() : byKey);
        }
        return result.thenComparing(Game::getId);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int compareNullsLast(Comparable a, Comparable b) {
        if (a == null) {
            return b == null ? 0 : 1;
        }
        if (b == null) {
            return -1;
        }
        return a.compareTo(b);
    }
}
