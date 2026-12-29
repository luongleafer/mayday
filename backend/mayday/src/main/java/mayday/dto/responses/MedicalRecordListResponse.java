package mayday.dto.responses;

import com.fasterxml.jackson.annotation.JsonProperty;
import mayday.dto.MedicalRecordListItem;

import java.util.List;

public record MedicalRecordListResponse(
        @JsonProperty("items") List<MedicalRecordListItem> items,
        @JsonProperty("total_records") long totalRecords
) {
}
