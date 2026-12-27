package mayday.dto.responses;

/** A navigation suggestion, not a full facility detail response. */
public record FacilitySearchItem(String type, Long id, String name, String context, String path) {}
