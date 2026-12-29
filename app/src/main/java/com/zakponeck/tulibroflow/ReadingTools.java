package com.zakponeck.tulibroflow;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Herramientas de estudio 100% offline de Tu Libro Flow.
 * Código original: resumen extractivo, palabras clave, tiempo de lectura,
 * plan para terminar, diccionario personal en texto y repaso de vocabulario.
 * No usa red, no inventa contenido: el resumen elige frases reales del libro.
 */
final class ReadingTools {
    private ReadingTools() { }

    private static final Pattern WORD = Pattern.compile("[\\p{L}][\\p{L}'-]{2,}");
    private static final Set<String> STOP = new HashSet<>();
    static {
        String[] stop = {
            "que","los","las","una","uno","unos","unas","del","por","para","con","sin","sobre",
            "entre","desde","hasta","como","pero","mas","muy","tambien","también","esta","este",
            "esto","estas","estos","esa","ese","eso","esas","esos","sus","son","fue","ser","han",
            "hay","era","eran","estaba","estaban","tiene","tienen","tenia","tenía","cuando","donde",
            "dónde","quien","quién","cual","cuál","todo","toda","todos","todas","otro","otra",
            "otros","otras","mismo","misma","cada","solo","sólo","ya","no","si","sí","se","su",
            "al","lo","le","les","me","te","nos","mi","tu","él","ella","ellos","ellas","nosotros",
            "the","and","for","with","that","this","from","were","was","are","his","her","they",
            "them","then","than","into","upon","over","under","about","would","could","should"
        };
        Collections.addAll(STOP, stop);
    }

