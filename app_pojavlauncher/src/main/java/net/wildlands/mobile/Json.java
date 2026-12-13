package net.wildlands.mobile;

import java.util.*;

/** Крошечный JSON (разбор + запись) без сторонних библиотек — для телефонного лаунчера. */
public final class Json {
    public static Object parse(String s) { P p = new P(s); Object v = p.value(); p.ws(); if (p.i != s.length()) throw new RuntimeException("лишние данные в JSON"); return v; }

    @SuppressWarnings("unchecked")
    public static String write(Object o) {
        StringBuilder b = new StringBuilder(); w(o, b); return b.toString();
    }
    @SuppressWarnings("unchecked")
    private static void w(Object o, StringBuilder b) {
        if (o == null) { b.append("null"); }
        else if (o instanceof String) { str((String) o, b); }
        else if (o instanceof Boolean || o instanceof Number) { b.append(o.toString()); }
        else if (o instanceof Map) {
            b.append('{'); boolean f = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) { if (!f) b.append(','); f = false; str(e.getKey().toString(), b); b.append(':'); w(e.getValue(), b); }
            b.append('}');
        } else if (o instanceof List) {
            b.append('['); boolean f = true;
            for (Object x : (List<?>) o) { if (!f) b.append(','); f = false; w(x, b); }
            b.append(']');
        } else { str(o.toString(), b); }
    }
    private static void str(String s, StringBuilder b) {
        b.append('"');
        for (int i = 0; i < s.length(); i++) { char c = s.charAt(i);
            switch (c) { case '"': b.append("\\\""); break; case '\\': b.append("\\\\"); break; case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break; case '\t': b.append("\\t"); break;
                default: if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c); } }
        b.append('"');
    }

    private static final class P {
        final String s; int i;
        P(String s) { this.s = s; }
        void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
        Object value() {
            ws(); char c = s.charAt(i);
            if (c == '{') return obj(); if (c == '[') return arr(); if (c == '"') return str();
            if (c == 't') { i += 4; return Boolean.TRUE; } if (c == 'f') { i += 5; return Boolean.FALSE; }
            if (c == 'n') { i += 4; return null; } return num();
        }
        Map<String, Object> obj() {
            Map<String, Object> m = new LinkedHashMap<>(); i++; ws();
            if (s.charAt(i) == '}') { i++; return m; }
            while (true) { ws(); String k = str(); ws(); i++; /* : */ m.put(k, value()); ws();
                char c = s.charAt(i++); if (c == '}') break; }
            return m;
        }
        List<Object> arr() {
            List<Object> l = new ArrayList<>(); i++; ws();
            if (s.charAt(i) == ']') { i++; return l; }
            while (true) { l.add(value()); ws(); char c = s.charAt(i++); if (c == ']') break; }
            return l;
        }
        String str() {
            StringBuilder b = new StringBuilder(); i++; /* " */
            while (true) { char c = s.charAt(i++);
                if (c == '"') break;
                if (c == '\\') { char e = s.charAt(i++);
                    switch (e) { case '"': b.append('"'); break; case '\\': b.append('\\'); break; case '/': b.append('/'); break;
                        case 'n': b.append('\n'); break; case 'r': b.append('\r'); break; case 't': b.append('\t'); break;
                        case 'b': b.append('\b'); break; case 'f': b.append('\f'); break;
                        case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break; } }
                else b.append(c); }
            return b.toString();
        }
        Object num() {
            int j = i; while (i < s.length() && "-+.eE0123456789".indexOf(s.charAt(i)) >= 0) i++;
            String n = s.substring(j, i);
            if (n.contains(".") || n.contains("e") || n.contains("E")) return Double.parseDouble(n);
            try { return Long.parseLong(n); } catch (NumberFormatException e) { return Double.parseDouble(n); }
        }
    }
}
