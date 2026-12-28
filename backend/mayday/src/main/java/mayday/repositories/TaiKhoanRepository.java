package mayday.repositories;

import mayday.entities.nguoi.TaiKhoan;
import mayday.entities.qa.Option;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface TaiKhoanRepository extends JpaRepository<TaiKhoan, Long> {
    boolean existsByTenDangNhap(String tenDangNhap);

    Optional<TaiKhoan> findByTenDangNhap(String username);

    Optional<TaiKhoan> findByNguoi_MaNguoi(Long maNguoi);

    void deleteTaiKhoanByTenDangNhap(String username);

    @Query("select a from TaiKhoan a join fetch a.nguoi join fetch a.vaiTro where a.tenDangNhap = :username")
    Optional<TaiKhoan> loadAccountByUsername(String username);

    @Query("select a.nguoi.maNguoi from TaiKhoan  a where a.maTaiKhoan = :accountId")
    Optional<Long> loadPersonIdByAccountId(Long accountId);

    @Query("""
            select a.maTaiKhoan from TaiKhoan a
            where a.nguoi.maNguoi = :personId and a.trangThaiHoatDong = true
            """)
    Optional<Long> findActiveAccountIdByPersonId(Long personId);
    @Query("select a from TaiKhoan a join fetch a.vaiTro where a.maVaiTro = :maVaiTro fetch first 1 rows only")
    Optional<TaiKhoan> findFirstByMaVaiTro(Long maVaiTro);

    @Query("select a from TaiKhoan a join fetch a.vaiTro where a.maNguoi = :personId")
    Optional<TaiKhoan> loadAccountByPersonId(Long personId);

    @Query("select a from TaiKhoan a join fetch a.nguoi join fetch a.vaiTro order by a.maTaiKhoan")
    Page<TaiKhoan> loadAllAccounts(Pageable page);

    @Query("select a from TaiKhoan a join fetch a.nguoi join fetch a.vaiTro where a.maVaiTro = :roleId order by a.maTaiKhoan")
    Page<TaiKhoan> loadAllAccountsByRoleId(Long roleId, Pageable page);

    boolean existsByMaNguoi(Long maNguoi);

    Optional<TaiKhoan> findByMaNguoi(Long maNguoi);
}
