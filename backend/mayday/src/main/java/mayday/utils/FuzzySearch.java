package mayday.utils;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Accent-insensitive token matching; one typo is allowed only in alphabetic words. */
public final class FuzzySearch {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern WORDS = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final Pattern PHONE = Pattern.compile("[+\\d\\s().-]+");

    private FuzzySearch() {}

    public record Match(int matchedTerms, boolean exact, int score) {
        public boolean matches() { return matchedTerms > 0; }
    }

    public static final Comparator<Match> BEST_FIRST = Comparator.comparingInt(Match::matchedTerms)
            .thenComparing(Match::exact).thenComparingInt(Match::score).reversed();

    public static Query query(String keyword) { return new Query(tokens(keyword)); }

    public static final class Query {
        private final List<String> phrase;
        private final Collection<String> terms;

        private Query(List<String> phrase) {
            this.phrase = phrase;
            this.terms = new LinkedHashSet<>(phrase);
        }

        public boolean isEmpty() { return terms.isEmpty(); }

        public Match match(Collection<String> fields) {
            var words = new ArrayList<String>();
            boolean exact = false;
            for (String field : fields) {
                var value = tokens(field);
                words.addAll(value);
                if (!phrase.isEmpty() && phrase.equals(value)) exact = true;
            }
            int matches = 0, score = 0;
            for (String term : terms) {
                int best = words.stream().mapToInt(word -> quality(term, word)).max().orElse(0);
                if (best > 0) matches++;
                score += best;
            }
            return new Match(matches, exact, score);
        }
    }

    private static List<String> tokens(String text) {
        String value = MARKS.matcher(Normalizer.normalize(Objects.toString(text, ""), Normalizer.Form.NFD))
                .replaceAll("").toLowerCase(Locale.ROOT).replace('đ', 'd').trim();
        if (PHONE.matcher(value).matches()) {
            String digits = value.replaceAll("\\D", "");
            return digits.isEmpty() ? List.of() : List.of(digits);
        }
        return WORDS.matcher(value).results().map(match -> match.group()).toList();
    }

    private static int quality(String term, String word) {
        if (term.equals(word)) return 3;
        if (word.contains(term)) return 2;
        if (term.length() < 3 || Math.abs(term.length() - word.length()) > 1
                || !term.chars().allMatch(Character::isLetter) || !word.chars().allMatch(Character::isLetter)) return 0;
        int i = 0;
        while (i < Math.min(term.length(), word.length()) && term.charAt(i) == word.charAt(i)) i++;
        if (term.length() > word.length()) return term.substring(i + 1).equals(word.substring(i)) ? 1 : 0;
        if (word.length() > term.length()) return word.substring(i + 1).equals(term.substring(i)) ? 1 : 0;
        if (term.substring(i + 1).equals(word.substring(i + 1))) return 1;
        return i + 1 < term.length() && term.charAt(i) == word.charAt(i + 1)
                && term.charAt(i + 1) == word.charAt(i) && term.substring(i + 2).equals(word.substring(i + 2)) ? 1 : 0;
    }
}
