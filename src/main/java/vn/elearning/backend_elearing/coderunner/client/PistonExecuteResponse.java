package vn.elearning.backend_elearing.coderunner.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

// Kết quả của Piston; compile null với ngôn ngữ thông dịch
@JsonIgnoreProperties(ignoreUnknown = true)
public record PistonExecuteResponse(
        String language,
        String version,
        Stage compile,
        Stage run
) {

    // status: RE (lỗi chạy), SG (bị signal), TO (quá giờ), OL/EL (output quá dài), XX (lỗi nội bộ Piston)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Stage(
            String stdout,
            String stderr,
            String output,
            Integer code,
            String signal,
            String status,
            String message,
            @JsonProperty("wall_time") Long wallTime
    ) {
    }
}
