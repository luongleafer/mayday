package mayday.repositories;

import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.bieumaukham.TrangThaiMauType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MauBieuRepository extends JpaRepository<MauBieu, Long> {
    List<MauBieu> findMauBieuByMaCode(String maCode);

    Page<MauBieu> findMauBieuByTrangThai(TrangThaiMauType trangThai, Pageable pageable);

    boolean existsMauBieuByMaCodeAndPhienBan(String maCode, Integer phienBan);

    @Query("""
            select m from MauBieu m
            where m.loaiMauTheoDanhMuc.maLoaiMau = :loaiMau
              and m.trangThai = :trangThai
            """)
    Optional<MauBieu> findByLoaiMauAndTrangThai(
            @Param("loaiMau") String loaiMau,
            @Param("trangThai") TrangThaiMauType trangThai
    );
}
