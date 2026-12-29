package mayday.repositories;

import mayday.entities.thuoc.Thuoc;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ThuocRepository extends JpaRepository<Thuoc, String> {
    Optional<Thuoc> findFirstByTenThuocIgnoreCase(String tenThuoc);

    List<Thuoc> findAllByOrderByTenThuocAsc();
}
