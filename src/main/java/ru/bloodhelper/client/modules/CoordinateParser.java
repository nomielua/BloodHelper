package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Coordinate triples and explicit axis pairs, with bounds that exclude dates and version strings. */
public final class CoordinateParser {
    public static final int MAX_TEXT = 4096;
    public static final int MAX_MATCHES = 8;
    public record Coordinate(int start, int end, int x, Integer y, int z) {}
    private static final String NUMBER = "([+-]?\\d{1,8})(?![\\p{L}\\p{N}_./+-])";
    private static final String SEPARATOR = "[\\s,;]+";
    private static final String START = "(?<![\\p{L}\\p{N}_/])";
    private static final Pattern AXES = Pattern.compile(START + "x\\s*[:=]?\\s*" + NUMBER + SEPARATOR
            + "(?:y\\s*[:=]?\\s*" + NUMBER + SEPARATOR + ")?z\\s*[:=]?\\s*" + NUMBER,
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern LABELLED = Pattern.compile(START + "(?:coords?|coordinates?|коорд(?:ы|инаты)?|корды|xyz)\\s*[:=]\\s*"
            + NUMBER + SEPARATOR + NUMBER + "(?:" + SEPARATOR + NUMBER + ")?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TRIPLE = Pattern.compile("(?<![\\p{L}\\p{N}_./+-])" + NUMBER + SEPARATOR + NUMBER + SEPARATOR + NUMBER);
    private CoordinateParser() {}

    public static List<Coordinate> find(String text) {
        if (text == null || text.isEmpty() || text.length() > MAX_TEXT) return List.of();
        List<Coordinate> candidates = new ArrayList<>();
        Matcher axes = AXES.matcher(text);
        while (axes.find() && candidates.size() < MAX_MATCHES * 2) {
            add(candidates, axes.start(), axes.end(), axes.group(1), axes.group(2), axes.group(3));
        }
        Matcher labelled = LABELLED.matcher(text);
        while (labelled.find() && candidates.size() < MAX_MATCHES * 3) {
            add(candidates, labelled.start(), labelled.end(), labelled.group(1),
                    labelled.group(3) == null ? null : labelled.group(2),
                    labelled.group(3) == null ? labelled.group(2) : labelled.group(3));
        }
        Matcher triples = TRIPLE.matcher(text);
        while (triples.find() && candidates.size() < MAX_MATCHES * 4) {
            if (continuesNumbers(text, triples.start() - 1, -1) || continuesNumbers(text, triples.end(), 1)) continue;
            add(candidates, triples.start(), triples.end(), triples.group(1), triples.group(2), triples.group(3));
        }
        candidates.sort(Comparator.comparingInt(Coordinate::start));
        List<Coordinate> result = new ArrayList<>();
        int end = -1;
        for (var item : candidates) if (item.start >= end) {
            result.add(item); end = item.end;
            if (result.size() == MAX_MATCHES) break;
        }
        return List.copyOf(result);
    }

    private static boolean continuesNumbers(String text, int at, int direction) {
        while (at >= 0 && at < text.length() && (Character.isWhitespace(text.charAt(at)) || text.charAt(at) == ',' || text.charAt(at) == ';')) at += direction;
        return at >= 0 && at < text.length() && (Character.isDigit(text.charAt(at)) || text.charAt(at) == '+' || text.charAt(at) == '-');
    }

    private static void add(List<Coordinate> results, int start, int end, String xText, String yText, String zText) {
        try {
            int x = Integer.parseInt(xText), z = Integer.parseInt(zText);
            Integer y = yText == null ? null : Integer.valueOf(yText);
            if (x < -30_000_000 || x > 30_000_000 || z < -30_000_000 || z > 30_000_000
                    || y != null && (y < -2048 || y > 2048)) return;
            results.add(new Coordinate(start, end, x, y, z));
        } catch (NumberFormatException ignored) { /* bounded invalid input */ }
    }
}
