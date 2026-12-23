package mayday.repositories;

import jakarta.validation.constraints.NotBlank;
import mayday.entities.bieumaukham.MauBieu;
import org.hibernate.validator.constraints.Length;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MauBieuRepository extends JpaRepository<MauBieu, Long> {
    List<MauBieu> findMauBieuByMaCode(String maCode);


    boolean existsMauBieuByMaCodeAndPhienBan(String maCode, Integer phienBan);
}
