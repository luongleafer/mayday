package mayday.repositories;

import mayday.entities.lesion.AnhChupTonThuong;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AnhChupTonThuongRepository extends JpaRepository<AnhChupTonThuong, Long> {
}
