package com.ua.gamestore.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ua.gamestore.AbstractIntegrationTest;
import com.ua.gamestore.repository.GameRepository;
import com.ua.gamestore.web.dto.GameRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GameApiIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private GameRepository repository;

    @BeforeEach
    void clearState() {
        repository.deleteAll();
    }

    private long givenGame(String title, String genre) throws Exception {
        GameRequest request = new GameRequest(title, "Тестова студія", new BigDecimal("100.00"),
                2020, "PC", genre, 12, "/covers/test.jpg", "Опис");
        String body = mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    @Test
    void getAll_returnsExactlyWhatTestCreated() throws Exception {
        givenGame("Гра A", "Шутер");
        givenGame("Гра B", "Стратегія");

        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void getAll_whenEmpty_returnsEmptyList() throws Exception {
        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getAll_withGenre_returnsOnlyThatGenreIgnoringCase() throws Exception {
        givenGame("Шутер 1", "Шутер");
        givenGame("Шутер 2", "Шутер");
        givenGame("Стратегія", "Стратегія");

        mockMvc.perform(get("/api/games").param("genre", "шутер"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void getById_returnsDetails() throws Exception {
        long id = givenGame("Hollow Knight", "Метроїдванія");

        mockMvc.perform(get("/api/games/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Hollow Knight"))
                .andExpect(jsonPath("$.genre").value("Метроїдванія"));
    }

    @Test
    void getById_missing_returns404WithErrorBody() throws Exception {
        mockMvc.perform(get("/api/games/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Гру з id=9999 не знайдено"));
    }

    @Test
    void fullCycle_createReadUpdateDelete() throws Exception {
        long id = givenGame("Стара назва", "Шутер");

        GameRequest update = new GameRequest("Нова назва", "Тестова студія", new BigDecimal("150.00"),
                2021, "PlayStation 5", "Шутер", 16, "/covers/test.jpg", "Новий опис");
        mockMvc.perform(put("/api/games/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        mockMvc.perform(get("/api/games/" + id))
                .andExpect(jsonPath("$.title").value("Нова назва"))
                .andExpect(jsonPath("$.platform").value("PlayStation 5"));

        mockMvc.perform(delete("/api/games/" + id))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/games/" + id))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_invalid_returns400AndSavesNothing() throws Exception {
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "", "developer": "X", "price": -5,
                                  "platform": "PC", "genre": "" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details").isArray());

        mockMvc.perform(get("/api/games"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void delete_missing_returns404() throws Exception {
        mockMvc.perform(delete("/api/games/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void page_25games_size10_givesThreePages() throws Exception {
        for (int i = 1; i <= 25; i++) {
            givenGame("Гра " + i, "Шутер");
        }

        mockMvc.perform(get("/api/games/page").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3));

        mockMvc.perform(get("/api/games/page").param("page", "2").param("size", "10"))
                .andExpect(jsonPath("$.content.length()").value(5))
                .andExpect(jsonPath("$.content[4].title").value("Гра 25"));
    }

    @Test
    void page_differentPagesReturnDifferentGames() throws Exception {
        givenGame("Перша", "Шутер");
        givenGame("Друга", "Шутер");

        mockMvc.perform(get("/api/games/page").param("page", "0").param("size", "1"))
                .andExpect(jsonPath("$.content[0].title").value("Перша"));
        mockMvc.perform(get("/api/games/page").param("page", "1").param("size", "1"))
                .andExpect(jsonPath("$.content[0].title").value("Друга"));
    }

    @Test
    void page_sortByTitleDesc_andFilterByGenre() throws Exception {
        givenGame("Альфа", "Стратегія");
        givenGame("Бета", "Стратегія");
        givenGame("Гамма", "Шутер");

        mockMvc.perform(get("/api/games/page")
                        .param("genre", "стратегія")
                        .param("sort", "title,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Бета"))
                .andExpect(jsonPath("$.content[1].title").value("Альфа"));
    }

    @Test
    void page_unknownSortField_returns400() throws Exception {
        mockMvc.perform(get("/api/games/page").param("sort", "foo,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void budget_readsSqlView() throws Exception {
        givenGame("Дешева", "Шутер");

        mockMvc.perform(get("/api/games/budget"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Дешева"));
    }

    @Test
    void count_callsStoredFunction() throws Exception {
        givenGame("A", "Шутер");
        givenGame("B", "Шутер");
        givenGame("C", "Стратегія");

        mockMvc.perform(get("/api/games/count").param("genre", "Шутер"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.genre").value("Шутер"))
                .andExpect(jsonPath("$.count").value(2));
    }

    @Test
    void search_findsByWordFromTitle() throws Exception {
        givenGame("Космічна станція", "Шутер");
        givenGame("Лицарський замок", "Стратегія");

        mockMvc.perform(get("/api/games/search").param("q", "космічна"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Космічна станція"));
    }

    @Test
    void search_withoutQuery_returnsEmptyList() throws Exception {
        givenGame("Космічна станція", "Шутер");

        mockMvc.perform(get("/api/games/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
