package mayday.entities.phienkham;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.nguoi.NhanVien;
import mayday.entities.hosobenhan.BenhAnType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Entity
@Table(name = "phienkham")
@Getter
@Setter
public class PhienKham {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long maPhienKham;

    @Column(insertable = false, updatable = false)
    private Long maHoSo;

    @JsonIgnore
    public HoSoBenhAn getHoSoBenhAn() {
        return hoSoBenhAn;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maHoSo", referencedColumnName = "maHoSo")
    private HoSoBenhAn hoSoBenhAn;


    @OneToOne(mappedBy = "phienKham", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JsonIgnore
    PhienKhamCap phienKhamCap;

    @OneToOne(mappedBy = "phienKham", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JsonIgnore
    PhienKhamMan phienKhamMan;

    @Column(insertable = false, updatable = false)
    private Long maBacSi;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maBacSi", referencedColumnName = "maNhanVien")
    @Setter
    private NhanVien bacSi;

    @OneToMany(fetch = FetchType.EAGER, mappedBy = "phienKham")
    private List<DauHieuSinhTon> bangDauHieuSinhTon;

    private Long maPhongKham;

    private String loaiBenhAn;

    @Column(updatable = false, insertable = false)
    private Long maSubtypeCap;

    @Column(insertable = false, updatable = false)
    private Long maSubtypeMan;

    private LocalDate ngayKham;

    private Integer lanKhamThu;


    private String loaiPhienKham;

    private Boolean luuHuyetThanh;

    private Boolean sot;

    @Column(name = "sot_nhiet_do_c")
    private BigDecimal sotNhietDoC;

    private LocalDate ngayHenTaiKham;

    private String tomTatBuoiKham;

    private String huongXuTriLanSau;

    @Setter
    private String danDo;

    @Column(insertable = false, updatable = false)
    private Long maMau;

    @ManyToOne
    @JoinColumn(name = "maMau", referencedColumnName = "maMau")
    private MauBieu mauBieu;

    @JsonIgnore
    public PhienKhamCap getPhienKhamCap() {
        return phienKhamCap;
    }

    @JsonIgnore
    public PhienKhamMan getPhienKhamMan() {
        return phienKhamMan;
    }

    @JsonIgnore
    public NhanVien getBacSi() {
        return bacSi;
    }

    @JsonIgnore
    public List<DauHieuSinhTon> getBangDauHieuSinhTon() {
        return bangDauHieuSinhTon;
    }
}
