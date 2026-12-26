package mayday.services;

import mayday.dto.PatientItemDto;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PatientSearchTest {
    @Test
    void ranksMatchesBeforePaginationAndRespectsExplicitPhoneOrder() {
        var a = PatientItemDto.builder().userId(1L).fullName("Đông").phone("0902").build();
        var b = PatientItemDto.builder().userId(2L).fullName("Đông Anh").phone("0901").build();
        var c = PatientItemDto.builder().userId(3L).fullName("Đông Anh Minh").phone("0903").build();
        var patients = List.of(c, a, b);
        assertEquals(List.of(b, c, a), PatientSearch.ranked(patients, "DONG anh", null, false));
        assertEquals(List.of(a, b, c), PatientSearch.ranked(patients, "dnog", null, false));
        assertEquals(List.of(c, a, b), PatientSearch.ranked(patients, "dong", "phone", true));
        assertEquals(List.of(), PatientSearch.ranked(patients, "0904", null, false));
    }
}
