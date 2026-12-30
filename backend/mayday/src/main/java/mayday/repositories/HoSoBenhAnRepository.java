package mayday.repositories;

import mayday.entities.hosobenhan.HoSoBenhAn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface HoSoBenhAnRepository extends JpaRepository<HoSoBenhAn, Long> {

    @Modifying
    @Query("update HoSoBenhAn h set h.trangThai = :trangThai where h.maHoSo = :maHoSo")
    void updateTrangThai(@Param(value = "maHoSo") Long maHoSo, @Param(value = "trangThai") String trangThai);


    List<HoSoBenhAn> findByBenhNhan_MaBenhNhan(Long maBenhNhan);

    boolean existsByMaHoSoAndMaBenhNhan(Long maHoSo, Long maBenhNhan);

    @Query("""
            select h.maHoSo as medicalRecordId, h.maBenhNhan as patientId, patient.hoTen as patientName,
                   h.trangThai as status, visit.maBacSi as assignedDoctorId, doctor.hoTen as assignedDoctorName,
                   h.loaiBenhAn as recordType, h.maMauBanDau as initialTemplateId,
                   h.genericRecordInformation.thoiDiemKhamLanDau as firstVisitAt,
                   visit.danDo as instructions
            from HoSoBenhAn h
            join Nguoi patient on patient.maNguoi = h.maBenhNhan
            left join PhienKham visit on visit.maHoSo = h.maHoSo and visit.lanKhamThu = (
                select max(p.lanKhamThu) from PhienKham p where p.maHoSo = h.maHoSo
            )
            left join visit.bacSi staff
            left join staff.nguoi doctor
            where h.maBenhNhan = :maBenhNhan and (:trangThai is null or h.trangThai = :trangThai)
            order by h.maHoSo desc limit :limit offset :offset
            """)
    List<RecordHistoryRow> findHistory(String trangThai, Long maBenhNhan, Integer limit, Long offset);

    interface RecordHistoryRow extends RecordListRow {
        String getInstructions();
    }

    @Query("""
            select h.maHoSo as medicalRecordId, h.maBenhNhan as patientId, patient.hoTen as patientName,
                   h.trangThai as status, visit.maBacSi as assignedDoctorId, doctor.hoTen as assignedDoctorName,
                   h.loaiBenhAn as recordType, h.maMauBanDau as initialTemplateId,
                   h.genericRecordInformation.thoiDiemKhamLanDau as firstVisitAt
            from HoSoBenhAn h
            join Nguoi patient on patient.maNguoi = h.maBenhNhan
            left join PhienKham visit on visit.maHoSo = h.maHoSo and visit.lanKhamThu = (
                select max(p.lanKhamThu) from PhienKham p where p.maHoSo = h.maHoSo
            )
            left join visit.bacSi staff
            left join staff.nguoi doctor
            where (:trangThai is null or h.trangThai = :trangThai)
              and (:maBenhNhan is null or h.maBenhNhan = :maBenhNhan)
              and (:assignedDoctorId is null or visit.maBacSi = :assignedDoctorId)
            order by h.maHoSo desc limit :limit offset :offset
            """)
    List<RecordListRow> findRecordList(String trangThai, Long maBenhNhan, Long assignedDoctorId, Integer limit, Long offset);

    @Query("""
            select count(h)
            from HoSoBenhAn h
            left join PhienKham visit on visit.maHoSo = h.maHoSo and visit.lanKhamThu = (
                select max(p.lanKhamThu) from PhienKham p where p.maHoSo = h.maHoSo
            )
            where (:trangThai is null or h.trangThai = :trangThai)
              and (:maBenhNhan is null or h.maBenhNhan = :maBenhNhan)
              and (:assignedDoctorId is null or visit.maBacSi = :assignedDoctorId)
            """)
    long countRecordList(String trangThai, Long maBenhNhan, Long assignedDoctorId);

    interface RecordListRow {
        Long getMedicalRecordId();
        Long getPatientId();
        String getPatientName();
        String getStatus();
        Long getAssignedDoctorId();
        String getAssignedDoctorName();
        String getRecordType();
        Long getInitialTemplateId();
        OffsetDateTime getFirstVisitAt();
    }

    @Query("""
            select h.maHoSo as medicalRecordId, h.maBenhNhan as patientId, h.trangThai as status,
                   patient.hoTen as patientName, visit.maBacSi as assignedDoctorId,
                   doctor.hoTen as assignedDoctorName, h.loaiBenhAn as recordType,
                   h.maMauBanDau as initialTemplateId, h.genericRecordInformation.thoiDiemKhamLanDau as firstVisitAt,
                   coalesce(h.maNguoiTao, classification.maNguoiTraLoi) as createdBy, visit.danDo as instructions
            from HoSoBenhAn h
            join Nguoi patient on patient.maNguoi = h.maBenhNhan
            left join PhienKham visit on visit.maHoSo = h.maHoSo and visit.lanKhamThu = (
                select max(p.lanKhamThu) from PhienKham p where p.maHoSo = h.maHoSo
            )
            left join visit.bacSi staff
            left join staff.nguoi doctor
            left join PhieuTraLoi classification on classification.maPhieu = (
                select min(p.maPhieu) from PhieuTraLoi p
                where p.maHoSo = h.maHoSo and p.loaiMau = 'PHAN_LOAI' and p.trangThai = DA_NOP
            )
            where h.maHoSo = :id
            """)
    Optional<RecordDetailRow> findDetail(long id);

    interface RecordDetailRow extends RecordListRow {
        Long getCreatedBy();
        String getInstructions();
    }

    String ELIGIBLE_UAS7_RECORDS = """
            select h.ma_ho_so from public.hosobenhan h
            join public.benhanmaydayman m on m.ma_ho_so = h.ma_ho_so
            where h.ma_benh_nhan = :patientId and h.loai_benh_an = 'MAN' and h.trang_thai = 'in_progress'
            """;

    @Query(value = ELIGIBLE_UAS7_RECORDS + "order by h.ma_ho_so desc limit 1", nativeQuery = true)
    Optional<Long> findLatestEligibleUas7Record(@Param("patientId") Long patientId);

    @Query(value = ELIGIBLE_UAS7_RECORDS + "and h.ma_ho_so = :recordId for update of h", nativeQuery = true)
    Optional<Long> lockEligibleUas7Record(@Param("patientId") Long patientId, @Param("recordId") Long recordId);

    @Query(
            "select h.genericRecordInformation.thoiDiemKhamLanDau from HoSoBenhAn h where h.maBenhNhan = :id order by h.genericRecordInformation.thoiDiemKhamLanDau asc limit 1"
    )
    Optional<OffsetDateTime> firstRecordById(Long id);

    boolean existsHoSoBenhAnByMaMauBanDau(Long maMauBanDau);
}
