package mayday.services.notifications;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "mayday.notifications.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class NotificationSchedulerService {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Pattern DAYS_PATTERN = Pattern.compile("(\\d+)\\s*(?:ngay|ngày|days?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern WEEKS_PATTERN = Pattern.compile("(\\d+)\\s*(?:tuan|tuần|weeks?)", Pattern.CASE_INSENSITIVE);

    private final JdbcTemplate jdbcTemplate;
    private final NotificationDispatchService dispatch;
    private final BusinessNotificationService businessNotificationService;

    @Value("${mayday.notifications.pending-record-timeout-minutes:30}")
    private long pendingRecordTimeoutMinutes;

    @Value("${mayday.notifications.lab-timeout-hours:24}")
    private long labTimeoutHours;

    // Chạy mỗi 15 phút: kiểm tra hồ sơ chờ tiếp nhận quá hạn (4.1.5) & phiếu xét nghiệm quá hạn (4.6.6)
    @Scheduled(fixedDelayString = "${mayday.notifications.sla-check-ms:900000}", initialDelayString = "${mayday.notifications.initial-delay-ms:60000}")
    public void runSlaChecks() {
        checkOverduePendingRecords();
        checkOverdueLabRequests();
    }

    // Chạy mỗi giờ: kiểm tra lịch tái khám, phiếu tự khai, nhật ký UAS7, đơn thuốc, chỉ dẫn ngừng thuốc, BHYT
    @Scheduled(fixedDelayString = "${mayday.notifications.daily-check-ms:3600000}", initialDelayString = "${mayday.notifications.initial-delay-ms:60000}")
    public void runDailyBusinessChecks() {
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        checkMissingPreVisitForms(today);
        checkFollowUpAppointments(today);
        checkUas7DailyRemindersAndCycles(today);
        checkStopMedicationInstructions(today);
        checkPrescriptionsNearingCompletion(today);
        checkInsuranceExpiry(today);
    }

    // 4.1.5: Hồ sơ bệnh án ở trạng thái chờ tiếp nhận quá thời gian quy định chưa có bác sĩ nhận
    public void checkOverduePendingRecords() {
        try {
            OffsetDateTime cutoff = OffsetDateTime.now().minusMinutes(Math.max(1, pendingRecordTimeoutMinutes));
            List<Map<String, Object>> overdueRecords = jdbcTemplate.queryForList("""
                    SELECT h.ma_ho_so, h.ma_benh_nhan, h.loai_benh_an
                    FROM public.hosobenhan h
                    JOIN public.phieutraloi p ON p.ma_ho_so = h.ma_ho_so AND p.loai_mau = 'PHAN_LOAI'
                    WHERE h.trang_thai = 'pending'
                      AND p.thoi_diem_nop IS NOT NULL
                      AND p.thoi_diem_nop < ?
                      AND NOT EXISTS (SELECT 1 FROM public.phienkham pk WHERE pk.ma_ho_so = h.ma_ho_so)
                    """, cutoff);

            for (Map<String, Object> row : overdueRecords) {
                Long recordId = ((Number) row.get("ma_ho_so")).longValue();
                Long patientId = row.get("ma_benh_nhan") == null ? null : ((Number) row.get("ma_benh_nhan")).longValue();
                String recordTypeLabel = businessNotificationService.formatRecordType(
                        row.get("loai_benh_an") == null ? null : String.valueOf(row.get("loai_benh_an")));
                String patientName = businessNotificationService.findPatientNameByRecordOrId(recordId, patientId);

                Map<String, Object> data = new LinkedHashMap<>();
                data.put("ma_ho_so", recordId);
                data.put("ten_benh_nhan", patientName);
                data.put("loai_benh_an_ten", recordTypeLabel);
                data.put("event_key", "MR_PENDING_OVERDUE");
                data.put("dedup_key", "PENDING_OVERDUE_" + recordId);
                data.put("url", "/medical-records/" + recordId);

                dispatch.notifyRoles(
                        List.of("receptionist", "admin", "doctor"),
                        NotificationType.HO_SO_BENH_AN,
                        "Hồ sơ của bệnh nhân " + patientName + " chờ tiếp nhận quá hạn",
                        "Hồ sơ " + recordTypeLabel + " của bệnh nhân " + patientName
                                + " đã chờ tiếp nhận quá " + pendingRecordTimeoutMinutes + " phút nhưng chưa có bác sĩ nhận.",
                        data,
                        true
                );
            }
        } catch (Exception ex) {
            log.debug("Bỏ qua kiểm tra hồ sơ chờ tiếp nhận quá hạn: {}", ex.getMessage());
        }
    }

    // 4.1.6: Bệnh nhân chưa điền phiếu tự khai trước ngày/giờ khám dự kiến
    public void checkMissingPreVisitForms(LocalDate today) {
        try {
            LocalDate tomorrow = today.plusDays(1);
            List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                    SELECT DISTINCT h.ma_ho_so, h.ma_benh_nhan, h.loai_benh_an, pk.ngay_kham
                    FROM public.hosobenhan h
                    JOIN public.phienkham pk ON pk.ma_ho_so = h.ma_ho_so
                    WHERE h.trang_thai IN ('draft', 'pending', 'in_progress')
                      AND pk.ngay_kham BETWEEN ? AND ?
                      AND NOT EXISTS (
                          SELECT 1 FROM public.phieutraloi p
                          WHERE p.ma_ho_so = h.ma_ho_so
                            AND p.loai_mau = 'TU_KHAI_TRUOC_KHAM'
                            AND (p.trang_thai = 'DA_NOP' OR EXISTS (
                                SELECT 1 FROM public.cautraloi c WHERE c.ma_phieu = p.ma_phieu
                            ))
                      )
                    """, today, tomorrow);

            for (Map<String, Object> row : rows) {
                Long recordId = ((Number) row.get("ma_ho_so")).longValue();
                Long patientId = ((Number) row.get("ma_benh_nhan")).longValue();
                String recordTypeLabel = businessNotificationService.formatRecordType(
                        row.get("loai_benh_an") == null ? null : String.valueOf(row.get("loai_benh_an")));
                String patientName = businessNotificationService.findPatientNameByRecordOrId(recordId, patientId);
                String visitDate = row.get("ngay_kham") instanceof java.sql.Date sqlDate
                        ? businessNotificationService.formatDate(sqlDate.toLocalDate())
                        : null;

                Map<String, Object> data = new LinkedHashMap<>();
                data.put("ma_ho_so", recordId);
                data.put("ten_benh_nhan", patientName);
                data.put("loai_benh_an_ten", recordTypeLabel);
                if (visitDate != null) {
                    data.put("ngay_kham", visitDate);
                }
                data.put("event_key", "PRE_VISIT_FORM_MISSING");
                data.put("dedup_key", "PREVISIT_MISSING_" + recordId + "_" + today);
                data.put("url", "/my-medical-record/" + recordId + "/answers");

                dispatch.notifyPerson(
                        patientId,
                        NotificationType.HO_SO_BENH_AN,
                        "Nhắc điền phiếu tự khai trước khám",
                        "Bạn chưa hoàn thành phiếu tự khai trước khám cho hồ sơ " + recordTypeLabel
                                + (visitDate != null ? " (lịch khám ngày " + visitDate + ")" : "")
                                + ". Vui lòng điền trước khi đến khám.",
                        data,
                        true
                );
            }
        } catch (Exception ex) {
            log.debug("Bỏ qua kiểm tra thiếu phiếu tự khai: {}", ex.getMessage());
        }
    }

    // 4.2.4, 4.2.5, 4.2.6: Nhắc trước lịch tái khám (3 ngày / 1 ngày), trong ngày hẹn và quá hạn
    public void checkFollowUpAppointments(LocalDate today) {
        try {
            LocalDate in1Day = today.plusDays(1);
            LocalDate in3Days = today.plusDays(3);

            // 4.2.4 & 4.2.5: Sắp đến ngày & đúng ngày hẹn tái khám
            List<Map<String, Object>> upcoming = jdbcTemplate.queryForList("""
                    SELECT p.ma_phien_kham, p.ma_ho_so, p.ma_bac_si, p.ngay_hen_tai_kham, h.ma_benh_nhan, h.loai_benh_an
                    FROM public.phienkham p
                    JOIN public.hosobenhan h ON h.ma_ho_so = p.ma_ho_so
                    WHERE h.trang_thai NOT IN ('completed', 'cancelled')
                      AND p.ngay_hen_tai_kham IN (?, ?, ?)
                      AND NOT EXISTS (
                          SELECT 1 FROM public.phienkham p2
                          WHERE p2.ma_ho_so = p.ma_ho_so AND p2.lan_kham_thu > p.lan_kham_thu
                      )
                    """, today, in1Day, in3Days);

            Map<Long, Integer> doctorTodayCounts = new LinkedHashMap<>();
            for (Map<String, Object> row : upcoming) {
                Long sessionId = ((Number) row.get("ma_phien_kham")).longValue();
                Long recordId = ((Number) row.get("ma_ho_so")).longValue();
                Long patientId = ((Number) row.get("ma_benh_nhan")).longValue();
                Long doctorId = row.get("ma_bac_si") == null ? null : ((Number) row.get("ma_bac_si")).longValue();
                LocalDate dueDate = ((java.sql.Date) row.get("ngay_hen_tai_kham")).toLocalDate();
                String dueDateLabel = businessNotificationService.formatDate(dueDate);
                String recordTypeLabel = businessNotificationService.formatRecordType(
                        row.get("loai_benh_an") == null ? null : String.valueOf(row.get("loai_benh_an")));
                String patientName = businessNotificationService.findPatientNameByRecordOrId(recordId, patientId);
                String doctorName = businessNotificationService.findPersonName(doctorId, null);
                String withDoctor = doctorName != null ? (" với bác sĩ " + doctorName) : "";

                Map<String, Object> data = new LinkedHashMap<>();
                data.put("ma_ho_so", recordId);
                data.put("ma_phien_kham", sessionId);
                data.put("ten_benh_nhan", patientName);
                if (doctorName != null) data.put("ten_bac_si", doctorName);
                data.put("loai_benh_an_ten", recordTypeLabel);
                data.put("ngay_hen_tai_kham", dueDateLabel);
                data.put("url", "/my-medical-record/" + recordId);

                if (dueDate.equals(today)) {
                    data.put("event_key", "FOLLOW_UP_TODAY");
                    data.put("dedup_key", "FOLLOWUP_TODAY_PAT_" + sessionId + "_" + today);
                    dispatch.notifyPerson(
                            patientId,
                            NotificationType.NHAC_TAI_KHAM,
                            "Hôm nay là ngày hẹn tái khám",
                            "Hồ sơ " + recordTypeLabel + " của bạn có lịch hẹn tái khám" + withDoctor + " vào hôm nay (" + dueDateLabel + ").",
                            data,
                            true
                    );
                    if (doctorId != null) {
                        doctorTodayCounts.merge(doctorId, 1, Integer::sum);
                    }
                } else {
                    long daysLeft = java.time.temporal.ChronoUnit.DAYS.between(today, dueDate);
                    data.put("event_key", "FOLLOW_UP_UPCOMING");
                    data.put("dedup_key", "FOLLOWUP_UPCOMING_" + sessionId + "_" + dueDate + "_" + daysLeft);
                    dispatch.notifyPerson(
                            patientId,
                            NotificationType.NHAC_TAI_KHAM,
                            "Sắp đến ngày hẹn tái khám",
                            "Bạn có lịch hẹn tái khám" + withDoctor + " cho hồ sơ " + recordTypeLabel + " sau " + daysLeft + " ngày nữa (" + dueDateLabel + ").",
                            data,
                            true
                    );
                }
            }

            // Tổng hợp lịch hẹn trong ngày cho bác sĩ (4.2.5)
            String todayLabel = businessNotificationService.formatDate(today);
            for (Map.Entry<Long, Integer> entry : doctorTodayCounts.entrySet()) {
                Long doctorId = entry.getKey();
                int count = entry.getValue();
                Map<String, Object> docData = new LinkedHashMap<>();
                docData.put("event_key", "FOLLOW_UP_DOCTOR_SUMMARY");
                docData.put("dedup_key", "FOLLOWUP_TODAY_DOC_" + doctorId + "_" + today);
                docData.put("count", count);
                docData.put("url", "/medical-records");
                dispatch.notifyPerson(
                        doctorId,
                        NotificationType.NHAC_TAI_KHAM,
                        "Tổng hợp lịch hẹn tái khám hôm nay",
                        "Hôm nay (" + todayLabel + ") bạn có " + count + " bệnh nhân đến hẹn tái khám.",
                        docData,
                        true
                );
            }

            // 4.2.6: Quá hạn ngày hẹn tái khám nhưng chưa phát sinh phiên khám mới
            LocalDate windowStart = today.minusDays(30);
            List<Map<String, Object>> overdue = jdbcTemplate.queryForList("""
                    SELECT p.ma_phien_kham, p.ma_ho_so, p.ma_bac_si, p.ngay_hen_tai_kham, h.ma_benh_nhan, h.loai_benh_an
                    FROM public.phienkham p
                    JOIN public.hosobenhan h ON h.ma_ho_so = p.ma_ho_so
                    WHERE h.trang_thai NOT IN ('completed', 'cancelled')
                      AND p.ngay_hen_tai_kham < ?
                      AND p.ngay_hen_tai_kham >= ?
                      AND NOT EXISTS (
                          SELECT 1 FROM public.phienkham p2
                          WHERE p2.ma_ho_so = p.ma_ho_so AND p2.lan_kham_thu > p.lan_kham_thu
                      )
                    """, today, windowStart);

            for (Map<String, Object> row : overdue) {
                Long sessionId = ((Number) row.get("ma_phien_kham")).longValue();
                Long recordId = ((Number) row.get("ma_ho_so")).longValue();
                Long patientId = ((Number) row.get("ma_benh_nhan")).longValue();
                Long doctorId = row.get("ma_bac_si") == null ? null : ((Number) row.get("ma_bac_si")).longValue();
                LocalDate dueDate = ((java.sql.Date) row.get("ngay_hen_tai_kham")).toLocalDate();
                String dueDateLabel = businessNotificationService.formatDate(dueDate);
                String recordTypeLabel = businessNotificationService.formatRecordType(
                        row.get("loai_benh_an") == null ? null : String.valueOf(row.get("loai_benh_an")));
                String patientName = businessNotificationService.findPatientNameByRecordOrId(recordId, patientId);
                String doctorName = businessNotificationService.findPersonName(doctorId, null);
                String withDoctor = doctorName != null ? (" với bác sĩ " + doctorName) : "";

                Map<String, Object> patData = new LinkedHashMap<>();
                patData.put("ma_ho_so", recordId);
                patData.put("ma_phien_kham", sessionId);
                patData.put("ten_benh_nhan", patientName);
                if (doctorName != null) patData.put("ten_bac_si", doctorName);
                patData.put("loai_benh_an_ten", recordTypeLabel);
                patData.put("ngay_hen_tai_kham", dueDateLabel);
                patData.put("event_key", "FOLLOW_UP_OVERDUE");
                patData.put("dedup_key", "FOLLOWUP_OVERDUE_PAT_" + sessionId);
                patData.put("url", "/my-medical-record/" + recordId);
                dispatch.notifyPerson(
                        patientId,
                        NotificationType.NHAC_TAI_KHAM,
                        "Bạn đã quá hạn lịch hẹn tái khám",
                        "Lịch hẹn tái khám ngày " + dueDateLabel + withDoctor + " cho hồ sơ " + recordTypeLabel
                                + " đã quá hạn. Vui lòng liên hệ phòng khám để đặt lại lịch.",
                        patData,
                        true
                );

                Map<String, Object> staffData = new LinkedHashMap<>(patData);
                staffData.put("dedup_key", "FOLLOWUP_OVERDUE_STAFF_" + sessionId);
                staffData.put("url", "/medical-records/" + recordId);
                if (doctorId != null) {
                    dispatch.notifyPerson(
                            doctorId,
                            NotificationType.NHAC_TAI_KHAM,
                            "Bệnh nhân " + patientName + " quá hạn tái khám",
                            "Bệnh nhân " + patientName + " (" + recordTypeLabel + ") đã quá hẹn tái khám ("
                                    + dueDateLabel + ") nhưng chưa có phiên khám mới.",
                            staffData,
                            true
                    );
                }
                dispatch.notifyRoles(
                        List.of("receptionist"),
                        NotificationType.NHAC_TAI_KHAM,
                        "Bệnh nhân " + patientName + " quá hạn tái khám",
                        "Bệnh nhân " + patientName + " (" + recordTypeLabel + ") đã quá hạn tái khám từ ngày "
                                + dueDateLabel + (doctorName != null ? " (Bác sĩ phụ trách: " + doctorName + ")" : "")
                                + ". Vui lòng liên hệ nhắc lịch bệnh nhân.",
                        staffData,
                        true
                );
            }
        } catch (Exception ex) {
            log.debug("Bỏ qua kiểm tra lịch tái khám: {}", ex.getMessage());
        }
    }

    // 4.4.3, 4.4.4, 4.4.5: Nhắc ghi nhật ký UAS7/AAS hằng ngày & tổng kết chu kỳ UAS7 kết thúc
    public void checkUas7DailyRemindersAndCycles(LocalDate today) {
        try {
            String todayLabel = businessNotificationService.formatDate(today);
            // 4.4.3: Chu kỳ đang hoạt động nhưng chưa nhập điểm hôm nay
            List<Map<String, Object>> activeWithoutToday = jdbcTemplate.queryForList("""
                    SELECT c.ma_chu_ky, c.ma_benh_nhan, c.ngay_bat_dau, c.ngay_ket_thuc
                    FROM public.chukytheodoiuas7 c
                    WHERE ? BETWEEN c.ngay_bat_dau AND c.ngay_ket_thuc
                      AND NOT EXISTS (
                          SELECT 1 FROM public.nhatkyuashangngay n
                          WHERE n.ma_benh_nhan = c.ma_benh_nhan AND n.ngay_cham_diem = ?
                      )
                    """, today, today);

            for (Map<String, Object> row : activeWithoutToday) {
                Long cycleId = ((Number) row.get("ma_chu_ky")).longValue();
                Long patientId = ((Number) row.get("ma_benh_nhan")).longValue();
                String periodLabel = null;
                if (row.get("ngay_bat_dau") instanceof java.sql.Date startSql && row.get("ngay_ket_thuc") instanceof java.sql.Date endSql) {
                    periodLabel = businessNotificationService.formatDate(startSql.toLocalDate())
                            + " – " + businessNotificationService.formatDate(endSql.toLocalDate());
                }
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("ma_chu_ky", cycleId);
                if (periodLabel != null) {
                    data.put("chu_ky_thoi_gian", periodLabel);
                }
                data.put("event_key", "UAS7_DAILY_REMINDER");
                data.put("dedup_key", "UAS7_DAILY_REMIND_" + cycleId + "_" + today);
                data.put("url", "/uas7");
                dispatch.notifyPerson(
                        patientId,
                        NotificationType.NHAC_NHAT_KY,
                        "Nhắc ghi nhật ký UAS7/AAS hôm nay",
                        "Bạn đang trong chu kỳ theo dõi UAS7. Đừng quên chấm điểm triệu chứng cho ngày hôm nay (" + todayLabel + ").",
                        data,
                        true
                );
            }

            // 4.4.4 & 4.4.5: Chu kỳ vừa kết thúc (ngay_ket_thuc < today) trong vòng 14 ngày gần đây
            LocalDate recentStart = today.minusDays(14);
            List<Map<String, Object>> endedCycles = jdbcTemplate.queryForList("""
                    SELECT c.ma_chu_ky, c.ma_benh_nhan, c.ngay_bat_dau, c.ngay_ket_thuc,
                           COUNT(n.ma_nhat_ky_uas) FILTER (WHERE n.trang_thai_ngay = 'HOP_LE') AS valid_days,
                           COUNT(n.ma_nhat_ky_uas) FILTER (WHERE n.trang_thai_ngay <> 'HOP_LE') AS invalid_days,
                           COALESCE(SUM(n.diem_uas_ngay) FILTER (WHERE n.trang_thai_ngay = 'HOP_LE'), 0) AS total_score
                    FROM public.chukytheodoiuas7 c
                    LEFT JOIN public.nhatkyuashangngay n
                      ON n.ma_benh_nhan = c.ma_benh_nhan
                     AND n.ngay_cham_diem BETWEEN c.ngay_bat_dau AND c.ngay_ket_thuc
                    WHERE c.ngay_ket_thuc < ?
                      AND c.ngay_ket_thuc >= ?
                    GROUP BY c.ma_chu_ky, c.ma_benh_nhan, c.ngay_bat_dau, c.ngay_ket_thuc
                    """, today, recentStart);

            for (Map<String, Object> row : endedCycles) {
                Long cycleId = ((Number) row.get("ma_chu_ky")).longValue();
                Long patientId = ((Number) row.get("ma_benh_nhan")).longValue();
                int validDays = ((Number) row.get("valid_days")).intValue();
                int invalidDays = ((Number) row.get("invalid_days")).intValue();
                int totalScore = ((Number) row.get("total_score")).intValue();
                LocalDate startDate = ((java.sql.Date) row.get("ngay_bat_dau")).toLocalDate();
                LocalDate endDate = ((java.sql.Date) row.get("ngay_ket_thuc")).toLocalDate();
                String periodLabel = businessNotificationService.formatDate(startDate)
                        + " – " + businessNotificationService.formatDate(endDate);
                String patientName = businessNotificationService.findPersonName(patientId, "Bệnh nhân");

                boolean complete = validDays >= 7 && invalidDays == 0;
                Map<String, Object> patData = new LinkedHashMap<>();
                patData.put("ma_chu_ky", cycleId);
                patData.put("chu_ky_thoi_gian", periodLabel);
                patData.put("event_key", complete ? "UAS7_CYCLE_COMPLETED" : "UAS7_CYCLE_INCOMPLETE");
                patData.put("dedup_key", (complete ? "UAS7_CYCLE_COMPLETE_" : "UAS7_CYCLE_INCOMPLETE_") + cycleId);
                patData.put("url", "/uas7");

                String patTitle = complete
                        ? "Hoàn thành chu kỳ UAS7 đủ 7 ngày hợp lệ"
                        : "Chu kỳ UAS7 kết thúc chưa đủ 7 ngày hợp lệ";
                String patBody = complete
                        ? "Chu kỳ UAS7 (" + periodLabel + ") đã hoàn tất đủ 7 ngày hợp lệ với tổng điểm " + totalScore + "/42."
                        : "Chu kỳ UAS7 (" + periodLabel + ") đã kết thúc với " + validDays + "/7 ngày hợp lệ. Vui lòng tạo chu kỳ mới nếu cần theo dõi tiếp.";
                dispatch.notifyPerson(patientId, NotificationType.NHAC_NHAT_KY, patTitle, patBody, patData, true);

                Set<Long> doctorIds = businessNotificationService.findDoctorsForActiveChronicRecords(patientId);
                if (!doctorIds.isEmpty()) {
                    Map<String, Object> docData = new LinkedHashMap<>(patData);
                    docData.put("ma_benh_nhan", patientId);
                    docData.put("ten_benh_nhan", patientName);
                    String docTitle = complete
                            ? "Bệnh nhân " + patientName + " hoàn thành chu kỳ UAS7"
                            : "Chu kỳ UAS7 của bệnh nhân " + patientName + " chưa đủ 7 ngày hợp lệ";
                    String docBody = complete
                            ? "Bệnh nhân " + patientName + " đã hoàn thành chu kỳ UAS7 (" + periodLabel + "), tổng điểm: " + totalScore + "/42."
                            : "Chu kỳ UAS7 của bệnh nhân " + patientName + " (" + periodLabel + ") kết thúc nhưng chỉ đạt " + validDays + "/7 ngày hợp lệ.";
                    dispatch.notifyPersons(doctorIds, NotificationType.NHAC_NHAT_KY, docTitle, docBody, docData, true);
                }
            }
        } catch (Exception ex) {
            log.debug("Bỏ qua kiểm tra nhật ký UAS7: {}", ex.getMessage());
        }
    }

    // 4.5.4: Đến ngày phải bắt đầu ngừng thuốc theo chỉ dẫn ngừng thuốc
    public void checkStopMedicationInstructions(LocalDate today) {
        try {
            String todayLabel = businessNotificationService.formatDate(today);
            List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                    SELECT c.ma_chi_dan_ngung, c.ma_don_thuoc, c.thuoc_can_ngung, d.ma_ho_so, d.ma_bac_si, h.ma_benh_nhan
                    FROM public.chidanngungthuoc c
                    JOIN public.donthuoc d ON d.ma_don_thuoc = c.ma_don_thuoc
                    JOIN public.hosobenhan h ON h.ma_ho_so = d.ma_ho_so
                    WHERE c.ngung_tu_ngay = ?
                      AND h.trang_thai <> 'cancelled'
                    """, today);

            for (Map<String, Object> row : rows) {
                Long instructionId = ((Number) row.get("ma_chi_dan_ngung")).longValue();
                Long rxId = ((Number) row.get("ma_don_thuoc")).longValue();
                Long recordId = ((Number) row.get("ma_ho_so")).longValue();
                Long doctorId = row.get("ma_bac_si") == null ? null : ((Number) row.get("ma_bac_si")).longValue();
                Long patientId = ((Number) row.get("ma_benh_nhan")).longValue();
                String medName = String.valueOf(row.get("thuoc_can_ngung"));
                String doctorName = businessNotificationService.findPersonName(doctorId, null);
                String doctorPhrase = doctorName != null ? ("bác sĩ " + doctorName) : "bác sĩ";

                Map<String, Object> data = new LinkedHashMap<>();
                data.put("ma_ho_so", recordId);
                data.put("ma_don_thuoc", rxId);
                data.put("ma_chi_dan_ngung", instructionId);
                data.put("ten_thuoc", medName);
                if (doctorName != null) data.put("ten_bac_si", doctorName);
                data.put("event_key", "STOP_MEDICATION_TODAY");
                data.put("dedup_key", "STOP_MED_START_" + instructionId + "_" + today);
                data.put("url", "/my-medical-record/" + recordId);
                dispatch.notifyPerson(
                        patientId,
                        NotificationType.DON_THUOC,
                        "Hôm nay bắt đầu ngừng thuốc theo chỉ dẫn",
                        "Theo chỉ dẫn của " + doctorPhrase + ", hôm nay (" + todayLabel + ") bạn cần bắt đầu ngừng thuốc: " + medName + ".",
                        data,
                        true
                );
            }
        } catch (Exception ex) {
            log.debug("Bỏ qua kiểm tra chỉ dẫn ngừng thuốc: {}", ex.getMessage());
        }
    }

    // 4.5.5: Sắp kết thúc thời gian dùng thuốc theo đơn
    public void checkPrescriptionsNearingCompletion(LocalDate today) {
        try {
            OffsetDateTime since = OffsetDateTime.now().minusDays(90);
            List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                    SELECT d.ma_don_thuoc, d.ma_ho_so, d.thoi_diem_tao, ct.thoi_gian_dung, h.ma_benh_nhan
                    FROM public.donthuoc d
                    JOIN public.chitietdonthuoc ct ON ct.ma_don_thuoc = d.ma_don_thuoc
                    JOIN public.hosobenhan h ON h.ma_ho_so = d.ma_ho_so
                    WHERE h.trang_thai <> 'cancelled'
                      AND d.thoi_diem_tao >= ?
                      AND ct.thoi_gian_dung IS NOT NULL
                    """, since);

            for (Map<String, Object> row : rows) {
                Integer days = parseDurationDays(String.valueOf(row.get("thoi_gian_dung")));
                if (days == null || days <= 1) continue;
                OffsetDateTime createdAt = ((OffsetDateTime) row.get("thoi_diem_tao"));
                LocalDate endDate = createdAt.atZoneSameInstant(CLINIC_ZONE).toLocalDate().plusDays(days);
                if (!endDate.equals(today) && !endDate.equals(today.plusDays(1))) {
                    continue;
                }
                Long rxId = ((Number) row.get("ma_don_thuoc")).longValue();
                Long recordId = ((Number) row.get("ma_ho_so")).longValue();
                Long patientId = ((Number) row.get("ma_benh_nhan")).longValue();
                String medSummary = businessNotificationService.findPrescriptionMedicinesSummary(rxId);
                String patientName = businessNotificationService.findPatientNameByRecordOrId(recordId, patientId);
                String endDateLabel = businessNotificationService.formatDate(endDate);

                Map<String, Object> data = new LinkedHashMap<>();
                data.put("ma_ho_so", recordId);
                data.put("ma_don_thuoc", rxId);
                data.put("ten_benh_nhan", patientName);
                if (medSummary != null) {
                    data.put("ten_thuoc", medSummary);
                }
                data.put("event_key", "PRESCRIPTION_ENDING_SOON");
                data.put("dedup_key", "RX_ENDING_" + rxId);
                data.put("url", "/my-medical-record/" + recordId);
                String rxLabel = medSummary != null ? "Đơn thuốc (" + medSummary + ")" : "Đơn thuốc của bạn";
                dispatch.notifyPerson(
                        patientId,
                        NotificationType.DON_THUOC,
                        "Đơn thuốc sắp kết thúc thời gian dùng",
                        rxLabel + " dự kiến kết thúc liệu trình vào ngày " + endDateLabel + ". Vui lòng tái khám đúng hẹn nếu cần.",
                        data,
                        true
                );
            }
        } catch (Exception ex) {
            log.debug("Bỏ qua kiểm tra đơn thuốc sắp kết thúc: {}", ex.getMessage());
        }
    }

    // 4.6.6: Phiếu xét nghiệm chờ xử lý quá thời gian quy định chưa trả kết quả
    public void checkOverdueLabRequests() {
        try {
            OffsetDateTime cutoff = OffsetDateTime.now().minusHours(Math.max(1, labTimeoutHours));
            List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                    SELECT ma_phieu_xet_nghiem, ma_ho_so, ma_bac_si
                    FROM public.phieuyeucauxetnghiem
                    WHERE LOWER(trang_thai) IN ('pending', 'in_progress')
                      AND thoi_diem_tao < ?
                    """, cutoff);

            for (Map<String, Object> row : rows) {
                Long labId = ((Number) row.get("ma_phieu_xet_nghiem")).longValue();
                Long recordId = ((Number) row.get("ma_ho_so")).longValue();
                Long doctorId = row.get("ma_bac_si") == null ? null : ((Number) row.get("ma_bac_si")).longValue();
                String testsSummary = businessNotificationService.findLabTestsSummary(labId);
                String patientName = businessNotificationService.findPatientNameByRecordOrId(recordId, null);
                String doctorName = businessNotificationService.findPersonName(doctorId, null);

                Map<String, Object> data = new LinkedHashMap<>();
                data.put("ma_ho_so", recordId);
                data.put("ma_phieu_xet_nghiem", labId);
                data.put("ten_benh_nhan", patientName);
                if (doctorName != null) {
                    data.put("ten_bac_si", doctorName);
                }
                if (testsSummary != null) {
                    data.put("ten_xet_nghiem", testsSummary);
                }
                data.put("event_key", "LAB_REQUEST_OVERDUE");
                data.put("dedup_key", "LAB_OVERDUE_" + labId);
                data.put("url", "/lab-results");

                String labLabel = testsSummary != null ? "Phiếu xét nghiệm (" + testsSummary + ")" : "Phiếu xét nghiệm";
                if (doctorId != null) {
                    dispatch.notifyPerson(
                            doctorId,
                            NotificationType.XET_NGHIEM,
                            "Phiếu xét nghiệm của bệnh nhân " + patientName + " quá hạn trả kết quả",
                            labLabel + " của bệnh nhân " + patientName + " đã quá " + labTimeoutHours + " giờ nhưng chưa trả kết quả.",
                            data,
                            true
                    );
                }
                dispatch.notifyRoles(
                        List.of("receptionist", "admin"),
                        NotificationType.XET_NGHIEM,
                        "Phiếu xét nghiệm của bệnh nhân " + patientName + " quá hạn trả kết quả",
                        labLabel + " của bệnh nhân " + patientName
                                + (doctorName != null ? " (chỉ định bởi Bác sĩ " + doctorName + ")" : "")
                                + " đang chờ xử lý quá " + labTimeoutHours + " giờ.",
                        data,
                        true
                );
            }
        } catch (Exception ex) {
            log.debug("Bỏ qua kiểm tra phiếu xét nghiệm quá hạn: {}", ex.getMessage());
        }
    }

    // 4.7.16: Thẻ BHYT của bệnh nhân sắp hết hạn hoặc đã hết hạn
    public void checkInsuranceExpiry(LocalDate today) {
        try {
            LocalDate soonBoundary = today.plusDays(30);
            LocalDate pastBoundary = today.minusDays(30);
            List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                    SELECT ma_benh_nhan, bhyt_gia_tri_den
                    FROM public.benhnhan
                    WHERE bhyt_gia_tri_den IS NOT NULL
                      AND bhyt_gia_tri_den BETWEEN ? AND ?
                    """, pastBoundary, soonBoundary);

            for (Map<String, Object> row : rows) {
                Long patientId = ((Number) row.get("ma_benh_nhan")).longValue();
                LocalDate expireDate = ((java.sql.Date) row.get("bhyt_gia_tri_den")).toLocalDate();
                String expireLabel = businessNotificationService.formatDate(expireDate);
                String patientName = businessNotificationService.findPersonName(patientId, null);
                boolean expired = expireDate.isBefore(today);

                Map<String, Object> patData = new LinkedHashMap<>();
                patData.put("ma_benh_nhan", patientId);
                if (patientName != null) {
                    patData.put("ten_nguoi_dung", patientName);
                }
                patData.put("bhyt_gia_tri_den", expireLabel);
                patData.put("event_key", expired ? "BHYT_EXPIRED" : "BHYT_EXPIRING_SOON");
                patData.put("dedup_key", (expired ? "BHYT_EXPIRED_" : "BHYT_EXPIRING_") + patientId + "_" + expireDate);
                patData.put("url", "/account/profile");
                dispatch.notifyPerson(
                        patientId,
                        NotificationType.BAO_MAT,
                        expired ? "Thẻ BHYT của bạn đã hết hạn" : "Thẻ BHYT của bạn sắp hết hạn",
                        expired
                                ? "Thẻ BHYT của bạn đã hết hạn vào ngày " + expireLabel + ". Vui lòng cập nhật thông tin thẻ mới."
                                : "Thẻ BHYT của bạn sắp hết hạn vào ngày " + expireLabel + ". Vui lòng gia hạn và cập nhật hồ sơ.",
                        patData,
                        true
                );
            }
        } catch (Exception ex) {
            log.debug("Bỏ qua kiểm tra hạn thẻ BHYT: {}", ex.getMessage());
        }
    }

    private Integer parseDurationDays(String text) {
        if (text == null || text.isBlank()) return null;
        Matcher dayMatcher = DAYS_PATTERN.matcher(text);
        if (dayMatcher.find()) {
            return Integer.parseInt(dayMatcher.group(1));
        }
        Matcher weekMatcher = WEEKS_PATTERN.matcher(text);
        if (weekMatcher.find()) {
            return Integer.parseInt(weekMatcher.group(1)) * 7;
        }
        return null;
    }
}
