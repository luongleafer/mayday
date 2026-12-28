package mayday.entities.bieumaukham;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mayday.dto.requests.CreateSectionRequest;
import mayday.exceptions.api.InvalidParameterValueException;
import org.hibernate.annotations.ColumnDefault;

import java.util.List;

/**
 * Map đến bảng `phanmau`, biểu diễn các phần (sections) của một mẫu khám (template)
 */
@Entity
@Table(name = "phanmau",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"maPhan", "maMau"}),
                @UniqueConstraint(columnNames = {"maMau", "thuTu"})
        }
)
@Getter
public class PhanMau {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maPhan;

    @Column(updatable = false, insertable = false)
    private Long maMau;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "maMau", referencedColumnName = "maMau", nullable = false)
    @Setter
    private MauBieu template;

    @Column(length = 200)
    @Setter
    private String tieuDe;

    @Setter
    private String moTa;

    @Setter
    private Integer thuTu;

    @ColumnDefault("true")
    @Setter
    private Boolean batBuoc;

    @ColumnDefault("'BAC_SI'")
    @Enumerated(value = EnumType.STRING)
    @Setter
    NguoiTraLoiType nguoiTraLoi;

    public PhanMau(MauBieu template, CreateSectionRequest data) {
        this.template = template;
        tieuDe = data.title();
        moTa = "";
        try {
            int order = Integer.parseInt(data.order());
            if (order < 0 || order >= 10000) {
                throw new InvalidParameterValueException();
            }
            thuTu = order;
        } catch (NumberFormatException e) {
            throw new InvalidParameterValueException();
        }
        if (data.isRequired() == null || data.isRequired().equals("0")) {
            batBuoc = false;
        } else if (data.isRequired().equals("1")) {
            batBuoc = true;
        } else throw new InvalidParameterValueException();
        if (data.filledBy() == null)
            nguoiTraLoi = NguoiTraLoiType.BENH_NHAN;
        else {
            nguoiTraLoi = NguoiTraLoiType.fromString(data.filledBy());
        }
    }

    @OneToMany(mappedBy = "phanMau", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("thuTu ASC")
    private List<CauHoi> questions;

    public PhanMau() {

    }
}
