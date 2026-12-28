package mayday.services.hosobenhan;

import mayday.dto.requests.CreateSessionRequest;
import mayday.dto.responses.CreateSessionResponse;
import mayday.dto.responses.ApiResponseEnum;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.InvalidParameterValueException;
import mayday.exceptions.api.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class SessionService {
    private final JdbcTemplate jdbc;
    public SessionService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @PreAuthorize("hasRole('doctor')")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> availableTemplates(Long recordId, Long doctorId, int page, int limit) {
        if (page < 1 || limit < 1 || limit > 100 || (page - 1L) * limit > Integer.MAX_VALUE)
            throw new InvalidParameterValueException("Invalid page or limit");
        if (!Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from hosobenhan where ma_ho_so = ?)", Boolean.class, recordId)))
            throw new NotFoundException("medical record", recordId);
        return jdbc.queryForList("""
            select ma_mau as id, ten_mau as name, phien_ban as version from maubieu
            where loai_mau = 'BENH_AN' and trang_thai = 'DANG_DUNG'
              and (pham_vi_chia_se = 'CONG_KHAI' or ma_nguoi_tao = ?)
            order by ten_mau, ma_mau limit ? offset ?
            """, doctorId, limit, (page - 1L) * limit);
    }

    @PreAuthorize("hasRole('doctor')")
    @Transactional
    public CreateSessionResponse createSession(Long recordId, CreateSessionRequest data, Long doctorId) {
        var records = jdbc.queryForList("select ma_benh_nhan, loai_benh_an, trang_thai from hosobenhan where ma_ho_so = ? for update", recordId);
        if (records.isEmpty()) throw new NotFoundException("medical record", recordId);
        var record = records.getFirst();
        if (!"in_progress".equals(record.get("trang_thai")))
            throw new ApiException(HttpStatus.CONFLICT, ApiResponseEnum.INVALID_PARAMETER_VALUE, "Medical record must be in progress before creating a session");
        if (!Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from nhanvien where ma_nhan_vien = ?)", Boolean.class, doctorId)))
            throw new NotFoundException("doctor", doctorId);
        if (data.assignedDoctorId() != null && !data.assignedDoctorId().equals(doctorId))
            throw new ApiException(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "A doctor may only create their own visit");
        var templates = jdbc.queryForList("select loai_mau, trang_thai, ma_nguoi_tao, pham_vi_chia_se from maubieu where ma_mau = ? for share", data.templateId());
        if (templates.isEmpty()) throw new NotFoundException("template", data.templateId());
        var template = templates.getFirst();
        if (!"BENH_AN".equals(template.get("loai_mau")) || !"DANG_DUNG".equals(template.get("trang_thai")))
            throw new InvalidParameterValueException("Choose a published medical record template");
        if ("RIENG_TU".equals(template.get("pham_vi_chia_se")) && !doctorId.equals(template.get("ma_nguoi_tao")))
            throw new ApiException(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED, "Cannot use another doctor's private template");
        String type = record.get("loai_benh_an").toString();
        if (!type.equals("CAP") && !type.equals("MAN")) throw new InvalidParameterValueException("Unsupported medical record type");
        if (data.sessionType() != null && !data.sessionType().isBlank() && !type.equals(data.sessionType()))
            throw new InvalidParameterValueException("Session type must match the medical record");
        if (data.roomId() != null && (data.roomId() <= 0 || !Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from phongkham where ma_phong_kham = ?)", Boolean.class, data.roomId()))))
            throw new InvalidParameterValueException("Invalid room_id");
        jdbc.queryForObject("select set_config('mayday.ma_nguoi', ?, true)", String.class, doctorId.toString());
        Integer number = jdbc.queryForObject("select coalesce(max(lan_kham_thu), 0) + 1 from phienkham where ma_ho_so = ?", Integer.class, recordId);
        LocalDate date = data.date() == null ? LocalDate.now() : data.date();
        Long id = jdbc.queryForObject("""
            insert into phienkham(ma_ho_so, ma_bac_si, ma_phong_kham, loai_benh_an, loai_phien_kham, ngay_kham, lan_kham_thu, ma_mau)
            values (?, ?, ?, ?, ?, ?, ?, ?) returning ma_phien_kham
            """, Long.class, recordId, doctorId, data.roomId(), type, type, date, number, data.templateId());
        if ("CAP".equals(type)) jdbc.update("insert into phienkhamcap(ma_phien_kham) values (?)", id);
        else jdbc.update("insert into phienkhamman(ma_phien_kham) values (?)", id);
        jdbc.update("insert into phieutraloi(ma_mau, ma_benh_nhan, ma_ho_so, ma_phien_kham, ma_nguoi_tra_loi) values (?, ?, ?, ?, ?)",
            data.templateId(), record.get("ma_benh_nhan"), recordId, id, doctorId);
        return new CreateSessionResponse(recordId, id, data.roomId(), date, data.templateId(), type);
    }
}
