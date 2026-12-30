package mayday.repositories;

import mayday.entities.bieumaukham.PhieuTraLoi;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PhieuTraLoiRepository extends JpaRepository<PhieuTraLoi, Long> {
    List<PhieuTraLoi> findByMaPhienKham(Long maPhienKham);
}
