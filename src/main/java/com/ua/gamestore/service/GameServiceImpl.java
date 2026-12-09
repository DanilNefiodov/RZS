package com.ua.gamestore.service;

import com.ua.gamestore.domain.Game;
import com.ua.gamestore.exception.GameNotFoundException;
import com.ua.gamestore.exception.InvalidSortPropertyException;
import com.ua.gamestore.repository.GameRepository;
import com.ua.gamestore.search.GameSearchIndex;
import com.ua.gamestore.service.mapper.GameMapper;
import com.ua.gamestore.web.dto.GameCardDto;
import com.ua.gamestore.web.dto.GameDetailDto;
import com.ua.gamestore.web.dto.GameRequest;
import com.ua.gamestore.web.dto.GenreCountDto;
import com.ua.gamestore.web.dto.PageDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class GameServiceImpl implements GameService {
    static final List<String> SORTABLE_FIELDS = List.of(
            "id", "title", "developer", "price", "releaseYear", "platform", "genre", "ageRating");

    private final GameRepository repository;
    private final GameMapper mapper;
    private final GameSearchIndex searchIndex;

    public GameServiceImpl(GameRepository repository, GameMapper mapper, GameSearchIndex searchIndex) {
        this.repository = repository;
        this.mapper = mapper;
        this.searchIndex = searchIndex;
    }

    @Override
    public List<GameCardDto> findAll(String genre) {
        List<Game> games = (genre == null || genre.isBlank())
                ? repository.findAll()
                : repository.findByGenre(genre);
        return games.stream()
                .map(mapper::toCard)
                .toList();
    }

    @Override
    public PageDto<GameCardDto> findPage(String genre, String platform, Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new InvalidSortPropertyException(order.getProperty(), SORTABLE_FIELDS);
            }
        }
        Sort sort = pageable.getSort().getOrderFor("id") == null
                ? pageable.getSort().and(Sort.by("id"))
                : pageable.getSort();
        Pageable stable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);

        Page<Game> page = repository.findPage(blankToNull(genre), blankToNull(platform), stable);
        List<GameCardDto> content = page.getContent().stream()
                .map(mapper::toCard)
                .toList();
        return new PageDto<>(content, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    public List<GameCardDto> search(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return repository.searchFullText(query.trim()).stream()
                .map(mapper::toCard)
                .toList();
    }

    @Override
    public List<GameCardDto> searchExternal(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return searchIndex.search(query.trim()).stream()
                .map(repository::findById)
                .flatMap(Optional::stream)
                .map(mapper::toCard)
                .toList();
    }

    @Override
    public List<GameCardDto> findBudget() {
        return repository.findBudgetGames().stream()
                .map(r -> new GameCardDto(r.id(), r.title(), r.platform(), r.price(), r.coverUrl()))
                .toList();
    }

    @Override
    public GenreCountDto countByGenre(String genre) {
        return new GenreCountDto(genre, repository.countByGenreFunction(genre));
    }

    @Override
    public GameDetailDto findById(Long id) {
        Game game = repository.findById(id)
                .orElseThrow(() -> new GameNotFoundException(id));
        return mapper.toDetail(game);
    }

    @Override
    public GameDetailDto create(GameRequest request) {
        Game game = mapper.toDomain(request);
        game.setId(null);
        Game saved = repository.save(game);
        searchIndex.index(saved);
        return mapper.toDetail(saved);
    }

    @Override
    public GameDetailDto update(Long id, GameRequest request) {
        repository.findById(id)
                .orElseThrow(() -> new GameNotFoundException(id));
        Game game = mapper.toDomain(request);
        game.setId(id);
        Game saved = repository.save(game);
        searchIndex.index(saved);
        return mapper.toDetail(saved);
    }

    @Override
    public void delete(Long id) {
        if (!repository.deleteById(id)) {
            throw new GameNotFoundException(id);
        }
        searchIndex.remove(id);
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
