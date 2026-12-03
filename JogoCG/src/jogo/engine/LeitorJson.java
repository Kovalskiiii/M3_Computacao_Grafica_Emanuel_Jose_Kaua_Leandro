package jogo.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Leitor JSON mínimo: objetos viram Map, arrays viram List, números viram Double. */
public final class LeitorJson {
    private final String s;
    private int i;

    private LeitorJson(String s) { this.s = s; }

    public static Object ler(String texto) {
        LeitorJson l = new LeitorJson(texto);
        Object v = l.valor();
        l.espacos();
        if (l.i != l.s.length()) throw l.erro("lixo depois do JSON");
        return v;
    }

    private Object valor() {
        espacos();
        if (i >= s.length()) throw erro("fim inesperado");
        char c = s.charAt(i);
        return switch (c) {
            case '{' -> objeto();
            case '[' -> lista();
            case '"' -> texto();
            case 't' -> palavra("true", Boolean.TRUE);
            case 'f' -> palavra("false", Boolean.FALSE);
            case 'n' -> palavra("null", null);
            default -> numero();
        };
    }

    private Map<String, Object> objeto() {
        Map<String, Object> m = new LinkedHashMap<>();
        i++;
        espacos();
        if (s.charAt(i) == '}') { i++; return m; }
        while (true) {
            espacos();
            String k = texto();
            espacos();
            esperar(':');
            m.put(k, valor());
            espacos();
            if (s.charAt(i) == ',') { i++; continue; }
            esperar('}');
            return m;
        }
    }

    private List<Object> lista() {
        List<Object> l = new ArrayList<>();
        i++;
        espacos();
        if (s.charAt(i) == ']') { i++; return l; }
        while (true) {
            l.add(valor());
            espacos();
            if (s.charAt(i) == ',') { i++; continue; }
            esperar(']');
            return l;
        }
    }

    private String texto() {
        esperar('"');
        StringBuilder sb = new StringBuilder();
        while (s.charAt(i) != '"') {
            char c = s.charAt(i++);
            if (c == '\\') {
                char e = s.charAt(i++);
                switch (e) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'u' -> { sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; }
                    default -> sb.append(e);
                }
            } else {
                sb.append(c);
            }
        }
        i++;
        return sb.toString();
    }

    private Double numero() {
        int ini = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        if (ini == i) throw erro("valor inválido");
        return Double.parseDouble(s.substring(ini, i));
    }

    private Object palavra(String p, Object v) {
        if (!s.startsWith(p, i)) throw erro("esperava " + p);
        i += p.length();
        return v;
    }

    private void esperar(char c) {
        if (s.charAt(i) != c) throw erro("esperava '" + c + "'");
        i++;
    }

    private void espacos() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }

    private IllegalStateException erro(String msg) {
        return new IllegalStateException("JSON: " + msg + " na posição " + i);
    }

    @SuppressWarnings("unchecked")
    public static float[] floats(Object lista) {
        List<Object> l = (List<Object>) lista;
        float[] r = new float[l.size()];
        for (int k = 0; k < r.length; k++) r[k] = ((Number) l.get(k)).floatValue();
        return r;
    }

    @SuppressWarnings("unchecked")
    public static int[] ints(Object lista) {
        List<Object> l = (List<Object>) lista;
        int[] r = new int[l.size()];
        for (int k = 0; k < r.length; k++) r[k] = ((Number) l.get(k)).intValue();
        return r;
    }
}
