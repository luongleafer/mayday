package mayday.repositories;

import mayday.entities.thongbao.ThongBao;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ThongBaoRepository extends JpaRepository<ThongBao, Long> {

    @Query("""
            select t from ThongBao t
            where t.maTaiKhoan = :maTaiKhoan
              and t.thoiDiemXoa is null
              and (t.maUngDung is null or t.maUngDung = :maUngDung)
            order by t.thoiDiemTao desc, t.maThongBao desc
            """)
    Page<ThongBao> findVisibleNotifications(
            @Param("maTaiKhoan") Long maTaiKhoan,
            @Param("maUngDung") String maUngDung,
            Pageable pageable
    );
    @Query("""
            select count(t) from ThongBao t
            where t.maTaiKhoan = :maTaiKhoan
              and t.thoiDiemXoa is null
              and t.thoiDiemDoc is null
              and (t.maUngDung is null or t.maUngDung = :maUngDung)
            """)
    long countUnreadNotifications(
            @Param("maTaiKhoan") Long maTaiKhoan,
            @Param("maUngDung") String maUngDung
    );
}
