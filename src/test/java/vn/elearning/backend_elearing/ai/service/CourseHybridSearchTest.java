package vn.elearning.backend_elearing.ai.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import vn.elearning.backend_elearing.ai.config.CourseEmbeddingProperties;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.repository.CourseRepository;

import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class CourseHybridSearchTest {

    private static final int LIMIT = 10;

    private CourseRepository courseRepository;
    private CourseEmbeddingClient client;
    private CourseHybridSearch search;

    @BeforeEach
    void setUp() {
        courseRepository = mock(CourseRepository.class);
        client = mock(CourseEmbeddingClient.class);
        when(client.isEnabled()).thenReturn(true);
        when(client.embedQuery(anyString())).thenReturn(new float[]{1f});
        search = new CourseHybridSearch(courseRepository, client,
                new CourseEmbeddingProperties("key", null, null, null, null, null));
    }

    @Test
    void search_putsCoursesFoundByBothWaysFirstWithoutDuplicates() {
        // Lượt gọi đầu là tìm theo vector, lượt sau là từ khóa
        stubResults(courses(4, 2), courses(1, 2, 3));

        assertEquals(List.of(2L, 1L, 4L, 3L), ids(run("web bán hàng")));
        verify(client).embedQuery("web bán hàng");
    }

    @Test
    void search_limitsFusedResults() {
        stubResults(courses(LongStream.rangeClosed(21, 40).toArray()), courses(LongStream.rangeClosed(1, 20).toArray()));

        List<Long> ids = ids(run("web"));

        assertEquals(LIMIT, ids.size());
        // Hai danh sách không trùng nhau thì xen kẽ, từ khóa trước
        assertEquals(List.of(1L, 21L, 2L, 22L), ids.subList(0, 4));
        assertPageSizes(CourseHybridSearch.CANDIDATES, CourseHybridSearch.CANDIDATES);
    }

    @Test
    void search_whenEmbeddingFails_returnsKeywordResults() {
        when(client.embedQuery(anyString())).thenThrow(new IllegalStateException("429"));
        stubResults(courses(3, 1));

        assertEquals(List.of(3L, 1L), ids(run("java")));
        assertPageSizes(LIMIT);
    }

    @Test
    void search_whenVectorQueryFails_returnsKeywordResults() {
        when(courseRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenThrow(new IllegalStateException("SQL"))
                .thenReturn(new PageImpl<>(courses(3, 1)));

        assertEquals(List.of(3L, 1L), ids(run("java")));
    }

    @Test
    void search_whenNothingSimilarEnough_returnsKeywordResults() {
        stubResults(List.of(), courses(3, 1));

        assertEquals(List.of(3L, 1L), ids(run("java")));
        assertPageSizes(CourseHybridSearch.CANDIDATES, LIMIT);
    }

    @Test
    void search_withoutKeyword_doesNotCallEmbedding() {
        stubResults(courses(3, 1));

        assertEquals(List.of(3L, 1L), ids(run(" ")));
        verify(client, never()).embedQuery(anyString());
    }

    @Test
    void search_withoutApiKey_doesNotCallEmbedding() {
        when(client.isEnabled()).thenReturn(false);
        stubResults(courses(3, 1));

        assertEquals(List.of(3L, 1L), ids(run("java")));
        verify(client, never()).embedQuery(anyString());
    }

    private List<Course> run(String keyword) {
        return search.search(keyword, null, null, null, 7L, LIMIT);
    }

    private void stubResults(List<Course> first, List<Course>... next) {
        var stub = when(courseRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(first));
        for (List<Course> result : next) {
            stub = stub.thenReturn(new PageImpl<>(result));
        }
    }

    // Thứ tự nằm trong Specification nên Pageable không được có sort
    private void assertPageSizes(Integer... sizes) {
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(courseRepository, times(sizes.length)).findAll(any(Specification.class), page.capture());
        assertEquals(List.of(sizes), page.getAllValues().stream().map(Pageable::getPageSize).toList());
        assertTrue(page.getAllValues().stream().allMatch(p -> p.getSort().isUnsorted()));
    }

    private static List<Course> courses(long... ids) {
        return LongStream.of(ids).mapToObj(id -> Course.builder().id(id).build()).toList();
    }

    private static List<Long> ids(List<Course> courses) {
        return courses.stream().map(Course::getId).toList();
    }
}
