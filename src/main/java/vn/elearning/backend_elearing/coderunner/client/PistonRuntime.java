package vn.elearning.backend_elearing.coderunner.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Một phần tử của GET /api/v2/runtimes
@JsonIgnoreProperties(ignoreUnknown = true)
public record PistonRuntime(String language, String version) {
}
