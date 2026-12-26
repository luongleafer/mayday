package mayday.utils;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FuzzySearchTest {
    @Test
    void foldsVietnameseAndRanksExactPhraseBeforePartialAndTypos() {
        var query = FuzzySearch.query("DONG anh");
        var exact = query.match(List.of("Đông Anh"));
        var longer = query.match(List.of("Đông Anh Minh"));
        var partial = query.match(List.of("Đông"));
        assertTrue(FuzzySearch.BEST_FIRST.compare(exact, longer) < 0);
        assertTrue(FuzzySearch.BEST_FIRST.compare(longer, partial) < 0);
        assertTrue(FuzzySearch.query("dnog").match(List.of("Đông")).matches());
        assertTrue(FuzzySearch.query("don").match(List.of("Đông")).matches());
        assertFalse(FuzzySearch.query("zzzz").match(List.of("Đông Anh")).matches());
    }

    @Test
    void numericIdentifiersNeverUseTypoTolerance() {
        assertTrue(FuzzySearch.query("0901234567").match(List.of("090 123 4567")).matches());
        assertTrue(FuzzySearch.query("090 123 4567").match(List.of("0901234567")).exact());
        assertFalse(FuzzySearch.query("0901234568").match(List.of("0901234567")).matches());
        assertFalse(FuzzySearch.query("P102").match(List.of("P103")).matches());
        assertFalse(FuzzySearch.query("an").match(List.of("em")).matches());
    }

    @Test
    void matchesAcrossFieldsAndHandlesRepeatedTermsNullAndPunctuation() {
        var match = FuzzySearch.query("da lieu trung tam da").match(Arrays.asList("Da liễu", null, "Trung tâm"));
        assertEquals(4, match.matchedTerms());
        assertTrue(FuzzySearch.query("---").isEmpty());
        assertFalse(FuzzySearch.query(null).match(List.of("Bất kỳ")).matches());
    }
}
