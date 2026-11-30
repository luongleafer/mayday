package mayday.entities.prescription;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "donthuoc")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Prescription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_don_thuoc")
    private Long id;

    @Column(name = "ma_ho_so", nullable = false)
    private Long medicalRecordId;

    @Column(name = "ma_bac_si", nullable = false)
    private Long createdBy;

    @Column(name = "ghi_chu_dieu_tri", columnDefinition = "text")
    private String note;

    @Builder.Default
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Builder.Default
    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    @Builder.Default
    @OneToMany(mappedBy = "prescription", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PrescriptionItem> items = new ArrayList<>();

    public void addItem(PrescriptionItem item) {
        items.add(item);
        item.setPrescription(this);
    }
}
