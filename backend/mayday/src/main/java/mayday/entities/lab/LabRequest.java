package mayday.entities.lab;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "phieuyeucauxetnghiem")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LabRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_phieu_xet_nghiem")
    private Long id;

    @Column(name = "ma_ho_so", nullable = false)
    private Long medicalRecordId;

    @Column(name = "ma_bac_si", nullable = false)
    private Long requestedBy;

    @Builder.Default
    @Column(name = "trang_thai", nullable = false)
    private String status = "pending";

    @Column(name = "ghi_chu", columnDefinition = "text")
    private String note;

    @Builder.Default
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Builder.Default
    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    @Builder.Default
    @OneToMany(mappedBy = "labRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LabRequestItem> items = new ArrayList<>();

    public void addItem(LabRequestItem item) {
        items.add(item);
        item.setLabRequest(this);
    }
}
