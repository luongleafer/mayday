package mayday.services;

import mayday.dto.PatientItemDto;
import java.text.Collator;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

final class PatientSearch {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern WORDS = Pattern.compile("[\\p{L}\\p{N}]+");

    private static List<String> words(String value) {
        String folded = MARKS.matcher(Normalizer.normalize(Objects.toString(value, ""), Normalizer.Form.NFD))
                .replaceAll("").toLowerCase(Locale.ROOT).replace('đ', 'd');
        return WORDS.matcher(folded).results().map(m -> m.group()).toList();
    }

    private static int quality(String term, String word) {
        if (word.equals(term)) return 3;
        if (word.contains(term)) return 2;
        if (term.length() < 3 || Math.abs(term.length() - word.length()) > 1 ||
                !term.chars().allMatch(Character::isLetter) || !word.chars().allMatch(Character::isLetter)) return 0;
        int i = 0;
        while (i < Math.min(term.length(), word.length()) && term.charAt(i) == word.charAt(i)) i++;
        if (term.length() > word.length()) return term.substring(i + 1).equals(word.substring(i)) ? 1 : 0;
        if (word.length() > term.length()) return word.substring(i + 1).equals(term.substring(i)) ? 1 : 0;
        if (term.substring(i + 1).equals(word.substring(i + 1))) return 1;
        return i + 1 < term.length() && term.charAt(i) == word.charAt(i + 1)
                && term.charAt(i + 1) == word.charAt(i) && term.substring(i + 2).equals(word.substring(i + 2)) ? 1 : 0;
    }

    private record Hit(PatientItemDto patient, int matches, boolean exact, int score) {}

    static List<PatientItemDto> ranked(List<PatientItemDto> candidates, String keyword, String sortBy, boolean desc) {
        var phrase = words(keyword);
        var terms = new LinkedHashSet<>(phrase);
        var hits = new ArrayList<Hit>();
        for (var patient : candidates) {
            var name = words(patient.getFullName());
            var phone = words(patient.getPhone());
            var fields = new ArrayList<>(name);
            fields.addAll(phone);
            int count = 0, score = 0;
            for (String term : terms) {
                int best = fields.stream().mapToInt(word -> quality(term, word)).max().orElse(0);
                if (best > 0) count++;
                score += best;
            }
            if (count > 0) hits.add(new Hit(patient, count, name.equals(phrase) || phone.equals(phrase), score));
        }
        Comparator<Hit> order = Comparator.comparingInt(Hit::matches).thenComparing(Hit::exact)
                .thenComparingInt(Hit::score).reversed();
        if (sortBy != null) {
            var collator = Collator.getInstance(Locale.forLanguageTag("vi"));
            order = Comparator.comparing(h -> "phone".equals(sortBy) ? h.patient.getPhone() : h.patient.getFullName(),
                    Comparator.nullsLast(collator));
            if (desc) order = order.reversed();
        }
        return hits.stream().sorted(order.thenComparing(h -> h.patient.getUserId())).map(Hit::patient).toList();
    }
}
