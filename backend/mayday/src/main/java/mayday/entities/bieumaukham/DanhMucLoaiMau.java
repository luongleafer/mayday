package mayday.entities.bieumaukham;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "danhmucloaimau")
public class DanhMucLoaiMau {
    @Id
    @Column(length = 30)
    private String maLoaiMau;


    @Column(length = 150)
    private String tenLoai;

    private String moTa;
}
