package vn.elearning.backend_elearing.exercises.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import vn.elearning.backend_elearing.comon.exception.AppException;
import vn.elearning.backend_elearing.comon.exception.ErrorCode;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PagingRulesTest {

    private static final Set<String> FIELDS = Set.of("id", "createdAt");

    @Test
    void validParams_buildZeroBasedPageWithSort() {
        Pageable pageable = PagingRules.pageable(2, 10, 100, "createdAt", "ASC", FIELDS);

        assertThat(pageable.getPageNumber()).isEqualTo(1);
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.ASC);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "0, 10, id, desc",          // page bắt đầu từ 1
            "1, 0, id, desc",           // size phải > 0
            "1, 101, id, desc",         // vượt maxSize
            "1, 10, password, desc",    // trường sort không cho phép
            "1, 10, null, desc",
            "1, 10, id, up"             // direction sai
    })
    void invalidParams_throwInvalidRequest(int page, int size, String sortBy, String direction) {
        assertThatThrownBy(() -> PagingRules.pageable(page, size, 100, sortBy, direction, FIELDS))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST));
    }

    @Test
    void fixedSort_hasNoMaxSize() {
        Pageable pageable = PagingRules.pageable(1, 1000, Sort.by("id"));

        assertThat(pageable.getPageSize()).isEqualTo(1000);
        assertThatThrownBy(() -> PagingRules.pageable(0, 10, Sort.by("id"))).isInstanceOf(AppException.class);
    }
}
