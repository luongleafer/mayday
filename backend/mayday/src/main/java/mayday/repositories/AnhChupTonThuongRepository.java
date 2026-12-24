package mayday.repositories;

import mayday.entities.lesion.AnhChupTonThuong;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AnhChupTonThuongRepository extends JpaRepository<AnhChupTonThuong, Long> {

    @EntityGraph(attributePaths = {"tepDinhKem"})
    List<AnhChupTonThuong> findByViTriTonThuong_MaViTriTonThuongOrderByThoiDiemChupAscMaAnhAsc(
            Long maViTriTonThuong
    );
}
