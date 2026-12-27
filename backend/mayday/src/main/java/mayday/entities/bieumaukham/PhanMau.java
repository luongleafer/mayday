package mayday.entities.bieumaukham;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mayday.dto.requests.CreateSectionRequest;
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
        thuTu = data.order();
        batBuoc = data.isRequired();
        nguoiTraLoi = NguoiTraLoiType.fromString(data.filledBy());
    }

    @OneToMany(mappedBy = "phanMau", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("thuTu ASC")
    private List<CauHoi> questions;

    public PhanMau() {

    }
}
