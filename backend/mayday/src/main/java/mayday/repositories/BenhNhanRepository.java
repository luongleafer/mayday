package mayday.repositories;

import mayday.entities.nguoi.BenhNhan;
import mayday.entities.nguoi.Gender;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BenhNhanRepository extends JpaRepository<BenhNhan, Long> {
    @Query("SELECT b FROM BenhNhan b JOIN b.nguoi n WHERE " +
            "(:tuKhoa IS NULL OR n.hoTen LIKE %:tuKhoa% OR n.soDienThoai LIKE %:tuKhoa%) AND " +
            "(:gioiTinh IS NULL OR n.gioiTinh = :gioiTinh) AND " +
            "(:namBatDau IS NULL OR YEAR(n.ngaySinh) >= :namBatDau) AND " +
            "(:namKetThuc IS NULL OR YEAR(n.ngaySinh) <= :namKetThuc)")
    Page<BenhNhan> timKiemBenhNhan(
            @Param("tuKhoa") String tuKhoa,
            @Param("gioiTinh") Gender gioiTinh,
            @Param("namBatDau") Integer namBatDau,
            @Param("namKetThuc") Integer namKetThuc,
            Pageable pageable
    );

    @Query("""
            select new mayday.dto.PatientItemDto(b.maBenhNhan, n.hoTen, n.soDienThoai, n.gioiTinh, year(n.ngaySinh),
                    n.diaChiTinhTp, n.diaChiXaPhuong, n.diaChiSoNhaThonPho, b.maHis, b.ngheNghiep,
                    b.danToc, b.bhytGiaTriDen, b.bhytSoThe, b.nguoiNhaHoTenDiaChi, b.nguoiNhaSoDienThoai)
            from BenhNhan b join b.nguoi n
            where (:gender is null or n.gioiTinh = :gender)
              and (:minYear is null or year(n.ngaySinh) >= :minYear)
              and (:maxYear is null or year(n.ngaySinh) <= :maxYear)
            """)
    java.util.List<mayday.dto.PatientItemDto> searchCandidates(@Param("gender") Gender gender,
            @Param("minYear") Integer minYear, @Param("maxYear") Integer maxYear);

    @Query("select b from BenhNhan b " +
            "join fetch b.nguoi " +
            "join fetch b.nguoi.taiKhoan " +
            "join fetch b.nguoi.taiKhoan.vaiTro " +
            "where b.maBenhNhan = :id")
    Optional<BenhNhan> loadPatient(Long id);
}
