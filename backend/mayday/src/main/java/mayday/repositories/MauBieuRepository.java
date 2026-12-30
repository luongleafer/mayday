package mayday.repositories;

import mayday.entities.bieumaukham.MauBieu;
import mayday.entities.bieumaukham.TrangThaiMauType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MauBieuRepository extends JpaRepository<MauBieu, Long> {
    List<MauBieu> findMauBieuByMaCode(String maCode);

    Page<MauBieu> findMauBieuByTrangThai(TrangThaiMauType trangThai, Pageable pageable);

    Optional<MauBieu> findByLoaiMauAndTrangThai(String loaiMau, TrangThaiMauType trangThai);

    boolean existsMauBieuByMaCodeAndPhienBan(String maCode, Integer phienBan);

    @Query("select fn_phat_hanh_mau(:templateId)")
    void publishTemplate(Long templateId);
}
