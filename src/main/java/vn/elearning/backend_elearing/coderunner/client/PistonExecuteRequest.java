package vn.elearning.backend_elearing.coderunner.client;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

// Body của POST /api/v2/execute
public record PistonExecuteRequest(
        String language,
        String version,
        List<PistonFile> files,
        String stdin,
        @JsonProperty("compile_timeout") long compileTimeout,
        @JsonProperty("run_timeout") long runTimeout,
        @JsonProperty("compile_memory_limit") long compileMemoryLimit,
        @JsonProperty("run_memory_limit") long runMemoryLimit
) {

    public record PistonFile(String name, String content) {
    }
}
