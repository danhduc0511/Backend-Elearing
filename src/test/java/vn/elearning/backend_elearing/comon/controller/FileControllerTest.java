package vn.elearning.backend_elearing.comon.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.elearning.backend_elearing.comon.dto.FileResponse;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;
import vn.elearning.backend_elearing.comon.exception.GlobalExceptionHandler;
import vn.elearning.backend_elearing.comon.service.FileService;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FileControllerTest {
    private FileService fileService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        fileService = mock(FileService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new FileController(fileService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"image", "video"})
    void uploadsMultipartFileAndReturnsResponse(String type) throws Exception {
        MockMultipartFile file = file(type);
        FileResponse response = new FileResponse("elearing/asset", "https://example.com/asset");
        if (type.equals("image")) {
            when(fileService.uploadImage(file)).thenReturn(response);
        } else {
            when(fileService.uploadVideo(file)).thenReturn(response);
        }

        mockMvc.perform(multipart("/api/v1/files/upload/" + type).file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.publicId").value(response.publicId()))
                .andExpect(jsonPath("$.data.secureUrl").value(response.secureUrl()));

        if (type.equals("image")) {
            verify(fileService).uploadImage(file);
        } else {
            verify(fileService).uploadVideo(file);
        }
        verifyNoMoreInteractions(fileService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"image", "video"})
    void rejectsMissingFilePartBeforeCallingService(String type) throws Exception {
        mockMvc.perform(multipart("/api/v1/files/upload/" + type))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(fileService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"image", "video"})
    void rejectsJsonRequestBeforeCallingService(String type) throws Exception {
        mockMvc.perform(post("/api/v1/files/upload/" + type)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnsupportedMediaType());

        verifyNoInteractions(fileService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"image", "video"})
    void returnsApplicationErrorFromService(String type) throws Exception {
        MockMultipartFile file = file(type);
        AppException exception = new AppException(ErrorCode.INVALID_FILE_FORMAT);
        if (type.equals("image")) {
            when(fileService.uploadImage(file)).thenThrow(exception);
        } else {
            when(fileService.uploadVideo(file)).thenThrow(exception);
        }

        mockMvc.perform(multipart("/api/v1/files/upload/" + type).file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_FILE_FORMAT.getCode()))
                .andExpect(jsonPath("$.path").value("/api/v1/files/upload/" + type));
    }

    private MockMultipartFile file(String type) {
        String extension = type.equals("image") ? "jpeg" : "mp4";
        return new MockMultipartFile("file", "sample." + extension,
                type + "/" + extension, new byte[]{1, 2, 3});
    }
}
