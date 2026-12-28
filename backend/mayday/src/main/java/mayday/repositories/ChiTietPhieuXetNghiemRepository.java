package mayday.repositories;

import mayday.entities.xetnghiem.ChiTietPhieuXetNghiem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChiTietPhieuXetNghiemRepository extends JpaRepository<ChiTietPhieuXetNghiem, Long> {
    List<ChiTietPhieuXetNghiem> findByPhieuYeuCauXetNghiem_MaPhieuXetNghiem(Long maPhieuXetNghiem);
}