    static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}+", "").trim();
    }

    static int wordCount(String text) {
        if (text == null || text.trim().isEmpty()) return 0;
        int count = 0;
        Matcher m = WORD.matcher(text);
        while (m.find()) count++;
        // Palabras cortas (de, la, y) también cuentan para tiempo de lectura.
        String[] rough = text.trim().split("\\s+");
        return Math.max(count, rough.length);
    }

    static int readingMinutes(String text, int wordsPerMinute) {
        int wpm = Math.max(60, Math.min(600, wordsPerMinute));
        int words = wordCount(text);
        if (words == 0) return 0;
        return Math.max(1, (int) Math.ceil(words / (double) wpm));
    }

    static Map<String, Integer> keywordCounts(String text) {
        Map<String, Integer> counts = new HashMap<>();
        if (text == null) return counts;
        Matcher m = WORD.matcher(text.toLowerCase(Locale.ROOT));
        while (m.find()) {
            String w = m.group();
            String key = normalize(w);
            if (key.length() < 4 || STOP.contains(w) || STOP.contains(key)) continue;
            counts.put(key, counts.containsKey(key) ? counts.get(key) + 1 : 1);
        }
        return counts;
    }

    static List<String> keywords(String text, int limit) {
        Map<String, Integer> counts = keywordCounts(text);
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(counts.entrySet());
        Collections.sort(entries, new Comparator<Map.Entry<String, Integer>>() {
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                int byCount = Integer.compare(b.getValue(), a.getValue());
                return byCount != 0 ? byCount : a.getKey().compareTo(b.getKey());
            }
        });
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : entries) {
            if (out.size() >= Math.max(1, limit)) break;
            if (e.getValue() < 2 && out.size() >= 5) break;
            out.add(e.getKey() + " (" + e.getValue() + ")");
        }
        return out;
    }

    static List<String> sentences(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        String clean = text.replace('\r', '\n');
        // Abreviaturas comunes (jurídicas incluidas) no cortan la frase:
        // "El Lic. Brandon citó el Art. 14..." es una sola frase para el resumen.
        clean = clean.replaceAll("(?i)\\b(Lic|Dr|Dra|Sr|Sra|Srta|Ing|Arq|Prof|Art|Arts|Núm|Num|Pág|Pag|Cap|Vol|Ed|Ej|Etc|Vs|Av|Col|Fracc|C\\.P)\\.\\s",
                "$1\\u0001 ");
        // Respeta párrafos y corta por puntuación final.
        String[] parts = clean.split("(?<=[.!?…])\\s+|\\n{2,}");
        for (String part : parts) {
            String s = part.replace('\u0001', '.').replaceAll("\\s+", " ").trim();
            if (s.length() >= 35 && s.length() <= 420) out.add(s);
        }
        return out;
    }

    /**
     * Resumen extractivo: puntúa frases reales por palabras clave del propio
     * texto y por posición, y las devuelve en el orden original.
     */
    static String extractiveSummary(String text, int maxSentences) {
        List<String> sentences = sentences(text);
        if (sentences.isEmpty()) return "";
        int limit = Math.max(1, Math.min(12, maxSentences));
        if (sentences.size() <= limit) return join(sentences, "\n\n");
        Map<String, Integer> counts = keywordCounts(text);
        final double[] scores = new double[sentences.size()];
        for (int i = 0; i < sentences.size(); i++) {
            String s = sentences.get(i);
            Set<String> seen = new HashSet<>();
            Matcher m = WORD.matcher(s.toLowerCase(Locale.ROOT));
            double score = 0;
            int words = 0;
            while (m.find()) {
                String key = normalize(m.group());
                words++;
                if (key.length() >= 4 && !STOP.contains(key) && seen.add(key)) {
                    Integer c = counts.get(key);
                    if (c != null) score += Math.log(1 + c);
                }
            }
            if (words > 0) score /= Math.sqrt(words);
            // Apertura y cierre suelen cargar la idea principal.
            if (i == 0) score += 1.4;
            else if (i < 3) score += 0.55;
            if (i == sentences.size() - 1) score += 0.7;
            scores[i] = score;
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < sentences.size(); i++) order.add(i);
        Collections.sort(order, new Comparator<Integer>() {
            public int compare(Integer a, Integer b) {
                return Double.compare(scores[b], scores[a]);
            }
        });
        List<Integer> chosen = new ArrayList<>(order.subList(0, limit));
        Collections.sort(chosen);
        List<String> out = new ArrayList<>();
        for (int i : chosen) out.add(sentences.get(i));
        return join(out, "\n\n");
    }

    static String join(List<String> parts, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    /** Plan honesto para terminar: minutos y unidades por día. */
    static String finishPlan(int remainingWords, int remainingUnits, int days,
                             int wordsPerMinute, String unitName) {
        int safeDays = Math.max(1, Math.min(365, days));
        remainingWords = Math.max(0, remainingWords);
        remainingUnits = Math.max(0, remainingUnits);
        int wpm = Math.max(60, Math.min(600, wordsPerMinute));
        int minutes = readingMinutesFromWords(remainingWords, wpm);
        int perDay = (int) Math.ceil(minutes / (double) safeDays);
        double unitsPerDay = remainingUnits <= 0 ? 0 : remainingUnits / (double) safeDays;
        StringBuilder sb = new StringBuilder();
        sb.append("Te faltan unas ").append(remainingWords).append(" palabras");
        if (remainingUnits > 0) sb.append(" en ").append(remainingUnits).append(' ').append(unitName);
        sb.append(".\nTiempo estimado: ").append(minutes).append(" min a ")
          .append(wpm).append(" palabras/min.");
        sb.append("\nPlan en ").append(safeDays).append(safeDays == 1 ? " día" : " días")
          .append(": ").append(perDay).append(" min/día");
        if (remainingUnits > 0) {
            sb.append(" · ").append(String.format(Locale.ROOT, "%.1f", unitsPerDay))
              .append(' ').append(unitName).append("/día");
        }
        sb.append('.');
        return sb.toString();
    }

    static int readingMinutesFromWords(int words, int wordsPerMinute) {
        if (words <= 0) return 0;
        int wpm = Math.max(60, Math.min(600, wordsPerMinute));
        return Math.max(1, (int) Math.ceil(words / (double) wpm));
    }

    /**
     * Diccionario offline personal en texto simple.
     * Acepta líneas: palabra<TAB>definición, palabra: definición o palabra = definición.
     * Devuelve mapa normalizado -> "palabra — definición".
     */
    static Map<String, String> parseDictionary(String raw, int maxEntries) {
        Map<String, String> out = new LinkedHashMap<>();
        if (raw == null) return out;
        String[] lines = raw.split("\\n");
        for (String line : lines) {
            if (out.size() >= Math.max(1, maxEntries)) break;
            String s = line.trim();
            if (s.isEmpty() || s.startsWith("#")) continue;
            String word = null, definition = null;
            int tab = s.indexOf('\t');
            if (tab > 0) {
                word = s.substring(0, tab).trim();
                definition = s.substring(tab + 1).trim();
            } else {
                int colon = s.indexOf(':');
                int equals = s.indexOf('=');
                int cut = colon > 0 && (equals < 0 || colon < equals) ? colon : equals;
                if (cut > 0) {
                    word = s.substring(0, cut).trim();
                    definition = s.substring(cut + 1).trim();
                }
            }
            if (word == null || word.isEmpty() || definition == null || definition.isEmpty()) continue;
            if (word.length() > 80 || definition.length() > 600) continue;
            out.put(normalize(word), word + " — " + definition);
        }
        return out;
    }

    static List<String> searchDictionary(Map<String, String> dictionary, String query, int limit) {
        List<String> out = new ArrayList<>();
        if (dictionary == null || query == null) return out;
        String q = normalize(query);
        if (q.isEmpty()) return out;
        // Exacta primero, luego empieza-con, luego contiene.
        String exact = dictionary.get(q);
        if (exact != null) out.add(exact);
        for (Map.Entry<String, String> e : dictionary.entrySet()) {
            if (out.size() >= Math.max(1, limit)) break;
            if (e.getKey().startsWith(q) && !out.contains(e.getValue())) out.add(e.getValue());
        }
        for (Map.Entry<String, String> e : dictionary.entrySet()) {
            if (out.size() >= Math.max(1, limit)) break;
            if ((e.getKey().contains(q) || normalize(e.getValue()).contains(q))
                    && !out.contains(e.getValue())) out.add(e.getValue());
        }
        return out;
    }

    /** Siguiente tarjeta: prioriza las menos repasadas y luego las más falladas. */
    static int nextFlashcard(int total, int[] seen, int[] wrong, int avoid) {
        if (total <= 0) return -1;
        int best = -1;
        double bestScore = -1;
        for (int i = 0; i < total; i++) {
            if (total > 1 && i == avoid) continue;
            int s = seen != null && i < seen.length ? seen[i] : 0;
            int w = wrong != null && i < wrong.length ? wrong[i] : 0;
            double score = (w + 1.0) / (s + 1.0) + (s == 0 ? 2.0 : 0.0);
            if (score > bestScore) { bestScore = score; best = i; }
        }
        return best >= 0 ? best : 0;
    }
}
