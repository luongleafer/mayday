package mayday.entities.bieumaukham;

import lombok.Getter;

@Getter
public enum LoaiCauHoiType {
    CHU("text"),
    SO("number"),
    NGAY("date"),
    CO_KHONG("yesno"),
    CHON_MOT("radio"),
    CHON_NHIEU("checkbox");

    private final String stringValue;

    LoaiCauHoiType(String value) {
        stringValue = value;
    }

    public static LoaiCauHoiType fromString(String value) throws IllegalArgumentException {
        for (var enumValue : LoaiCauHoiType.values()) {
            if (enumValue.stringValue.equals(value)) return enumValue;
        }
        throw new IllegalArgumentException();
    }


}
