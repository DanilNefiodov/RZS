package com.ua.gamestore.service;

import com.ua.gamestore.web.dto.GameCardDto;
import com.ua.gamestore.web.dto.GameDetailDto;
import com.ua.gamestore.web.dto.GameRequest;
import com.ua.gamestore.web.dto.GenreCountDto;
import com.ua.gamestore.web.dto.PageDto;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface GameService {
    List<GameCardDto> findAll(String genre);

    PageDto<GameCardDto> findPage(String genre, String platform, Pageable pageable);

    List<GameCardDto> search(String query);

    List<GameCardDto> searchExternal(String query);

    List<GameCardDto> findBudget();

    GenreCountDto countByGenre(String genre);

    GameDetailDto findById(Long id);

    GameDetailDto create(GameRequest request);

    GameDetailDto update(Long id, GameRequest request);

    void delete(Long id);
}
