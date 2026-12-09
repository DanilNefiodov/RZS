package com.ua.gamestore.web;

import com.ua.gamestore.AbstractIntegrationTest;
import com.ua.gamestore.repository.GameRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensearch.testcontainers.OpensearchContainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.utility.DockerImageName;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OpenSearchGameSearchIntegrationTest extends AbstractIntegrationTest {
    static final OpensearchContainer<?> OPENSEARCH =
            new OpensearchContainer<>(DockerImageName.parse("opensearchproject/opensearch:2.17.1"));

    static {
        OPENSEARCH.start();
    }

    @DynamicPropertySource
    static void openSearchProps(DynamicPropertyRegistry registry) {
        registry.add("gamestore.opensearch.enabled", () -> "true");
        registry.add("gamestore.opensearch.host", OPENSEARCH::getHost);
        registry.add("gamestore.opensearch.port", () -> OPENSEARCH.getMappedPort(9200));
        registry.add("gamestore.opensearch.scheme", () -> "http");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GameRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private String body(String title, String description) {
        return """
                {"title":"%s","developer":"Студія","price":499.00,"releaseYear":2022,
                 "platform":"PC","genre":"Пригоди","ageRating":12,
                 "coverUrl":"/covers/test.jpg","description":"%s"}
                """.formatted(title, description);
    }

    private long givenGame(String title, String description) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(title, description)))
                .andExpect(status().isCreated())
                .andReturn();
        return Long.parseLong(result.getResponse().getContentAsString().replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    @Test
    void findsGameByWordFromTitle() throws Exception {
        givenGame("Космічна станція", "Виживання на орбіті");
        givenGame("Лицарський замок", "Облога фортеці");

        mockMvc.perform(get("/api/games/search").param("q", "станція").param("mode", "opensearch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Космічна станція"));
    }

    @Test
    void findsGameByWordFromDescription() throws Exception {
        givenGame("Лицарський замок", "Облога фортеці");

        mockMvc.perform(get("/api/games/search").param("q", "фортеці").param("mode", "opensearch"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Лицарський замок"));
    }

    @Test
    void findsGameByWordPrefix() throws Exception {
        givenGame("Космічна станція", "Виживання на орбіті");
        givenGame("Лицарський замок", "Облога фортеці");

        mockMvc.perform(get("/api/games/search").param("q", "косм").param("mode", "opensearch"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Космічна станція"));
    }

    @Test
    void updatedGameIsReindexed() throws Exception {
        long id = givenGame("Стара назва", "Опис");

        mockMvc.perform(put("/api/games/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Нова назва", "Опис")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/games/search").param("q", "нова").param("mode", "opensearch"))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/games/search").param("q", "стара").param("mode", "opensearch"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void deletedGameDisappearsFromResults() throws Exception {
        long id = givenGame("Космічна станція", "Виживання на орбіті");

        mockMvc.perform(delete("/api/games/{id}", id)).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/games/search").param("q", "станція").param("mode", "opensearch"))
                .andExpect(jsonPath("$.length()").value(0));
    }
}
