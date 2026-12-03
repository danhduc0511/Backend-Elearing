package vn.elearning.backend_elearing.community.controller;

import jakarta.servlet.ServletException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.community.entity.Hashtag;
import vn.elearning.backend_elearing.community.repository.HashtagRepository;
import vn.elearning.backend_elearing.community.service.impl.HashtagServiceImpl;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HashtagControllerTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mockMvc;
    private HashtagRepository hashtagRepository;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(HashtagController.class, HashtagServiceImpl.class,
                GlobalExceptionHandler.class, MvcConfiguration.class);
        context.refresh();
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        hashtagRepository = context.getBean(HashtagRepository.class);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Java", "  Java  ", "\u2003Java\u2003"})
    void createsHashtagWithStrippedName(String name) throws Exception {
        when(hashtagRepository.save(any(Hashtag.class))).thenAnswer(invocation -> {
            Hashtag hashtag = invocation.getArgument(0);
            hashtag.setId(7L);
            return hashtag;
        });

        mockMvc.perform(post("/api/v1/hashtags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.message").value("Tạo hashtag thành công"))
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.data.name").value("Java"));
    }

    @Test
    void acceptsNameWithExactly100Characters() throws Exception {
        String name = "a".repeat(100);
        when(hashtagRepository.save(any(Hashtag.class)))
                .thenReturn(Hashtag.builder().id(7L).name(name).build());

        mockMvc.perform(post("/api/v1/hashtags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":null}", "{\"name\":\"\"}",
            "{\"name\":\"   \"}", "{\"name\":\"\u2003\"}"})
    void rejectsMissingOrBlankNameBeforeAccessingDatabase(String body) throws Exception {
        mockMvc.perform(post("/api/v1/hashtags")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        verifyNoInteractions(hashtagRepository);
    }

    @Test
    void rejectsNameLongerThan100CharactersBeforeAccessingDatabase() throws Exception {
        mockMvc.perform(post("/api/v1/hashtags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "a".repeat(101) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        verifyNoInteractions(hashtagRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "{\"name\":{}}"})
    void rejectsMissingOrMalformedBody(String body) throws Exception {
        mockMvc.perform(post("/api/v1/hashtags")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1002));

        verifyNoInteractions(hashtagRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Java", "  Java  "})
    void rejectsDuplicateNameAfterStripping(String name) throws Exception {
        when(hashtagRepository.existsByName("Java")).thenReturn(true);

        mockMvc.perform(post("/api/v1/hashtags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3000))
                .andExpect(jsonPath("$.message").value("Hashtag đã tồn tại"))
                .andExpect(jsonPath("$.path").value("/api/v1/hashtags"));

        verify(hashtagRepository, never()).save(any(Hashtag.class));
    }

    @Test
    void returnsConflictWhenConcurrentInsertViolatesUniqueName() throws Exception {
        ConstraintViolationException violation = new ConstraintViolationException(
                "Duplicate hashtag", new SQLException("Duplicate name", "23505"), "uk_hashtags_name");
        when(hashtagRepository.save(any(Hashtag.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate hashtag", violation));

        mockMvc.perform(post("/api/v1/hashtags")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Java\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3000));
    }

    @Test
    void doesNotReportUnrelatedDatabaseFailureAsDuplicateName() {
        DataIntegrityViolationException failure = new DataIntegrityViolationException("Other constraint");
        when(hashtagRepository.save(any(Hashtag.class))).thenThrow(failure);

        ServletException exception = assertThrows(ServletException.class, () ->
                mockMvc.perform(post("/api/v1/hashtags")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Java\"}")));

        assertSame(failure, exception.getCause());
    }

    @Test
    void listsAllHashtagsSortedByName() throws Exception {
        when(hashtagRepository.findAll(Sort.by("name").ascending())).thenReturn(List.of(
                Hashtag.builder().id(2L).name("Java").build(),
                Hashtag.builder().id(1L).name("Spring").build()));

        mockMvc.perform(get("/api/v1/hashtags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].id").value(2))
                .andExpect(jsonPath("$.data[0].name").value("Java"))
                .andExpect(jsonPath("$.data[1].name").value("Spring"));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    static class MvcConfiguration {
        @Bean
        HashtagRepository hashtagRepository() {
            return mock(HashtagRepository.class);
        }
    }
}
