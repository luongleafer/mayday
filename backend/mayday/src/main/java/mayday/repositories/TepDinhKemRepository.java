package mayday.repositories;

import mayday.entities.lesion.TepDinhKem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TepDinhKemRepository extends JpaRepository<TepDinhKem, Long> {

    List<TepDinhKem> findByTaiKhoan_MaTaiKhoanOrderByThoiDiemTaoDesc(Long maTaiKhoan);

    Optional<TepDinhKem> findByMaTepDinhKemAndTaiKhoan_MaTaiKhoan(
            Long maTepDinhKem,
            Long maTaiKhoan
    );
}
