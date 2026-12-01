package vn.elearning.backend_elearing.comon.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CloudinaryUtilsTest {

    @ParameterizedTest
    @CsvSource({
            "https://res.cloudinary.com/demo/image/upload/v1700000000/elearing/images/abc123.jpg, elearing/images/abc123",
            "https://res.cloudinary.com/demo/video/upload/v1700000000/elearing/videos/clip.mp4, elearing/videos/clip",
            "'https://res.cloudinary.com/demo/image/upload/c_fill,w_300/v1700000000/elearing/images/abc.png', elearing/images/abc",
            "https://res.cloudinary.com/demo/image/upload/v1700000000/elearing/images/abc.webp?_a=xyz, elearing/images/abc",
            "https://res.cloudinary.com/demo/image/upload/v1700000000/elearing/images/my.photo.jpg, elearing/images/my.photo",
            "http://res.cloudinary.com/demo/image/upload/v1/elearing/images/noext, elearing/images/noext"
    })
    void extractsPublicIdFromAppUrl(String url, String expected) {
        assertEquals(expected, CloudinaryUtils.extractPublicId(url));
    }

    @Test
    void trimsSurroundingSpaces() {
        assertEquals("elearing/images/abc",
                CloudinaryUtils.extractPublicId("  https://res.cloudinary.com/demo/image/upload/v1/elearing/images/abc.jpg  "));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "https://example.com/elearing/images/abc.jpg",
            "https://res.cloudinary.com/demo/image/upload/v1700000000/other/abc.jpg",
            "https://res.cloudinary.com/demo/raw/upload/v1700000000/elearing/documents/a.pdf",
            "https://res.cloudinary.com/demo/image/upload/elearing/images/abc.jpg",
            "not a url"
    })
    void returnsNullForUrlOutsideApp(String url) {
        assertNull(CloudinaryUtils.extractPublicId(url));
    }

    @ParameterizedTest
    @CsvSource({
            "https://res.cloudinary.com/demo/image/upload/v1700000000/elearing/images/a.jpg, image",
            "https://res.cloudinary.com/demo/video/upload/v1700000000/elearing/videos/a.mp4, video"
    })
    void extractsResourceTypeFromAppUrl(String url, String expected) {
        assertEquals(expected, CloudinaryUtils.extractResourceType(url));
    }

    @Test
    void returnsNullResourceTypeForUrlOutsideApp() {
        assertNull(CloudinaryUtils.extractResourceType("https://res.cloudinary.com/demo/image/upload/v1/other/a.jpg"));
        assertNull(CloudinaryUtils.extractResourceType(null));
    }
}
