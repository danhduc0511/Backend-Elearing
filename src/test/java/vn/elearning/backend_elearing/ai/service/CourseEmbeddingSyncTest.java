package vn.elearning.backend_elearing.ai.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.elearning.backend_elearing.course.entity.Category;
import vn.elearning.backend_elearing.course.entity.Course;
import vn.elearning.backend_elearing.course.entity.CourseEmbedding;
import vn.elearning.backend_elearing.course.repository.CourseEmbeddingRepository;
import vn.elearning.backend_elearing.course.repository.CourseRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class CourseEmbeddingSyncTest {

    private CourseEmbeddingClient client;
    private CourseRepository courseRepository;
    private CourseEmbeddingRepository embeddingRepository;
    private CourseEmbeddingSync sync;
    private final List<CourseEmbedding> saved = new ArrayList<>();

    @BeforeEach
    void setUp() {
        client = mock(CourseEmbeddingClient.class);
        courseRepository = mock(CourseRepository.class);
        embeddingRepository = mock(CourseEmbeddingRepository.class);
        when(client.isEnabled()).thenReturn(true);
        when(client.modelName()).thenReturn("model-a");
        when(client.embedDocuments(anyList())).thenAnswer(call ->
                ((List<String>) call.getArgument(0)).stream().map(text -> new float[]{text.length()}).toList());
        when(embeddingRepository.saveAll(anyIterable())).thenAnswer(call -> {
            ((Iterable<CourseEmbedding>) call.getArgument(0)).forEach(saved::add);
            return List.of();
        });
        sync = new CourseEmbeddingSync(client, courseRepository, embeddingRepository);
    }

    @Test
    void sync_embedsOnlyMissingOrChangedCourses() {
        Course kept = course(1, "Java");
        Course changed = course(2, "SQL");
        when(courseRepository.findPublishedWithCategory()).thenReturn(List.of(kept, changed));
        sync.sync();
        assertEquals(List.of(1L, 2L), savedIds());

        stubSavedHashes();
        saved.clear();
        sync.sync();
        assertTrue(saved.isEmpty());

        changed.setDescription("Nội dung mới");
        sync.sync();
        assertEquals(List.of(2L), savedIds());
    }

    @Test
    void sync_whenModelChanges_embedsAgain() {
        when(courseRepository.findPublishedWithCategory()).thenReturn(List.of(course(1, "Java")));
        sync.sync();
        stubSavedHashes();
        saved.clear();

        when(client.modelName()).thenReturn("model-b");
        sync.sync();

        assertEquals(List.of(1L), savedIds());
    }

    @Test
    void sync_whenServiceFails_keepsFinishedBatchesAndStops() {
        List<Course> courses = LongStream.rangeClosed(1, CourseEmbeddingSync.BATCH_SIZE * 3L)
                .mapToObj(id -> course(id, "Khóa " + id)).toList();
        when(courseRepository.findPublishedWithCategory()).thenReturn(courses);
        when(client.embedDocuments(anyList()))
                .thenAnswer(call -> ((List<String>) call.getArgument(0)).stream().map(t -> new float[]{1f}).toList())
                .thenThrow(new IllegalStateException("429"));

        assertDoesNotThrow(sync::sync);

        assertEquals(CourseEmbeddingSync.BATCH_SIZE, saved.size());
        verify(client, times(2)).embedDocuments(anyList());
    }

    @Test
    void sync_withoutApiKey_doesNothing() {
        when(client.isEnabled()).thenReturn(false);

        sync.sync();

        verifyNoInteractions(courseRepository, embeddingRepository);
    }

    @Test
    void document_describesWhatCourseTeachesButNotPrerequisites() {
        Course course = course(1, "Spring Boot cơ bản");
        course.setDescription("Dựng REST API");
        course.setWhatYouWillLearn(List.of("Viết API", "Lưu dữ liệu"));
        course.setPrerequisites(List.of("Biết Java"));
        when(courseRepository.findPublishedWithCategory()).thenReturn(List.of(course));

        sync.sync();

        ArgumentCaptor<List<String>> documents = ArgumentCaptor.forClass(List.class);
        verify(client).embedDocuments(documents.capture());
        assertEquals("title: Spring Boot cơ bản | text: Danh mục: Lập trình\nDựng REST API\n"
                + "Học xong làm được: Viết API; Lưu dữ liệu", documents.getValue().getFirst());
    }

    private void stubSavedHashes() {
        List<CourseEmbeddingRepository.HashRow> rows = new ArrayList<>();
        for (CourseEmbedding e : saved) {
            CourseEmbeddingRepository.HashRow row = mock(CourseEmbeddingRepository.HashRow.class);
            when(row.getCourseId()).thenReturn(e.getCourseId());
            when(row.getContentHash()).thenReturn(e.getContentHash());
            rows.add(row);
        }
        when(embeddingRepository.findHashes()).thenReturn(rows);
    }

    private List<Long> savedIds() {
        return saved.stream().map(CourseEmbedding::getCourseId).toList();
    }

    private static Course course(long id, String title) {
        return Course.builder().id(id).title(title)
                .category(Category.builder().title("Lập trình").build()).build();
    }
}
