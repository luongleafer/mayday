package mayday.repositories;

import mayday.dto.MedicalRecord;
import mayday.dto.responses.LesionEligibleRecordDto;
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

    @Query("""
            select new mayday.dto.responses.LesionEligibleRecordDto(
                cast(h.maHoSo as String), h.trangThai, h.genericRecordInformation.thoiDiemKhamLanDau
            )
            from HoSoBenhAn h join BenhAnMayDayMan chronic on chronic.maHoSo = h.maHoSo
            where h.maBenhNhan = :patientId and h.trangThai not in ('completed', 'cancelled')
            order by h.maHoSo desc
            """)
    List<LesionEligibleRecordDto> findLesionEligibleRecords(@Param("patientId") Long patientId);

    @Query("select h.maBenhNhan from HoSoBenhAn h where h.maHoSo = :recordId")
    Optional<Long> findPatientIdByRecordId(@Param("recordId") Long recordId);

    @Query(value = "select trang_thai from public.hosobenhan where ma_ho_so = :recordId for update", nativeQuery = true)
    Optional<String> lockStatusByRecordId(@Param("recordId") Long recordId);

    @Query("""
            select new mayday.dto.MedicalRecord(h.maHoSo, h.maBenhNhan, h.trangThai, visit.danDo)
            from HoSoBenhAn h
            left join PhienKham visit on visit.maHoSo = h.maHoSo and visit.lanKhamThu = (
                select max(p.lanKhamThu) from PhienKham p where p.maHoSo = h.maHoSo
            )
            where h.maBenhNhan = :maBenhNhan and (:trangThai is null or h.trangThai = :trangThai)
            order by h.maHoSo desc limit :limit offset :offset
            """)
    List<MedicalRecord> findHistory(String trangThai, Long maBenhNhan, Integer limit, Long offset);

    @Query("""
            select h.maHoSo as medicalRecordId, h.maBenhNhan as patientId, h.trangThai as status,
                   visit.maBacSi as assignedDoctorId, h.loaiBenhAn as recordType,
                   h.maMauBanDau as initialTemplateId, h.genericRecordInformation.thoiDiemKhamLanDau as firstVisitAt
            from HoSoBenhAn h
            left join PhienKham visit on visit.maHoSo = h.maHoSo and visit.lanKhamThu = (
                select max(p.lanKhamThu) from PhienKham p where p.maHoSo = h.maHoSo
            )
            where (:trangThai is null or h.trangThai = :trangThai)
              and (:maBenhNhan is null or h.maBenhNhan = :maBenhNhan)
            order by h.maHoSo desc limit :limit offset :offset
            """)
    List<RecordListRow> findRecordList(String trangThai, Long maBenhNhan, Integer limit, Long offset);

    interface RecordListRow {
        Long getMedicalRecordId();
        Long getPatientId();
        String getStatus();
        Long getAssignedDoctorId();
        String getRecordType();
        Long getInitialTemplateId();
        OffsetDateTime getFirstVisitAt();
    }

    @Query("""
            select h.maHoSo as medicalRecordId, h.maBenhNhan as patientId, h.trangThai as status,
                   patient.hoTen as patientName, visit.maBacSi as assignedDoctorId,
                   doctor.hoTen as assignedDoctorName, h.loaiBenhAn as recordType,
                   h.maMauBanDau as initialTemplateId, h.genericRecordInformation.thoiDiemKhamLanDau as firstVisitAt,
                   classification.maNguoiTraLoi as createdBy, visit.danDo as instructions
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
        String getPatientName();
        String getAssignedDoctorName();
        Long getCreatedBy();
        String getInstructions();
    }

    @Query("SELECT h FROM HoSoBenhAn h WHERE h.maBenhNhan = :maBenhNhan AND h.trangThai NOT IN ('completed', 'cancelled')")
    Optional<HoSoBenhAn> findActiveByMaBenhNhan(@Param("maBenhNhan") Long maBenhNhan);

    @Query(
            "select h.genericRecordInformation.thoiDiemKhamLanDau from HoSoBenhAn h where h.maBenhNhan = :id order by h.genericRecordInformation.thoiDiemKhamLanDau asc limit 1"
    )
    Optional<OffsetDateTime> firstRecordById(Long id);

    boolean existsHoSoBenhAnByMaMauBanDau(Long maMauBanDau);
}
