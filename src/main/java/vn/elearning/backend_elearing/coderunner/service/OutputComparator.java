package vn.elearning.backend_elearing.coderunner.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// So output: đổi \r\n thành \n, bỏ khoảng trắng cuối dòng và dòng trống cuối
public final class OutputComparator {

    static final int MAX_SHOWN_CHARS = 8 * 1024;
    static final String CUT_SUFFIX = "…(đã cắt)";

    private OutputComparator() {
    }

    public static String normalize(String text) {
        if (text == null) return "";
        List<String> lines = new ArrayList<>(Arrays.asList(text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)));
        lines.replaceAll(OutputComparator::stripTrailing);
        while (!lines.isEmpty() && lines.getLast().isEmpty()) {
            lines.removeLast();
        }
        return String.join("\n", lines);
    }

    public static boolean matches(String actual, String expected) {
        return normalize(actual).equals(normalize(expected));
    }

    // Cắt stdout/stderr trả client và lưu snapshot
    public static String cut(String text) {
        if (text == null) return null;
        return text.length() <= MAX_SHOWN_CHARS ? text : text.substring(0, MAX_SHOWN_CHARS) + CUT_SUFFIX;
    }

    private static String stripTrailing(String line) {
        return line.stripTrailing();
    }
}
