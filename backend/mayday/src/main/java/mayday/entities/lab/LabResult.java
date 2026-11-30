package mayday.entities.lab;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "ketquaxetnghiem")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LabResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ma_ket_qua_xn")
    private Long id;

    @JsonIgnore
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ma_chi_tiet_xn", nullable = false)
    private LabRequestItem labRequestItem;

    @Column(name = "gia_tri_ket_qua", columnDefinition = "text")
    private String resultValue;

    @Column(name = "bac_si_ket_luan")
    private Long concludedBy;

    @Column(name = "ghi_chu_ket_qua", columnDefinition = "text")
    private String resultNote;

    @Builder.Default
    @Column(name = "thoi_diem_tao", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Builder.Default
    @Column(name = "thoi_diem_cap_nhat", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();
}
