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
import com.ua.gamestore.web.dto.PageDto;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GameServiceImplTest {
    private final GameRepository repository = mock(GameRepository.class);
    private final GameMapper mapper = new GameMapper();
    private final GameSearchIndex searchIndex = mock(GameSearchIndex.class);
    private final GameService service = new GameServiceImpl(repository, mapper, searchIndex);

    private Game sampleGame() {
        return new Game(1L, "S.T.A.L.K.E.R. 2: Heart of Chornobyl", "GSC Game World",
                new BigDecimal("1299.00"), 2024, "PC", "Шутер", 18,
                "/covers/stalker-2.jpg", "Опис");
    }

    private GameRequest sampleRequest() {
        return new GameRequest("Hollow Knight", "Team Cherry", new BigDecimal("349.00"),
                2017, "Nintendo Switch", "Метроїдванія", 7,
                "/covers/hollow-knight.jpg", "Опис");
    }

    @Test
    void findAll_withoutGenre_returnsAllGamesAsCards() {
        when(repository.findAll()).thenReturn(List.of(sampleGame()));

        List<GameCardDto> cards = service.findAll(null);

        assertThat(cards).hasSize(1);
        assertThat(cards.get(0).title()).isEqualTo("S.T.A.L.K.E.R. 2: Heart of Chornobyl");
        assertThat(cards.get(0).platform()).isEqualTo("PC");
        verify(repository, never()).findByGenre(any());
    }

    @Test
    void findAll_withBlankGenre_isTreatedAsNoFilter() {
        when(repository.findAll()).thenReturn(List.of(sampleGame()));

        assertThat(service.findAll("  ")).hasSize(1);
        verify(repository).findAll();
        verify(repository, never()).findByGenre(any());
    }

    @Test
    void findAll_withGenre_usesFilter() {
        when(repository.findByGenre("Шутер")).thenReturn(List.of(sampleGame()));

        List<GameCardDto> cards = service.findAll("Шутер");

        assertThat(cards).hasSize(1);
        verify(repository).findByGenre("Шутер");
        verify(repository, never()).findAll();
    }

    @Test
    void findById_returnsDetails() {
        when(repository.findById(1L)).thenReturn(Optional.of(sampleGame()));

        GameDetailDto dto = service.findById(1L);

        assertThat(dto.id()).isEqualTo(1L);
        assertThat(dto.developer()).isEqualTo("GSC Game World");
        assertThat(dto.ageRating()).isEqualTo(18);
    }

    @Test
    void findById_throwsWhenNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(GameNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void create_savesWithoutIdAndReturnsAssignedId() {
        when(repository.save(any(Game.class))).thenAnswer(invocation -> {
            Game g = invocation.getArgument(0);
            g.setId(6L);
            return g;
        });

        GameDetailDto created = service.create(sampleRequest());

        ArgumentCaptor<Game> saved = ArgumentCaptor.forClass(Game.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getTitle()).isEqualTo("Hollow Knight");
        assertThat(created.id()).isEqualTo(6L);
        assertThat(created.title()).isEqualTo("Hollow Knight");
    }

    @Test
    void update_existing_keepsIdAndSavesNewData() {
        when(repository.findById(1L)).thenReturn(Optional.of(sampleGame()));
        when(repository.save(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GameDetailDto updated = service.update(1L, sampleRequest());

        assertThat(updated.id()).isEqualTo(1L);
        assertThat(updated.title()).isEqualTo("Hollow Knight");
    }

    @Test
    void update_missing_throwsAndDoesNotSave() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(999L, sampleRequest()))
                .isInstanceOf(GameNotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void delete_existing_removesFromRepository() {
        when(repository.deleteById(1L)).thenReturn(true);

        service.delete(1L);

        verify(repository).deleteById(1L);
    }

    @Test
    void delete_missing_throws() {
        when(repository.deleteById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(999L))
                .isInstanceOf(GameNotFoundException.class);
    }

    @Test
    void findPage_mapsPageToPageDtoWithMetadata() {
        when(repository.findPage(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(sampleGame()), PageRequest.of(1, 1), 3));

        PageDto<GameCardDto> page = service.findPage(null, null, PageRequest.of(1, 1));

        assertThat(page.content()).extracting(GameCardDto::title)
                .containsExactly("S.T.A.L.K.E.R. 2: Heart of Chornobyl");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(1);
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(3);
    }

    @Test
    void findPage_blankFiltersBecomeNull_andIdIsAddedAsTieBreaker() {
        when(repository.findPage(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.findPage("  ", "", PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findPage(isNull(), isNull(), pageable.capture());
        assertThat(pageable.getValue().getSort())
                .containsExactly(Sort.Order.desc("price"), Sort.Order.asc("id"));
    }

    @Test
    void findPage_passesFiltersToRepository() {
        when(repository.findPage(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.findPage("Шутер", "PC", PageRequest.of(0, 10));

        verify(repository).findPage(eq("Шутер"), eq("PC"), any(Pageable.class));
    }

    @Test
    void findPage_unknownSortField_throwsAndDoesNotQuery() {
        assertThatThrownBy(() -> service.findPage(null, null, PageRequest.of(0, 10, Sort.by("foo"))))
                .isInstanceOf(InvalidSortPropertyException.class)
                .hasMessageContaining("foo");
        verifyNoInteractions(repository);
    }

    @Test
    void search_blankQuery_returnsEmptyWithoutQuerying() {
        assertThat(service.search("   ")).isEmpty();
        assertThat(service.search(null)).isEmpty();
        verifyNoInteractions(repository);
    }

    @Test
    void search_trimsQueryAndMapsGamesToCards() {
        when(repository.searchFullText("сталкер")).thenReturn(List.of(sampleGame()));

        List<GameCardDto> cards = service.search("  сталкер ");

        assertThat(cards).extracting(GameCardDto::title)
                .containsExactly("S.T.A.L.K.E.R. 2: Heart of Chornobyl");
    }

    @Test
    void searchExternal_keepsEngineOrderAndSkipsMissingGames() {
        Game portal = new Game(5L, "Portal 2", "Valve", new BigDecimal("249.00"), 2011,
                "PC", "Головоломка", 12, "/covers/portal-2.jpg", "Опис");
        when(searchIndex.search("valve")).thenReturn(List.of(5L, 99L, 1L));
        when(repository.findById(5L)).thenReturn(Optional.of(portal));
        when(repository.findById(99L)).thenReturn(Optional.empty());
        when(repository.findById(1L)).thenReturn(Optional.of(sampleGame()));

        assertThat(service.searchExternal(" valve ")).extracting(GameCardDto::id)
                .containsExactly(5L, 1L);
    }

    @Test
    void searchExternal_blankQuery_doesNotCallEngine() {
        assertThat(service.searchExternal(" ")).isEmpty();
        verifyNoInteractions(searchIndex);
    }

    @Test
    void create_indexesSavedGame() {
        Game saved = sampleGame();
        when(repository.save(any(Game.class))).thenReturn(saved);

        service.create(sampleRequest());

        verify(searchIndex).index(saved);
    }

    @Test
    void update_reindexesGame() {
        Game saved = sampleGame();
        when(repository.findById(1L)).thenReturn(Optional.of(saved));
        when(repository.save(any(Game.class))).thenReturn(saved);

        service.update(1L, sampleRequest());

        verify(searchIndex).index(saved);
    }

    @Test
    void delete_removesFromIndex_onlyWhenDeleted() {
        when(repository.deleteById(1L)).thenReturn(true);
        when(repository.deleteById(2L)).thenReturn(false);

        service.delete(1L);
        assertThatThrownBy(() -> service.delete(2L)).isInstanceOf(GameNotFoundException.class);

        verify(searchIndex).remove(1L);
        verify(searchIndex, never()).remove(2L);
    }

    @Test
    void findBudget_mapsViewRowsToCards() {
        when(repository.findBudgetGames()).thenReturn(List.of(new GameRepository.BudgetGameRow(
                5L, "Portal 2", "PC", new BigDecimal("249.00"), "/covers/portal-2.jpg")));

        List<GameCardDto> cards = service.findBudget();

        assertThat(cards).containsExactly(new GameCardDto(
                5L, "Portal 2", "PC", new BigDecimal("249.00"), "/covers/portal-2.jpg"));
    }

    @Test
    void countByGenre_returnsFunctionResult() {
        when(repository.countByGenreFunction("Шутер")).thenReturn(4L);

        assertThat(service.countByGenre("Шутер").count()).isEqualTo(4L);
    }
}
