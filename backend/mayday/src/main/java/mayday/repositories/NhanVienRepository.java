package mayday.repositories;

import mayday.entities.nguoi.Nguoi;
import mayday.entities.nguoi.NhanVien;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

public interface NhanVienRepository extends JpaRepository<NhanVien, Long> {
    @Query(value = "select set_config('mayday.ma_nguoi', cast(:id as varchar), true)", nativeQuery = true)
    void setSessionDoctor(@Param("id") long id);

    @Query("select fn_bac_si_hien_tai()")
    Long getSessionDoctor();

   
}
