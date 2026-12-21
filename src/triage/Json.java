package triage;

/** Minimal JSON helpers, so the project needs no external libraries. */
public final class Json {
    private Json() {}
    public static String escape(String s) {
        StringBuilder out = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c == '\n') out.append("\\n");
            else if (c < 32) out.append(' ');
            else out.append(c);
        }
        return out.toString();
    }
    public static String unescape(String s) {
        return s.replace("\\n", " ").replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
