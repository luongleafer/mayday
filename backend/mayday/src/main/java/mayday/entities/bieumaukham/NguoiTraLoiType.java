package mayday.entities.bieumaukham;

import lombok.Getter;
import mayday.exceptions.api.InvalidParameterValueException;

@Getter
public enum NguoiTraLoiType {
    BAC_SI("doctor"),
    BENH_NHAN("patient"),
    BAC_SI_HOAC_BENH_NHAN("docpat");

    private final String stringValue;

    NguoiTraLoiType(String value) {
        stringValue = value;
    }

    public static NguoiTraLoiType fromString(String value) throws IllegalArgumentException {
        for (var enumValue : NguoiTraLoiType.values()) {
            if (enumValue.stringValue.equals(value)) return enumValue;
        }
        throw new IllegalArgumentException();
    }

}
