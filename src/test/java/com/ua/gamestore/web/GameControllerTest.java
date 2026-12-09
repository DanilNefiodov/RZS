package com.ua.gamestore.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.gamestore.exception.GameNotFoundException;
import com.ua.gamestore.exception.InvalidSortPropertyException;
import com.ua.gamestore.service.GameService;
import com.ua.gamestore.web.dto.GameCardDto;
import com.ua.gamestore.web.dto.GameDetailDto;
import com.ua.gamestore.web.dto.GameRequest;
import com.ua.gamestore.web.dto.GenreCountDto;
import com.ua.gamestore.web.dto.PageDto;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GameController.class)
class GameControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private GameService gameService;

    private GameDetailDto sampleDetail(long id) {
        return new GameDetailDto(id, "Hollow Knight", "Team Cherry", new BigDecimal("349.00"),
                2017, "Nintendo Switch", "Метроїдванія", 7, "/covers/hollow-knight.jpg", "Опис");
    }

    private String validBody() throws Exception {
        return objectMapper.writeValueAsString(new GameRequest("Hollow Knight", "Team Cherry",
                new BigDecimal("349.00"), 2017, "Nintendo Switch", "Метроїдванія", 7,
                "/covers/hollow-knight.jpg", "Опис"));
    }

    private static final String INVALID_BODY = """
            { "title": "", "developer": "Team Cherry", "price": -10,
              "platform": "PC", "genre": "", "ageRating": 21 }
            """;

    @Test
    void list_returnsCards() throws Exception {
        when(gameService.findAll(null)).thenReturn(List.of(
                new GameCardDto(1L, "Minecraft", "Xbox Series X|S", new BigDecimal("799.00"), "/covers/minecraft.jpg")));

        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Minecraft"))
                .andExpect(jsonPath("$[0].platform").value("Xbox Series X|S"));
    }

    @Test
    void list_withGenre_passesFilterToService() throws Exception {
        when(gameService.findAll("Шутер")).thenReturn(List.of());

        mockMvc.perform(get("/api/games").param("genre", "Шутер"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        verify(gameService).findAll("Шутер");
    }

    @Test
    void getOne_returnsDetails() throws Exception {
        when(gameService.findById(6L)).thenReturn(sampleDetail(6L));

        mockMvc.perform(get("/api/games/6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.developer").value("Team Cherry"))
                .andExpect(jsonPath("$.ageRating").value(7));
    }

    @Test
    void getOne_missing_returns404WithErrorBody() throws Exception {
        when(gameService.findById(999L)).thenThrow(new GameNotFoundException(999L));

        mockMvc.perform(get("/api/games/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Гру з id=999 не знайдено"))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void getOne_notANumber_returns400WithErrorBody() throws Exception {
        mockMvc.perform(get("/api/games/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"));
        verifyNoInteractions(gameService);
    }

    @Test
    void create_valid_returns201() throws Exception {
        when(gameService.create(any(GameRequest.class))).thenReturn(sampleDetail(6L));

        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.title").value("Hollow Knight"));
    }

    @Test
    void create_invalid_returns400WithDetailsAndDoesNotCallService() throws Exception {
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Помилка валідації вхідних даних"))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.details.length()").value(4))
                .andExpect(jsonPath("$.details", hasItems(
                        "title: назва обов'язкова",
                        "price: ціна має бути додатною")));
        verifyNoInteractions(gameService);
    }

    @Test
    void create_brokenJson_returns400WithErrorBody() throws Exception {
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"title\": \"Hollow Knight\", \"price\": \"дешево\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Некоректне тіло запиту: очікується JSON гри"));
        verifyNoInteractions(gameService);
    }

    @Test
    void update_returns200() throws Exception {
        when(gameService.update(eq(2L), any(GameRequest.class))).thenReturn(sampleDetail(2L));

        mockMvc.perform(put("/api/games/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2));
    }

    @Test
    void update_missing_returns404WithErrorBody() throws Exception {
        when(gameService.update(eq(999L), any(GameRequest.class)))
                .thenThrow(new GameNotFoundException(999L));

        mockMvc.perform(put("/api/games/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void update_invalid_returns400() throws Exception {
        mockMvc.perform(put("/api/games/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details").isArray());
        verifyNoInteractions(gameService);
    }

    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/api/games/1"))
                .andExpect(status().isNoContent());
        verify(gameService).delete(1L);
    }

    @Test
    void delete_missing_returns404WithErrorBody() throws Exception {
        doThrow(new GameNotFoundException(999L)).when(gameService).delete(999L);

        mockMvc.perform(delete("/api/games/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Гру з id=999 не знайдено"));
    }

    @Test
    void page_buildsPageableFromParams_andReturnsPageDto() throws Exception {
        when(gameService.findPage(eq("Шутер"), isNull(), any(Pageable.class))).thenReturn(new PageDto<>(
                List.of(new GameCardDto(3L, "Metro Exodus", "PlayStation 5", new BigDecimal("649.00"), "/c.jpg")),
                1, 2, 5, 3));

        mockMvc.perform(get("/api/games/page")
                        .param("genre", "Шутер")
                        .param("page", "1").param("size", "2").param("sort", "price,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Metro Exodus"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(gameService).findPage(eq("Шутер"), isNull(), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(2);
        assertThat(pageable.getValue().getSort().getOrderFor("price").getDirection())
                .isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void page_withoutParams_usesDefaultsSize10SortById() throws Exception {
        when(gameService.findPage(any(), any(), any(Pageable.class)))
                .thenReturn(new PageDto<>(List.of(), 0, 10, 0, 0));

        mockMvc.perform(get("/api/games/page"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(gameService).findPage(isNull(), isNull(), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageable.getValue().getSort().getOrderFor("id")).isNotNull();
    }

    @Test
    void page_unknownSortField_returns400WithErrorBody() throws Exception {
        when(gameService.findPage(any(), any(), any(Pageable.class)))
                .thenThrow(new InvalidSortPropertyException("foo", List.of("id", "price")));

        mockMvc.perform(get("/api/games/page").param("sort", "foo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(
                        "Неможливо сортувати за полем 'foo'. Дозволені поля: id, price"));
    }

    @Test
    void search_passesQueryAndReturnsCards() throws Exception {
        when(gameService.search("портал")).thenReturn(List.of(
                new GameCardDto(5L, "Portal 2", "PC", new BigDecimal("249.00"), "/covers/portal-2.jpg")));

        mockMvc.perform(get("/api/games/search").param("q", "портал"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Portal 2"));
    }

    @Test
    void search_opensearchMode_usesExternalSearch() throws Exception {
        when(gameService.searchExternal("порт")).thenReturn(List.of(
                new GameCardDto(5L, "Portal 2", "PC", new BigDecimal("249.00"), "/covers/portal-2.jpg")));

        mockMvc.perform(get("/api/games/search").param("q", "порт").param("mode", "opensearch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Portal 2"));
        verify(gameService, never()).search(any());
    }

    @Test
    void search_unknownMode_returns400() throws Exception {
        mockMvc.perform(get("/api/games/search").param("q", "порт").param("mode", "magic"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Невідомий режим пошуку 'magic'. Дозволені: fts, opensearch"));
    }

    @Test
    void budget_returnsCards() throws Exception {
        when(gameService.findBudget()).thenReturn(List.of(
                new GameCardDto(5L, "Portal 2", "PC", new BigDecimal("249.00"), "/covers/portal-2.jpg")));

        mockMvc.perform(get("/api/games/budget"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Portal 2"));
    }

    @Test
    void count_returnsGenreAndCount() throws Exception {
        when(gameService.countByGenre("Шутер")).thenReturn(new GenreCountDto("Шутер", 4));

        mockMvc.perform(get("/api/games/count").param("genre", "Шутер"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.genre").value("Шутер"))
                .andExpect(jsonPath("$.count").value(4));
    }

    @Test
    void count_withoutGenre_returns400() throws Exception {
        mockMvc.perform(get("/api/games/count"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Не передано обов'язковий параметр 'genre'"));
        verifyNoInteractions(gameService);
    }
}
