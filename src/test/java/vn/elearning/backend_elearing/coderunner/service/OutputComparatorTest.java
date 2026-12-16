package vn.elearning.backend_elearing.coderunner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OutputComparatorTest {

    @Test
    void ignoresTrailingSpacesAndBlankLinesAndCrlf() {
        assertThat(OutputComparator.matches("6  \r\n7\t\n\n\n", "6\n7")).isTrue();
    }

    @Test
    void keepsLeadingSpacesAndInnerBlankLines() {
        assertThat(OutputComparator.matches(" 6", "6")).isFalse();
        assertThat(OutputComparator.matches("1\n\n2", "1\n2")).isFalse();
    }

    @Test
    void nullEqualsEmpty() {
        assertThat(OutputComparator.matches(null, "\n")).isTrue();
    }

    @Test
    void cutsLongText() {
        String longText = "a".repeat(OutputComparator.MAX_SHOWN_CHARS + 10);
        assertThat(OutputComparator.cut(longText))
                .hasSize(OutputComparator.MAX_SHOWN_CHARS + OutputComparator.CUT_SUFFIX.length())
                .endsWith(OutputComparator.CUT_SUFFIX);
        assertThat(OutputComparator.cut("ok")).isEqualTo("ok");
    }
}
