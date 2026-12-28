package mayday.services;

import mayday.dto.PatientItemDto;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PatientSearchTest {
    @Test
    void explicitSortAlsoWorksWithoutAKeywordAndKeepsMissingValuesLast() {
        var dong = PatientItemDto.builder().userId(1L).fullName("Đông").phone("0902").build();
        var mai = PatientItemDto.builder().userId(2L).fullName("Mai").phone("0901").build();
        var missing = PatientItemDto.builder().userId(3L).build();
        var patients = List.of(mai, missing, dong);
        assertEquals(List.of(dong, mai, missing), PatientSearch.ranked(patients, null, "full_name", false));
        assertEquals(List.of(mai, dong, missing), PatientSearch.ranked(patients, null, "full_name", true));
        assertEquals(List.of(dong, mai, missing), PatientSearch.ranked(patients, null, "phone", true));
        assertEquals(List.of(dong, mai, missing), PatientSearch.ranked(patients, null, null, false));
        assertEquals(List.of(), PatientSearch.ranked(patients, "---", "full_name", false));
    }

    @Test
    void foldsVietnameseNamesAndKeepsEqualSortValuesInStableIdOrder() {
        var first = PatientItemDto.builder().userId(1L).fullName("Nguyễn Văn An").phone("0901").build();
        var second = PatientItemDto.builder().userId(2L).fullName("Nguyễn Văn An").phone("0902").build();
        var other = PatientItemDto.builder().userId(3L).fullName("Đỗ Bình").phone("0903").build();
        var patients = List.of(second, other, first);
        assertEquals(List.of(first, second), PatientSearch.ranked(patients, "NGUYEN VAN AN", "full_name", true));
        assertEquals(List.of(other), PatientSearch.ranked(patients, "do binh", null, false));
    }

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
