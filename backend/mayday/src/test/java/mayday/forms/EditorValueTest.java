package mayday.forms;

import mayday.entities.bieumaukham.NguoiTraLoiType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class EditorValueTest {

    @Test
    public void testValueForSectionEditor() {
        assertEquals(NguoiTraLoiType.BAC_SI, NguoiTraLoiType.fromString("doctor"));
        assertEquals(NguoiTraLoiType.BENH_NHAN, NguoiTraLoiType.fromString("patient"));
        assertEquals(NguoiTraLoiType.BAC_SI_HOAC_BENH_NHAN, NguoiTraLoiType.fromString("docpat"));
        assertThrows(IllegalArgumentException.class, () -> NguoiTraLoiType.fromString("abc"));
    }

}
