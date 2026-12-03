package ru.bloodhelper.client.lyrics;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Only moves explicit guest credits; never strips live/remix/radio/sped-up version labels. */
final class LyricsIdentity {
    record Track(String title, String artist) {}
    private static final Pattern GUEST = Pattern.compile("(?iu)\\s*(?:\\(|\\[)\\s*(?:feat\\.?|ft\\.?|featuring|п\\.у\\.)\\s+([^\\[\\]()]+)(?:\\)|\\])\\s*$");
    static Track track(String title, String artist) {
        var guest = GUEST.matcher(title);
        if (!guest.find()) return new Track(title, artist);
        String credit = guest.group(1).strip();
        String combined = artist.isBlank() ? credit : artists(artist).containsAll(artists(credit)) ? artist : artist + "; " + credit;
        return new Track(title.substring(0, guest.start()).strip(), combined);
    }
    static boolean matches(String title, String artist, String candidateTitle, String candidateArtist) {
        Track expected = track(title, artist), candidate = track(candidateTitle, candidateArtist);
        if (!normalize(expected.title()).equals(normalize(candidate.title())) || candidateArtist.isBlank()) return false;
        if (artist.isBlank()) return expected.artist().isBlank() || artists(candidate.artist()).containsAll(artists(expected.artist()));
        return normalize(expected.artist()).equals(normalize(candidate.artist())) || artists(expected.artist()).equals(artists(candidate.artist()));
    }
    private static Set<String> artists(String value) {
        return Arrays.stream(value.split("(?iu)\\s+(?:feat\\.?|ft\\.?|featuring|x|×|п\\.у\\.)\\s+|[,;&、/]+"))
                .map(LyricsIdentity::normalize).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
    }
    static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ").strip();
    }
}
