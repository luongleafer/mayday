package mayday.services;

import mayday.dto.PatientItemDto;
import mayday.utils.FuzzySearch;
import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class PatientSearch {
    private record Hit(PatientItemDto patient, FuzzySearch.Match match) {}

    static List<PatientItemDto> ranked(List<PatientItemDto> candidates, String keyword, String sortBy, boolean desc) {
        var query = FuzzySearch.query(keyword);
        Comparator<Hit> order = keyword == null
                ? Comparator.comparing(hit -> hit.patient.getUserId())
                : Comparator.comparing(Hit::match, FuzzySearch.BEST_FIRST);
        if ("user_id".equals(sortBy)) {
            Comparator<Long> ids = Comparator.naturalOrder();
            if (desc) ids = ids.reversed();
            order = Comparator.comparing(hit -> hit.patient.getUserId(), Comparator.nullsLast(ids));
        } else if (sortBy != null) {
            var collator = Collator.getInstance(Locale.forLanguageTag("vi"));
            Comparator<String> values = collator::compare;
            if (desc) values = values.reversed();
            order = Comparator.comparing(hit -> "phone".equals(sortBy) ? hit.patient.getPhone() : hit.patient.getFullName(),
                    Comparator.nullsLast(values));
        }
        return candidates.stream()
                .map(patient -> new Hit(patient, query.match(Arrays.asList(patient.getFullName(), patient.getPhone()))))
                .filter(hit -> keyword == null || hit.match.matches())
                .sorted(order.thenComparing(hit -> hit.patient.getUserId()))
                .map(Hit::patient).toList();
    }
}
