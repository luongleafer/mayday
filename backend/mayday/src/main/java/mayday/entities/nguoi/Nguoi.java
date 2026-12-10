package mayday.entities.nguoi;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.annotation.Nullable;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mayday.dto.requests.SignUpRequest;
import mayday.exceptions.InvalidParameterValueException;
import mayday.utils.TextUtils;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.CurrentTimestamp;
import org.hibernate.annotations.SourceType;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.security.core.parameters.P;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;

@Entity
@Table(name = "nguoi")
@Getter
@Setter
@NoArgsConstructor
public class Nguoi {


    public Nguoi(String fullName, Gender gender, String phoneNumber) {
        hoTen = fullName;
        gioiTinh = gender;
        soDienThoai = phoneNumber;
    }

    public Nguoi(SignUpRequest request) {
        hoTen = request.getFullName();
        gioiTinh = TextUtils.parseGender(request.getGender());
        soDienThoai = request.getPhone();
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maNguoi;

    private String hoTen;

    private LocalDate ngaySinh;

    @Enumerated(EnumType.STRING)
    private Gender gioiTinh;

    private String soDienThoai;

    private String diaChiTinhTp;

    private String diaChiXaPhuong;

    private String diaChiSoNhaThonPho;

    @CurrentTimestamp(source = SourceType.DB)
    private OffsetDateTime thoiDiemTao;

    @CurrentTimestamp(source = SourceType.DB)
    private OffsetDateTime thoiDiemCapNhat;

    @JsonIgnore
    @OneToOne(mappedBy = "nguoi")
    private TaiKhoan taiKhoan;

    @JsonIgnore
    @OneToOne(mappedBy = "nguoi")
    @Nullable
    private NhanVien nhanVien;

}
