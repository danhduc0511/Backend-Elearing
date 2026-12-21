package vn.elearning.backend_elearing.course.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.dto.PageResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.course.dto.request.RatingReplyRequest;
import vn.elearning.backend_elearing.course.dto.request.RatingRequest;
import vn.elearning.backend_elearing.course.dto.response.MyRatingResponse;
import vn.elearning.backend_elearing.course.dto.response.RatingResponse;
import vn.elearning.backend_elearing.course.enums.RatingBlockReason;
import vn.elearning.backend_elearing.course.service.CourseRatingService;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CourseRatingControllerTest {

    private static final long USER_ID = 21L;

    private CourseRatingService service;
    private MockMvc mockMvc;

    private final RatingResponse rating = new RatingResponse(7L, 10L, new RatingResponse.Author(USER_ID, "Lê Thu Hà"),
            4, "Rõ ràng", Instant.parse("2026-12-20T02:00:00Z"), Instant.parse("2026-12-20T02:00:00Z"), null, false);

    @BeforeEach
    void setUp() {
        service = mock(CourseRatingService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new CourseRatingController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS512").subject(String.valueOf(USER_ID)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void create_returns201WithRating() throws Exception {
        when(service.create(eq(10L), eq(USER_ID), any(RatingRequest.class))).thenReturn(rating);

        mockMvc.perform(post("/api/v1/courses/10/ratings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stars\":4,\"comment\":\"Rõ ràng\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.stars").value(4))
                .andExpect(jsonPath("$.data.author.fullName").value("Lê Thu Hà"))
                .andExpect(jsonPath("$.data.reply").doesNotExist());
    }

    @Test
    void create_starsOutOfRangeOrMissing_returns400WithoutCallingService() throws Exception {
        for (String body : List.of("{\"stars\":0}", "{\"stars\":6}", "{\"comment\":\"x\"}")) {
            mockMvc.perform(post("/api/v1/courses/10/ratings")
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void create_commentTooLong_returns400() throws Exception {
        String body = "{\"stars\":5,\"comment\":\"" + "a".repeat(1001) + "\"}";
        mockMvc.perform(post("/api/v1/courses/10/ratings")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void create_notEnrolled_returns403WithCode() throws Exception {
        when(service.create(eq(10L), eq(USER_ID), any())).thenThrow(new AppException(ErrorCode.RATING_NOT_ENROLLED));

        mockMvc.perform(post("/api/v1/courses/10/ratings")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stars\":5}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(8502));
    }

    @Test
    void list_passesFiltersAndPaging() throws Exception {
        when(service.getRatings(10L, 5, true, 2, 5))
                .thenReturn(new PageResponse<>(List.of(rating), 2, 5, 6, 2));

        mockMvc.perform(get("/api/v1/courses/10/ratings?stars=5&unreplied=true&page=2&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(7))
                .andExpect(jsonPath("$.data.totalElements").value(6));
    }

    @Test
    void me_returnsCanRateAndReason() throws Exception {
        when(service.getMine(10L, USER_ID)).thenReturn(new MyRatingResponse(null, false, RatingBlockReason.NOT_ENROLLED));

        mockMvc.perform(get("/api/v1/courses/10/ratings/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canRate").value(false))
                .andExpect(jsonPath("$.data.reason").value("NOT_ENROLLED"));
    }

    @Test
    void deleteMine_callsServiceWithCurrentUser() throws Exception {
        mockMvc.perform(delete("/api/v1/courses/10/ratings/me")).andExpect(status().isOk());
        verify(service).deleteMine(10L, USER_ID);
    }

    @Test
    void reply_blankContent_returns400() throws Exception {
        mockMvc.perform(put("/api/v1/courses/10/ratings/7/reply")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"  \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void reply_returnsUpdatedRating() throws Exception {
        RatingResponse replied = new RatingResponse(7L, 10L, rating.author(), 4, "Rõ ràng", rating.createdAt(),
                rating.updatedAt(), new RatingResponse.Reply("Cảm ơn", Instant.parse("2026-12-21T02:00:00Z")), false);
        when(service.reply(eq(10L), eq(7L), eq(USER_ID), any(RatingReplyRequest.class))).thenReturn(replied);

        mockMvc.perform(put("/api/v1/courses/10/ratings/7/reply")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Cảm ơn\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reply.content").value("Cảm ơn"));
    }
}
