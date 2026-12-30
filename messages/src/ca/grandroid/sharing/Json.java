package ca.grandroid.sharing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads and writes JSON as maps, lists, strings, longs, doubles, booleans and null. No Android classes. */
final class Json {
    private static final int DEEP = 8;
    private final String s;
    private int at;

    private Json(String s) { this.s = s; }

    /** Throws IllegalArgumentException for anything that is not one whole JSON value. */
    static Object read(String s) {
        Json j = new Json(s);
        Object o = j.value(0);
        j.space();
        if (j.at != s.length()) throw j.bad();
        return o;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> object(String s) {
        Object o = read(s);
        if (!(o instanceof Map)) throw new IllegalArgumentException("not an object");
        return (Map<String, Object>) o;
    }

    /** map("a", 1, "b", 2) */
    static Map<String, Object> map(Object... pairs) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put((String) pairs[i], pairs[i + 1]);
        return m;
    }

    private IllegalArgumentException bad() { return new IllegalArgumentException("JSON at " + at); }

    private void space() { while (at < s.length() && " \t\r\n".indexOf(s.charAt(at)) >= 0) at++; }

    private char next() {
        if (at >= s.length()) throw bad();
        return s.charAt(at++);
    }

    private boolean is(char c) {
        space();
        if (at < s.length() && s.charAt(at) == c) { at++; return true; }
        return false;
    }

    private Object value(int deep) {
        if (deep > DEEP) throw bad();
        space();
        if (at >= s.length()) throw bad();
        char c = s.charAt(at);
        if (c == '{') {
            at++;
            Map<String, Object> m = new LinkedHashMap<>();
            if (is('}')) return m;
            do {
                space();
                if (next() != '"') throw bad();
                String k = string();
                if (!is(':')) throw bad();
                m.put(k, value(deep + 1));
            } while (is(','));
            if (!is('}')) throw bad();
            return m;
        }
        if (c == '[') {
            at++;
            List<Object> l = new ArrayList<>();
            if (is(']')) return l;
            do l.add(value(deep + 1)); while (is(','));
            if (!is(']')) throw bad();
            return l;
        }
        if (c == '"') { at++; return string(); }
        if (word("true")) return true;
        if (word("false")) return false;
        if (word("null")) return null;
        int from = at;
        while (at < s.length() && "+-0123456789.eE".indexOf(s.charAt(at)) >= 0) at++;
        String n = s.substring(from, at);
        if (n.matches("-?(0|[1-9][0-9]{0,17})")) return Long.parseLong(n);
        if (n.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")) return Double.parseDouble(n);
        throw bad();
    }

    private boolean word(String w) {
        if (!s.startsWith(w, at)) return false;
        at += w.length();
        return true;
    }

    private String string() {
        StringBuilder b = new StringBuilder();
        for (;;) {
            char c = next();
            if (c == '"') return b.toString();
            if (c < ' ') throw bad();
            if (c != '\\') { b.append(c); continue; }
            c = next();
            int i = "\"\\/bfnrt".indexOf(c);
            if (i >= 0) { b.append("\"\\/\b\f\n\r\t".charAt(i)); continue; }
            if (c != 'u' || at + 4 > s.length() || !s.substring(at, at + 4).matches("[0-9A-Fa-f]{4}")) throw bad();
            b.append((char) Integer.parseInt(s.substring(at, at + 4), 16));
            at += 4;
        }
    }

    static String write(Object o) {
        StringBuilder b = new StringBuilder();
        write(b, o);
        return b.toString();
    }

    private static void write(StringBuilder b, Object o) {
        if (o == null || o instanceof Boolean || o instanceof Number) {
            b.append(o);
        } else if (o instanceof Map) {
            char c = '{';
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                write(b.append(c), e.getKey());
                write(b.append(':'), e.getValue());
                c = ',';
            }
            b.append(c == '{' ? "{}" : "}");
        } else if (o instanceof List) {
            char c = '[';
            for (Object x : (List<?>) o) { write(b.append(c), x); c = ','; }
            b.append(c == '[' ? "[]" : "]");
        } else {
            b.append('"');
            for (char c : o.toString().toCharArray()) {
                if (c == '"' || c == '\\') b.append('\\').append(c);
                else if (c < ' ' || c == 0x2028 || c == 0x2029) b.append(String.format("\\u%04x", (int) c));
                else b.append(c);
            }
            b.append('"');
        }
    }
}
