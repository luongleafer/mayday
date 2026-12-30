package mayday.services.notifications;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessNotificationService {

    private static final DateTimeFormatter DATE_VN = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final NotificationDispatchService dispatch;
    private final JdbcTemplate jdbcTemplate;

    // ==================== 4.1 Hồ sơ bệnh án & Phiếu khám ====================

    // 4.1.1: Bệnh nhân nộp phiếu phân loại và tạo hồ sơ bệnh án mới (chờ tiếp nhận)
    public void onMedicalRecordCreatedPending(Long recordId, Long patientId, String recordType) {
        if (recordId == null) return;
        String patientName = findPersonName(patientId, null);
        String patientPhrase = formatPatientPhrase(patientName);
        String typeLabel = formatRecordType(recordType);

        Map<String, Object> staffData = recordData(recordId, "MR_CREATED_PENDING", "/medical-records/" + recordId);
        if (patientName != null) staffData.put("ten_benh_nhan", patientName);
        staffData.put("loai_benh_an_ten", typeLabel);
        dispatch.notifyRoles(
                List.of("receptionist", "doctor"),
                NotificationType.HO_SO_BENH_AN,
                patientPhrase + " tạo hồ sơ mới chờ tiếp nhận",
                patientPhrase + " vừa tạo hồ sơ bệnh án (" + typeLabel + ") và đang chờ tiếp nhận khám.",
                staffData,
                true
        );

        if (patientId != null) {
            Map<String, Object> patientData = recordData(recordId, "MR_CREATED_CONFIRM", "/my-medical-record/" + recordId);
            patientData.put("loai_benh_an_ten", typeLabel);
            dispatch.notifyPerson(
                    patientId,
                    NotificationType.HO_SO_BENH_AN,
                    "Đã tạo hồ sơ bệnh án mới",
                    "Hồ sơ bệnh án (" + typeLabel + ") của bạn đã được ghi nhận và đang chờ bác sĩ tiếp nhận.",
                    patientData,
                    true
            );
        }
    }

    // 4.1.2: Bệnh nhân điền hoặc cập nhật phiếu tự khai trước khám
    public void onPreVisitFormSaved(Long recordId, Long patientId) {
        if (recordId == null) return;
        String patientName = findPatientNameOrNull(recordId, patientId);
        String patientPhrase = formatPatientPhrase(patientName);
        Long assignedDoctorId = findLatestDoctorForRecord(recordId);
        Map<String, Object> data = recordData(recordId, "PRE_VISIT_FORM_UPDATED", "/medical-records/" + recordId + "/answers");
        if (patientName != null) data.put("ten_benh_nhan", patientName);

        if (assignedDoctorId != null) {
            dispatch.notifyPerson(
                    assignedDoctorId,
                    NotificationType.HO_SO_BENH_AN,
                    patientPhrase + " cập nhật phiếu tự khai",
                    patientPhrase + " vừa điền/cập nhật phiếu tự khai trước khám.",
                    data,
                    true
            );
        } else {
            dispatch.notifyRoles(
                    List.of("receptionist", "doctor"),
                    NotificationType.HO_SO_BENH_AN,
                    patientPhrase + " cập nhật phiếu tự khai",
                    patientPhrase + " vừa cập nhật phiếu tự khai trước khám.",
                    data,
                    true
            );
        }
    }

    // 4.1.3: Bệnh nhân nộp hoàn tất phiếu tự khai (khóa chỉnh sửa phiếu)
    public void onPreVisitFormSubmitted(Long recordId, Long patientId) {
        if (recordId == null) return;
        String patientName = findPatientNameOrNull(recordId, patientId);
        String patientPhrase = formatPatientPhrase(patientName);
        Long assignedDoctorId = findLatestDoctorForRecord(recordId);
        Map<String, Object> staffData = recordData(recordId, "PRE_VISIT_FORM_SUBMITTED", "/medical-records/" + recordId + "/answers");
        if (patientName != null) staffData.put("ten_benh_nhan", patientName);

        if (assignedDoctorId != null) {
            dispatch.notifyPerson(
                    assignedDoctorId,
                    NotificationType.HO_SO_BENH_AN,
                    patientPhrase + " đã hoàn tất phiếu tự khai",
                    patientPhrase + " đã nộp hoàn tất phiếu tự khai trước khám và khóa chỉnh sửa.",
                    staffData,
                    true
            );
        } else {
            dispatch.notifyRoles(
                    List.of("receptionist", "doctor"),
                    NotificationType.HO_SO_BENH_AN,
                    patientPhrase + " đã hoàn tất phiếu tự khai",
                    patientPhrase + " đã nộp hoàn tất phiếu tự khai trước khám.",
                    staffData,
                    true
            );
        }
        if (patientId != null) {
            dispatch.notifyPerson(
                    patientId,
                    NotificationType.HO_SO_BENH_AN,
                    "Đã nộp phiếu tự khai trước khám",
                    "Phiếu tự khai trước khám của bạn đã được ghi nhận và khóa chỉnh sửa.",
                    recordData(recordId, "PRE_VISIT_FORM_SUBMITTED_CONFIRM", "/my-medical-record/" + recordId + "/answers"),
                    true
            );
        }
    }

    // 4.1.4: Bác sĩ tiếp nhận hồ sơ bệnh án
    public void onMedicalRecordAccepted(Long recordId, Long patientId, Long doctorId, Long sessionId) {
        if (recordId == null) return;
        String patientName = findPatientNameOrNull(recordId, patientId);
        String patientPhrase = formatPatientPhrase(patientName);
        String doctorName = firstNonBlank(findPersonName(doctorId, null), findCurrentActorPersonName());
        String doctorPhrase = doctorName != null ? "Bác sĩ " + doctorName : "Bác sĩ phụ trách";

        if (patientId != null) {
            Map<String, Object> patientData = recordData(recordId, "MR_ACCEPTED", "/my-medical-record/" + recordId);
            if (sessionId != null) patientData.put("ma_phien_kham", sessionId);
            if (doctorName != null) patientData.put("ten_bac_si", doctorName);
            dispatch.notifyPerson(
                    patientId,
                    NotificationType.HO_SO_BENH_AN,
                    doctorPhrase + " đã tiếp nhận hồ sơ",
                    doctorPhrase + " đã tiếp nhận hồ sơ bệnh án của bạn.",
                    patientData,
                    true
            );
        }
        Map<String, Object> recepData = recordData(recordId, "MR_ACCEPTED_DISPATCH", "/medical-records/" + recordId);
        if (doctorId != null) recepData.put("ma_bac_si", doctorId);
        if (patientName != null) recepData.put("ten_benh_nhan", patientName);
        if (doctorName != null) recepData.put("ten_bac_si", doctorName);
        dispatch.notifyRoles(
                List.of("receptionist"),
                NotificationType.HO_SO_BENH_AN,
                "Hồ sơ của " + lowercaseFirst(patientPhrase) + " đã được tiếp nhận",
                doctorPhrase + " đã tiếp nhận hồ sơ bệnh án của " + lowercaseFirst(patientPhrase) + ".",
                recepData,
                true
        );
    }

    // 4.1.7: Bác sĩ chốt lại phân loại bệnh án (cấp/mạn) khác với gợi ý ban đầu
    public void onClassificationOverridden(Long recordId, Long patientId, String suggestedType, String confirmedType) {
        if (recordId == null || patientId == null) return;
        String suggestedLabel = formatRecordType(suggestedType);
        String confirmedLabel = formatRecordType(confirmedType);
        String doctorName = firstNonBlank(findPersonName(findLatestDoctorForRecord(recordId), null), findCurrentActorPersonName());
        String doctorPhrase = doctorName != null ? "Bác sĩ " + doctorName : "Bác sĩ";
        Map<String, Object> data = recordData(recordId, "CLASSIFICATION_CHANGED", "/my-medical-record/" + recordId);
        data.put("suggested_type", suggestedType);
        data.put("confirmed_type", confirmedType);
        data.put("loai_benh_an_ten", confirmedLabel);
        if (doctorName != null) data.put("ten_bac_si", doctorName);
        dispatch.notifyPerson(
                patientId,
                NotificationType.HO_SO_BENH_AN,
                doctorPhrase + " cập nhật phân loại hồ sơ",
                doctorPhrase + " đã chốt lại phân loại hồ sơ của bạn sang " + confirmedLabel
                        + " (thay cho gợi ý ban đầu " + suggestedLabel + "). Vui lòng xem hướng dẫn theo dõi.",
                data,
                true
        );
    }

    // 4.1.8: Bác sĩ hoàn thành hồ sơ bệnh án và ghi lời dặn dò điều trị
    public void onMedicalRecordCompleted(Long recordId, Long patientId, boolean hasInstructions) {
        if (recordId == null || patientId == null) return;
        String doctorName = firstNonBlank(findPersonName(findLatestDoctorForRecord(recordId), null), findCurrentActorPersonName());
        String byDoctor = doctorName == null ? "bác sĩ" : ("Bác sĩ " + doctorName);
        String body = hasInstructions
                ? "Hồ sơ bệnh án của bạn đã được " + byDoctor + " hoàn thành. Vui lòng xem lời dặn dò điều trị trong hồ sơ."
                : "Hồ sơ bệnh án của bạn đã được " + byDoctor + " hoàn thành.";
        Map<String, Object> data = recordData(recordId, "MR_COMPLETED", "/my-medical-record/" + recordId);
        if (doctorName != null) data.put("ten_bac_si", doctorName);
        dispatch.notifyPerson(
                patientId,
                NotificationType.HO_SO_BENH_AN,
                doctorName == null ? "Hồ sơ bệnh án đã hoàn thành" : ("Bác sĩ " + doctorName + " đã hoàn thành hồ sơ"),
                body,
                data,
                true
        );
    }

    // 4.1.9: Bác sĩ hoặc Quản trị viên hủy (xóa mềm) hồ sơ bệnh án
    public void onMedicalRecordCancelled(Long recordId, Long patientId, Long assignedDoctorId, boolean cancelledByAdmin, String reason) {
        if (recordId == null) return;
        String patientName = findPatientNameOrNull(recordId, patientId);
        String patientPhrase = formatPatientPhrase(patientName);
        String actorName = firstNonBlank(
                findCurrentActorPersonName(),
                !cancelledByAdmin ? findPersonName(assignedDoctorId, null) : null
        );
        String actorPhrase = cancelledByAdmin
                ? (actorName != null ? "Quản trị viên " + actorName : "Quản trị viên")
                : (actorName != null ? "Bác sĩ " + actorName : "Bác sĩ");
        String suffix = (reason != null && !reason.isBlank()) ? " Lý do: " + reason.strip() : "";
        if (patientId != null) {
            Map<String, Object> data = recordData(recordId, "MR_CANCELLED", "/my-medical-record");
            if (patientName != null) data.put("ten_benh_nhan", patientName);
            if (actorName != null) data.put("ten_nguoi_thuc_hien", actorName);
            dispatch.notifyPerson(
                    patientId,
                    NotificationType.HO_SO_BENH_AN,
                    actorPhrase + " đã hủy hồ sơ bệnh án",
                    actorPhrase + " đã hủy hồ sơ bệnh án của bạn." + suffix,
                    data,
                    true
            );
        }
        if (cancelledByAdmin && assignedDoctorId != null) {
            Map<String, Object> docData = recordData(recordId, "MR_CANCELLED_BY_ADMIN", "/medical-records");
            if (patientName != null) docData.put("ten_benh_nhan", patientName);
            if (actorName != null) docData.put("ten_nguoi_thuc_hien", actorName);
            dispatch.notifyPerson(
                    assignedDoctorId,
                    NotificationType.HO_SO_BENH_AN,
                    actorPhrase + " đã hủy hồ sơ của " + lowercaseFirst(patientPhrase),
                    "Hồ sơ bệnh án của " + lowercaseFirst(patientPhrase) + " bạn phụ trách đã bị "
                            + lowercaseFirst(actorPhrase) + " hủy." + suffix,
                    docData,
                    true
            );
        }
    }

    // ==================== 4.2 Phiên khám & Lịch tái khám ====================

    // 4.2.1: Bác sĩ tạo phiên khám mới hoặc phiên tái khám
    public void onSessionCreated(Long recordId, Long sessionId, Long patientId, Integer visitNumber) {
        if (recordId == null || patientId == null) return;
        boolean followUp = visitNumber != null && visitNumber > 1;
        String doctorName = firstNonBlank(findPersonName(findDoctorForSession(sessionId).orElse(null), null), findCurrentActorPersonName());
        String doctorPhrase = doctorName != null ? "Bác sĩ " + doctorName : "Bác sĩ";
        String roomName = findRoomNameForSession(sessionId);
        String visitDate = findVisitDateForSession(sessionId);

        Map<String, Object> data = recordData(recordId, "SESSION_CREATED", "/my-medical-record/" + recordId);
        if (sessionId != null) data.put("ma_phien_kham", sessionId);
        if (doctorName != null) data.put("ten_bac_si", doctorName);
        if (roomName != null) data.put("ten_phong_kham", roomName);

        StringBuilder body = new StringBuilder();
        body.append(doctorPhrase)
                .append(" vừa tạo phiên ")
                .append(followUp ? "tái khám" : "khám mới");
        if (visitNumber != null) body.append(" (lần khám thứ ").append(visitNumber).append(")");
        if (visitDate != null) body.append(" vào ngày ").append(visitDate);
        if (roomName != null) body.append(" tại ").append(roomName);
        body.append(".");

        String title = doctorName != null
                ? doctorPhrase + (followUp ? " tạo phiên tái khám mới" : " tạo phiên khám mới")
                : (followUp ? "Có phiên tái khám mới" : "Có phiên khám mới");
        dispatch.notifyPerson(
                patientId,
                NotificationType.PHIEN_KHAM,
                title,
                body.toString(),
                data,
                true
        );
    }

    // 4.2.2: Bác sĩ cập nhật hoặc hoàn tất ghi nhận thông tin khám trong phiên khám
    public void onSessionClinicalUpdated(Long recordId, Long sessionId, Long patientId) {
        if (recordId == null || patientId == null) return;
        String doctorName = firstNonBlank(findPersonName(findDoctorForSession(sessionId).orElse(null), null), findCurrentActorPersonName());
        String doctorPhrase = doctorName != null ? "Bác sĩ " + doctorName : "Bác sĩ";
        Map<String, Object> data = recordData(recordId, "SESSION_UPDATED", "/my-medical-record/" + recordId);
        if (sessionId != null) data.put("ma_phien_kham", sessionId);
        if (doctorName != null) data.put("ten_bac_si", doctorName);

        dispatch.notifyPerson(
                patientId,
                NotificationType.PHIEN_KHAM,
                doctorPhrase + " đã cập nhật thông tin khám",
                doctorPhrase + " vừa cập nhật thông tin ghi nhận khám trong phiên khám của bạn.",
                data,
                true
        );
    }

    // 4.2.3: Bác sĩ đặt mới hoặc thay đổi ngày hẹn tái khám
    public void onFollowUpDateChanged(Long recordId, Long sessionId, Long patientId, LocalDate followUpDate, boolean changed) {
        if (recordId == null || patientId == null || followUpDate == null) return;
        String doctorName = firstNonBlank(findPersonName(findDoctorForSession(sessionId).orElse(null), null), findCurrentActorPersonName());
        String doctorPhrase = doctorName != null ? "Bác sĩ " + doctorName : "Bác sĩ";
        String formattedDate = formatDate(followUpDate);
        Map<String, Object> data = recordData(recordId, "FOLLOW_UP_SCHEDULED", "/my-medical-record/" + recordId);
        if (sessionId != null) data.put("ma_phien_kham", sessionId);
        data.put("ngay_hen_tai_kham", formattedDate);
        if (doctorName != null) data.put("ten_bac_si", doctorName);

        dispatch.notifyPerson(
                patientId,
                NotificationType.NHAC_TAI_KHAM,
                doctorPhrase + (changed ? " dời lịch hẹn tái khám" : " đặt lịch hẹn tái khám"),
                doctorPhrase
                        + (changed ? " đã dời lịch hẹn tái khám của bạn sang ngày " : " đã đặt lịch hẹn tái khám cho bạn vào ngày ")
                        + formattedDate + ".",
                data,
                true
        );
    }

    // ==================== 4.3 Tổn thương da & Kho ảnh ====================

    // 4.3.1 -> 4.3.8: Cập nhật tổn thương da gửi bác sĩ phụ trách
    public void onLesionUpdateForRecord(Long recordId, Long episodeId, String eventKey, String title, String body) {
        if (recordId == null) return;
        Set<Long> doctorIds = findDoctorsForRecord(recordId);
        if (doctorIds.isEmpty()) return;
        String patientName = findPatientNameOrNull(recordId, null);
        String patientPhrase = formatPatientPhrase(patientName);
        String episodeName = findLesionEpisodeName(episodeId);

        Map<String, Object> data = recordData(recordId, eventKey, "/medical-records/" + recordId);
        if (patientName != null) data.put("ten_benh_nhan", patientName);
        if (episodeId != null) data.put("ma_dot_ton_thuong", episodeId);
        if (episodeName != null) data.put("ten_dot_ton_thuong", episodeName);

        String enrichedTitle = title;
        if (patientName != null && !title.contains(patientName)) {
            if (title.startsWith("Bệnh nhân ")) {
                enrichedTitle = patientPhrase + " " + title.substring("Bệnh nhân ".length());
            } else {
                enrichedTitle = patientPhrase + ": " + title;
            }
        }

        String enrichedBody = body;
        if (patientName != null && !body.contains(patientName)) {
            if (body.startsWith("Bệnh nhân ")) {
                enrichedBody = patientPhrase + " " + body.substring("Bệnh nhân ".length());
            } else {
                enrichedBody = patientPhrase + " — " + lowercaseFirst(body);
            }
        }
        dispatch.notifyPersons(doctorIds, NotificationType.TON_THUONG_DA, enrichedTitle, enrichedBody, data, true);
    }

    // 4.3.9 & 4.3.10: Đính kèm / gỡ ảnh khỏi câu trả lời trong phiếu
    public void onAnswerImageChanged(Long recordId, Long sessionId, Long answerId, boolean linked, int count) {
        Set<Long> doctorIds = new LinkedHashSet<>();
        if (sessionId != null) {
            findDoctorForSession(sessionId).ifPresent(doctorIds::add);
        }
        if (doctorIds.isEmpty() && recordId != null) {
            doctorIds.addAll(findDoctorsForRecord(recordId));
        }
        if (doctorIds.isEmpty()) return;

        String patientName = findPatientNameOrNull(recordId, null);
        String patientPhrase = formatPatientPhrase(patientName);
        String questionText = findQuestionTextByAnswerId(answerId);
        String url = recordId != null ? "/medical-records/" + recordId + "/answers" : "/media/answer-images";
        Map<String, Object> data = new LinkedHashMap<>();
        if (recordId != null) data.put("ma_ho_so", recordId);
        if (sessionId != null) data.put("ma_phien_kham", sessionId);
        if (answerId != null) data.put("ma_cau_tra_loi", answerId);
        if (patientName != null) data.put("ten_benh_nhan", patientName);
        if (questionText != null) data.put("noi_dung_cau_hoi", questionText);
        data.put("event_key", linked ? "ANSWER_IMAGE_LINKED" : "ANSWER_IMAGE_UNLINKED");
        data.put("url", url);

        String targetLabel = questionText != null
                ? "câu hỏi \"" + truncate(questionText, 80) + "\""
                : "phiếu khám";
        String title = patientPhrase + (linked ? " đính kèm ảnh vào phiếu khám" : " gỡ ảnh khỏi phiếu khám");
        String body = linked
                ? patientPhrase + " vừa đính kèm " + Math.max(1, count) + " ảnh vào " + targetLabel + "."
                : patientPhrase + " vừa gỡ một ảnh khỏi " + targetLabel + ".";
        dispatch.notifyPersons(doctorIds, NotificationType.TON_THUONG_DA, title, body, data, true);
    }

    // ==================== 4.4 Theo dõi UAS7 / AAS & Cảnh báo khẩn cấp ====================

    // 4.4.1: Bệnh nhân tạo chu kỳ theo dõi UAS7 mới (7 ngày)
    public void onUas7CycleCreated(Long patientId, Long cycleId, LocalDate startDate, LocalDate endDate) {
        if (patientId == null) return;
        String patientName = findPersonName(patientId, null);
        String patientPhrase = formatPatientPhrase(patientName);
        String period = formatDate(startDate) + " – " + formatDate(endDate);

        Map<String, Object> patientData = new LinkedHashMap<>();
        if (cycleId != null) patientData.put("ma_chu_ky", cycleId);
        patientData.put("chu_ky_thoi_gian", period);
        patientData.put("event_key", "UAS7_CYCLE_CREATED");
        patientData.put("url", "/uas7");
        dispatch.notifyPerson(
                patientId,
                NotificationType.NHAC_NHAT_KY,
                "Đã bắt đầu chu kỳ theo dõi UAS7 mới",
                "Chu kỳ 7 ngày (" + period + ") đã được tạo. Hãy ghi nhận điểm triệu chứng mỗi ngày.",
                patientData,
                true
        );

        Set<Long> doctorIds = findDoctorsForActiveChronicRecords(patientId);
        if (!doctorIds.isEmpty()) {
            Map<String, Object> docData = new LinkedHashMap<>(patientData);
            docData.put("ma_benh_nhan", patientId);
            if (patientName != null) docData.put("ten_benh_nhan", patientName);
            dispatch.notifyPersons(
                    doctorIds,
                    NotificationType.NHAC_NHAT_KY,
                    patientPhrase + " bắt đầu chu kỳ UAS7 mới",
                    patientPhrase + " đã tạo chu kỳ theo dõi UAS7 (" + period + ").",
                    docData,
                    true
            );
        }
    }

    // 4.4.2: Bệnh nhân ghi nhận điểm UAS7 hằng ngày
    public void onUas7DailyScoreRecorded(Long patientId, Long recordId, LocalDate scoreDate, int dailyScore) {
        if (patientId == null) return;
        String patientName = findPersonName(patientId, null);
        String patientPhrase = formatPatientPhrase(patientName);
        String formattedDate = formatDate(scoreDate);

        Map<String, Object> patientData = new LinkedHashMap<>();
        if (recordId != null) patientData.put("ma_ho_so", recordId);
        patientData.put("score_date", scoreDate.toString());
        patientData.put("daily_score", dailyScore);
        patientData.put("event_key", "UAS7_DAILY_RECORDED");
        patientData.put("url", "/uas7");
        dispatch.notifyPerson(
                patientId,
                NotificationType.NHAC_NHAT_KY,
                "Đã ghi nhận điểm UAS7 ngày " + formattedDate,
                "Điểm UAS ngày " + formattedDate + " của bạn (" + dailyScore + "/6) đã được lưu.",
                patientData,
                true
        );

        if (dailyScore >= 5) {
            Set<Long> doctorIds = recordId != null ? findDoctorsForRecord(recordId) : findDoctorsForActiveChronicRecords(patientId);
            if (!doctorIds.isEmpty()) {
                Map<String, Object> docData = new LinkedHashMap<>(patientData);
                docData.put("ma_benh_nhan", patientId);
                if (patientName != null) docData.put("ten_benh_nhan", patientName);
                docData.put("event_key", "UAS7_DAILY_HIGH_SCORE");
                dispatch.notifyPersons(
                        doctorIds,
                        NotificationType.NHAC_NHAT_KY,
                        "Cảnh báo: " + patientPhrase + " có điểm UAS7 mức nặng",
                        patientPhrase + " ghi nhận điểm UAS ngày " + formattedDate + " ở mức cao (" + dailyScore + "/6).",
                        docData,
                        true
                );
            }
        }
    }

    // 4.4.6: Bệnh nhân ghi nhận có đợt sưng phù mạch (AAS)
    public void onAasSwellingRecorded(Long patientId, Long recordId, LocalDate date, int dailyScore) {
        if (patientId == null) return;
        Set<Long> doctorIds = recordId != null ? findDoctorsForRecord(recordId) : findDoctorsForActiveChronicRecords(patientId);
        if (doctorIds.isEmpty()) return;
        String patientName = findPersonName(patientId, null);
        String patientPhrase = formatPatientPhrase(patientName);
        LocalDate effectiveDate = date != null ? date : LocalDate.now();
        String formattedDate = formatDate(effectiveDate);

        Map<String, Object> data = new LinkedHashMap<>();
        if (recordId != null) data.put("ma_ho_so", recordId);
        data.put("ma_benh_nhan", patientId);
        if (patientName != null) data.put("ten_benh_nhan", patientName);
        data.put("ngay_theo_doi", effectiveDate.toString());
        data.put("daily_score", dailyScore);
        data.put("event_key", "AAS_SWELLING_EPISODE");
        data.put("url", recordId != null ? "/medical-records/" + recordId : "/uas7");
        dispatch.notifyPersons(
                doctorIds,
                NotificationType.NHAC_NHAT_KY,
                patientPhrase + " ghi nhận đợt sưng phù mạch (AAS)",
                patientPhrase + " vừa ghi nhận đợt sưng phù mạch ngày " + formattedDate
                        + " trong nhật ký AAS (điểm mức độ: " + dailyScore + "/12).",
                data,
                true
        );
    }

    // 4.4.7: Bệnh nhân sàng lọc báo động đỏ có nguy cơ phản vệ hoặc nhấn nút gọi cấp cứu
    public void onRedFlagEmergency(Long patientId, Long screeningId, boolean pressedEmergencyCall) {
        String patientName = patientId != null ? findPersonName(patientId, null) : null;
        String patientPhrase = formatPatientPhrase(patientName);
        String patientPhone = patientId != null ? findPersonPhone(patientId) : null;
        String who = patientPhrase + (patientPhone != null ? " (SĐT: " + patientPhone + ")" : "");

        Map<String, Object> staffData = new LinkedHashMap<>();
        if (screeningId != null) staffData.put("ma_luot_sang_loc", screeningId);
        if (patientId != null) {
            staffData.put("ma_benh_nhan", patientId);
            if (patientName != null) staffData.put("ten_benh_nhan", patientName);
        }
        staffData.put("pressed_emergency_call", pressedEmergencyCall);
        staffData.put("event_key", pressedEmergencyCall ? "RED_FLAG_EMERGENCY_CALL" : "RED_FLAG_ANAPHYLAXIS");
        staffData.put("url", patientId != null ? "/medical-records?patient_id=" + patientId : "/notifications");

        String staffTitle = pressedEmergencyCall
                ? "KHẨN CẤP: " + patientPhrase + " nhấn nút gọi cấp cứu"
                : "KHẨN CẤP: " + patientPhrase + " có nguy cơ phản vệ";
        String staffBody = who + (pressedEmergencyCall
                ? " vừa nhấn nút gọi cấp cứu sau sàng lọc báo động đỏ."
                : " có dấu hiệu nguy cơ phản vệ trong sàng lọc báo động đỏ.");

        dispatch.notifyRoles(
                List.of("doctor", "receptionist", "admin"),
                NotificationType.CANH_BAO_KHAN_CAP,
                staffTitle,
                staffBody,
                staffData,
                true
        );

        if (patientId != null) {
            Map<String, Object> patientData = new LinkedHashMap<>(staffData);
            patientData.put("url", "/notifications");
            dispatch.notifyPerson(
                    patientId,
                    NotificationType.CANH_BAO_KHAN_CAP,
                    "Cảnh báo khẩn cấp: Nguy cơ phản vệ",
                    "Vui lòng giữ bình tĩnh, liên hệ ngay cơ sở y tế gần nhất hoặc gọi cấp cứu 115 để được xử trí kịp thời.",
                    patientData,
                    true
            );
        }
    }

    // ==================== 4.5 Đơn thuốc & Chỉ dẫn ngừng thuốc ====================

    // 4.5.1: Bác sĩ tạo đơn thuốc mới
    public void onPrescriptionCreated(Long recordId, Long prescriptionId, Long patientId) {
        if (patientId == null) return;
        String doctorName = firstNonBlank(findDoctorNameByPrescription(prescriptionId), findCurrentActorPersonName());
        String doctorPhrase = doctorName != null ? "Bác sĩ " + doctorName : "Bác sĩ";
        String medicines = findPrescriptionMedicinesSummary(prescriptionId);

        Map<String, Object> data = recordData(recordId, "PRESCRIPTION_CREATED", "/my-medical-record/" + recordId);
        if (prescriptionId != null) data.put("ma_don_thuoc", prescriptionId);
        if (medicines != null) data.put("ten_thuoc", medicines);
        if (doctorName != null) data.put("ten_bac_si", doctorName);

        String body = doctorPhrase
                + " vừa kê đơn thuốc mới"
                + (medicines != null ? " gồm: " + medicines : "")
                + ".";
        dispatch.notifyPerson(
                patientId,
                NotificationType.DON_THUOC,
                doctorName != null ? (doctorPhrase + " đã kê đơn thuốc mới") : "Bạn có đơn thuốc mới",
                body,
                data,
                true
        );
    }

    // 4.5.2: Bác sĩ chỉnh sửa hoặc hủy đơn thuốc
    public void onPrescriptionUpdatedOrCancelled(Long recordId, Long prescriptionId, Long patientId, boolean cancelled) {
        if (patientId == null) return;
        String medicines = findPrescriptionMedicinesSummary(prescriptionId);
        String doctorName = firstNonBlank(findDoctorNameByPrescription(prescriptionId), findCurrentActorPersonName());
        String doctorPhrase = doctorName != null ? "Bác sĩ " + doctorName : "Bác sĩ";

        Map<String, Object> data = recordData(recordId, cancelled ? "PRESCRIPTION_CANCELLED" : "PRESCRIPTION_UPDATED",
                recordId != null ? "/my-medical-record/" + recordId : "/notifications");
        if (prescriptionId != null) data.put("ma_don_thuoc", prescriptionId);
        if (medicines != null) data.put("ten_thuoc", medicines);
        if (doctorName != null) data.put("ten_bac_si", doctorName);

        String rxLabel = medicines != null ? ("đơn thuốc (" + medicines + ")") : "đơn thuốc của bạn";
        dispatch.notifyPerson(
                patientId,
                NotificationType.DON_THUOC,
                doctorPhrase + (cancelled ? " đã hủy đơn thuốc" : " đã chỉnh sửa đơn thuốc"),
                cancelled
                        ? doctorPhrase + " đã hủy " + rxLabel + "."
                        : doctorPhrase + " vừa cập nhật " + rxLabel + ".",
                data,
                true
        );
    }

    // 4.5.3: Bác sĩ kê chỉ dẫn ngừng thuốc trước khi tái khám / làm nghiệm pháp kích thích
    public void onStopMedicationInstructed(Long recordId, Long prescriptionId, Long patientId, String medicineName, LocalDate stopDate) {
        if (patientId == null) return;
        String doctorName = firstNonBlank(
                findDoctorNameByPrescription(prescriptionId),
                recordId != null ? findPersonName(findLatestDoctorForRecord(recordId), null) : null,
                findCurrentActorPersonName()
        );
        String doctorPhrase = doctorName != null ? "Bác sĩ " + doctorName : "Bác sĩ";

        Map<String, Object> data = recordData(recordId, "STOP_MEDICATION_INSTRUCTED",
                recordId != null ? "/my-medical-record/" + recordId : "/notifications");
        if (prescriptionId != null) data.put("ma_don_thuoc", prescriptionId);
        if (medicineName != null) data.put("ten_thuoc", medicineName);
        if (doctorName != null) data.put("ten_bac_si", doctorName);
        if (stopDate != null) data.put("ngung_tu_ngay", stopDate.toString());

        String dateText = stopDate != null ? (" từ ngày " + formatDate(stopDate)) : "";
        dispatch.notifyPerson(
                patientId,
                NotificationType.DON_THUOC,
                doctorPhrase + " chỉ dẫn ngừng thuốc",
                doctorPhrase + " chỉ dẫn ngừng thuốc " + (medicineName != null && !medicineName.isBlank() ? medicineName : "theo đơn") + dateText + ".",
                data,
                true
        );
    }

    // ==================== 4.6 Xét nghiệm cận lâm sàng ====================

    // 4.6.1: Bác sĩ tạo phiếu yêu cầu xét nghiệm mới
    public void onLabRequestCreated(Long recordId, Long labRequestId, Long patientId) {
        String patientName = findPatientNameOrNull(recordId, patientId);
        String patientPhrase = formatPatientPhrase(patientName);
        String doctorName = firstNonBlank(
                findDoctorNameByLabRequest(labRequestId),
                recordId != null ? findPersonName(findLatestDoctorForRecord(recordId), null) : null,
                findCurrentActorPersonName()
        );
        String doctorPhrase = doctorName != null ? "Bác sĩ " + doctorName : "Bác sĩ";
        String testsSummary = findLabTestsSummary(labRequestId);
        String testsLabel = testsSummary != null ? testsSummary : "xét nghiệm cận lâm sàng";

        if (patientId != null) {
            Map<String, Object> patientData = recordData(recordId, "LAB_REQUEST_CREATED", "/lab-results");
            if (labRequestId != null) patientData.put("ma_phieu_xet_nghiem", labRequestId);
            if (testsSummary != null) patientData.put("ten_xet_nghiem", testsSummary);
            if (doctorName != null) patientData.put("ten_bac_si", doctorName);
            dispatch.notifyPerson(
                    patientId,
                    NotificationType.XET_NGHIEM,
                    doctorPhrase + " chỉ định xét nghiệm mới",
                    doctorPhrase + " vừa chỉ định " + testsLabel + " cho hồ sơ bệnh án của bạn.",
                    patientData,
                    true
            );
        }
        Map<String, Object> labData = recordData(recordId, "LAB_REQUEST_NEW_FOR_STAFF", "/lab-results");
        if (labRequestId != null) labData.put("ma_phieu_xet_nghiem", labRequestId);
        if (patientName != null) labData.put("ten_benh_nhan", patientName);
        if (testsSummary != null) labData.put("ten_xet_nghiem", testsSummary);
        if (doctorName != null) labData.put("ten_bac_si", doctorName);
        dispatch.notifyRoles(
                List.of("receptionist", "doctor", "admin"),
                NotificationType.XET_NGHIEM,
                "Yêu cầu xét nghiệm mới cho " + lowercaseFirst(patientPhrase),
                patientPhrase + " có chỉ định " + testsLabel
                        + (doctorName != null ? " (do " + doctorPhrase + " chỉ định)" : "")
                        + " đang chờ tiếp nhận mẫu.",
                labData,
                true
        );
    }

    // 4.6.2: Phiếu yêu cầu xét nghiệm chuyển sang trạng thái đang xử lý
    public void onLabRequestInProgress(Long recordId, Long labRequestId, Long patientId) {
        if (patientId == null) return;
        String testsSummary = findLabTestsSummary(labRequestId);
        String staffName = findCurrentActorPersonName();
        Map<String, Object> data = recordData(recordId, "LAB_REQUEST_IN_PROGRESS", "/lab-results");
        if (labRequestId != null) data.put("ma_phieu_xet_nghiem", labRequestId);
        if (testsSummary != null) data.put("ten_xet_nghiem", testsSummary);
        if (staffName != null) data.put("ten_nguoi_thuc_hien", staffName);

        String labLabel = testsSummary != null ? ("Yêu cầu xét nghiệm (" + testsSummary + ")") : "Phiếu yêu cầu xét nghiệm";
        dispatch.notifyPerson(
                patientId,
                NotificationType.XET_NGHIEM,
                "Phiếu xét nghiệm đang được xử lý",
                labLabel + " của bạn đã được " + (staffName != null ? staffName + " " : "") + "tiếp nhận và đang xử lý.",
                data,
                true
        );
    }

    // 4.6.3: Phiếu yêu cầu xét nghiệm bị hủy
    public void onLabRequestCancelled(Long recordId, Long labRequestId, Long patientId, Long orderingDoctorId, boolean cancelledByOther) {
        String patientName = findPatientNameOrNull(recordId, patientId);
        String patientPhrase = formatPatientPhrase(patientName);
        String testsSummary = findLabTestsSummary(labRequestId);
        String actorName = findCurrentActorPersonName();
        Map<String, Object> data = recordData(recordId, "LAB_REQUEST_CANCELLED", "/lab-results");
        if (labRequestId != null) data.put("ma_phieu_xet_nghiem", labRequestId);
        if (patientName != null) data.put("ten_benh_nhan", patientName);
        if (testsSummary != null) data.put("ten_xet_nghiem", testsSummary);
        if (actorName != null) data.put("ten_nguoi_thuc_hien", actorName);

        String labLabel = testsSummary != null ? ("Yêu cầu xét nghiệm (" + testsSummary + ")") : "Phiếu yêu cầu xét nghiệm";
        if (patientId != null) {
            dispatch.notifyPerson(
                    patientId,
                    NotificationType.XET_NGHIEM,
                    "Phiếu yêu cầu xét nghiệm đã bị hủy",
                    labLabel + " của bạn đã bị " + (actorName != null ? actorName + " " : "") + "hủy.",
                    data,
                    true
            );
        }
        if (cancelledByOther && orderingDoctorId != null) {
            dispatch.notifyPerson(
                    orderingDoctorId,
                    NotificationType.XET_NGHIEM,
                    "Phiếu xét nghiệm của " + lowercaseFirst(patientPhrase) + " đã bị hủy",
                    labLabel + " của " + lowercaseFirst(patientPhrase) + " đã bị "
                            + (actorName != null ? actorName : "bộ phận xét nghiệm") + " hủy.",
                    data,
                    true
            );
        }
    }

    // 4.6.4 & 4.6.5: Có kết quả xét nghiệm mới (không đưa giá trị kết quả/chẩn đoán vào tiêu đề) + chỉ số bất thường
    public void onLabResultsRecorded(Long recordId, Long labRequestId, Long patientId, Long orderingDoctorId, boolean completedAll, boolean hasAbnormal) {
        String patientName = findPatientNameOrNull(recordId, patientId);
        String patientPhrase = formatPatientPhrase(patientName);
        String testsSummary = findLabTestsSummary(labRequestId);
        String orderingDoctorName = findPersonName(orderingDoctorId, null);
        String actorName = findCurrentActorPersonName();
        String labLabel = testsSummary != null ? ("Kết quả xét nghiệm (" + testsSummary + ")") : "Phiếu xét nghiệm";

        Map<String, Object> baseData = recordData(recordId,
                hasAbnormal ? "LAB_RESULT_ABNORMAL" : "LAB_RESULT_READY",
                "/lab-results");
        if (labRequestId != null) baseData.put("ma_phieu_xet_nghiem", labRequestId);
        if (patientName != null) baseData.put("ten_benh_nhan", patientName);
        if (testsSummary != null) baseData.put("ten_xet_nghiem", testsSummary);
        if (orderingDoctorName != null) baseData.put("ten_bac_si", orderingDoctorName);
        baseData.put("completed", completedAll);
        baseData.put("abnormal", hasAbnormal);

        if (patientId != null) {
            String title = hasAbnormal
                    ? "Có kết quả xét nghiệm cần lưu ý"
                    : "Có kết quả xét nghiệm cận lâm sàng mới";
            String doctorDiscuss = orderingDoctorName != null ? "bác sĩ " + orderingDoctorName : "bác sĩ";
            String body = hasAbnormal
                    ? labLabel + " đã có kết quả mới. Vui lòng mở ứng dụng để xem chi tiết và trao đổi với " + doctorDiscuss + "."
                    : (completedAll
                        ? labLabel + " của bạn đã hoàn thành. Vui lòng kiểm tra trong ứng dụng."
                        : labLabel + " của bạn vừa có kết quả mới. Vui lòng kiểm tra trong ứng dụng.");
            dispatch.notifyPerson(
                    patientId,
                    NotificationType.KET_QUA_CAN_LAM_SANG,
                    title,
                    body,
                    baseData,
                    true
            );
        }

        if (orderingDoctorId != null) {
            String title = hasAbnormal
                    ? "Kết quả xét nghiệm của " + lowercaseFirst(patientPhrase) + " cần lưu ý"
                    : "Đã có kết quả xét nghiệm mới của " + lowercaseFirst(patientPhrase);
            String recordedBy = (actorName != null && !actorName.equals(orderingDoctorName))
                    ? " (do " + actorName + " ghi nhận)"
                    : "";
            String body = hasAbnormal
                    ? labLabel + " của " + lowercaseFirst(patientPhrase) + recordedBy + " có chỉ số bất thường / cần lưu ý."
                    : labLabel + " của " + lowercaseFirst(patientPhrase) + recordedBy + " đã có kết quả mới.";
            dispatch.notifyPerson(
                    orderingDoctorId,
                    NotificationType.KET_QUA_CAN_LAM_SANG,
                    title,
                    body,
                    baseData,
                    true
            );
        }
    }

    // ==================== 4.7 Tài khoản, Xác thực, Hồ sơ cá nhân & Bảo mật ====================

    // 4.7.1: Người dùng tự đăng ký tài khoản bệnh nhân thành công
    public void onPatientSelfSignedUp(Long accountId, String fullName) {
        if (accountId == null) return;
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Đăng ký tài khoản thành công",
                "Chào mừng " + safeName(fullName) + " đến với DrMayDay. Tài khoản của bạn đã sẵn sàng sử dụng.",
                securityData("ACCOUNT_SIGNUP", "/account/profile"),
                true
        );
    }

    // 4.7.2: Quản trị viên tạo tài khoản nhân viên hoặc người dùng mới
    public void onAdminCreatedAccount(Long accountId, String fullName, String roleName) {
        if (accountId == null) return;
        String roleText = (roleName != null && !roleName.isBlank()) ? " với vai trò " + formatRoleName(roleName) : "";
        String adminName = findCurrentActorPersonName();
        String byAdmin = adminName != null ? ("quản trị viên " + adminName) : "quản trị viên";
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Tài khoản mới đã được cấp",
                "Xin chào " + safeName(fullName) + ", tài khoản của bạn đã được " + byAdmin + " khởi tạo" + roleText + ".",
                securityData("ADMIN_CREATED_ACCOUNT", "/account/password"),
                true
        );
    }

    // 4.7.3: Bác sĩ tạo hồ sơ bệnh nhân mới kèm tài khoản đăng nhập
    public void onDoctorCreatedPatientAccount(Long accountId, String phone) {
        if (accountId == null) return;
        String fullName = findAccountDisplayName(accountId);
        String actorName = findCurrentActorPersonName();
        String byDoctor = actorName != null ? ("bác sĩ " + actorName) : "bác sĩ";
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Tài khoản bệnh nhân của bạn đã được tạo",
                "Xin chào " + fullName + ", " + byDoctor + " đã tạo hồ sơ bệnh nhân và tài khoản đăng nhập (SĐT: "
                        + safeName(phone) + "). Vui lòng đổi mật khẩu khi đăng nhập lần đầu.",
                securityData("DOCTOR_CREATED_PATIENT_ACCOUNT", "/account/password"),
                true
        );
    }

    // 4.7.4: Người dùng yêu cầu mã OTP khôi phục mật khẩu
    public void onPasswordResetOtpRequested(Long accountId, String channel, String destination) {
        if (accountId == null) return;
        Map<String, Object> data = securityData("OTP_REQUESTED", "/notifications");
        if (channel != null) data.put("channel", channel);
        String channelLabel = "EMAIL".equalsIgnoreCase(channel) ? "Email" : "tin nhắn SMS";
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Yêu cầu mã OTP khôi phục mật khẩu",
                "Hệ thống đã gửi mã OTP khôi phục mật khẩu qua " + channelLabel + " (" + maskDestination(destination) + ").",
                data,
                true
        );
    }

    // 4.7.5: Nhập sai mã OTP quá 5 lần khiến mã bị vô hiệu hóa
    public void onPasswordResetOtpLocked(Long accountId) {
        if (accountId == null) return;
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Cảnh báo bảo mật: Mã OTP đã bị vô hiệu hóa",
                "Mã OTP khôi phục mật khẩu đã bị vô hiệu hóa do nhập sai quá 5 lần liên tiếp.",
                securityData("OTP_LOCKED_OUT", "/notifications"),
                true
        );
    }

    // 4.7.6: Đặt lại mật khẩu thành công bằng OTP
    public void onPasswordResetSuccess(Long accountId) {
        if (accountId == null) return;
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Cảnh báo bảo mật: Mật khẩu đã được đặt lại",
                "Mật khẩu tài khoản của bạn vừa được đặt lại bằng mã OTP. Nếu không phải bạn thực hiện, hãy liên hệ quản trị viên ngay.",
                securityData("PASSWORD_RESET_OTP_SUCCESS", "/account/password"),
                true
        );
    }

    // 4.7.7: Người dùng đổi mật khẩu thành công
    public void onPasswordChanged(Long accountId) {
        if (accountId == null) return;
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Cảnh báo bảo mật: Đổi mật khẩu thành công",
                "Mật khẩu tài khoản của bạn vừa được thay đổi. Nếu không phải bạn thực hiện, vui lòng liên hệ hỗ trợ ngay.",
                securityData("PASSWORD_CHANGED", "/account/password"),
                true
        );
    }

    // 4.7.8: Đăng nhập thành công từ thiết bị, trình duyệt hoặc địa chỉ IP mới
    public void onNewDeviceLogin(Long accountId, String userAgent, String ipAddress) {
        if (accountId == null) return;
        Map<String, Object> data = securityData("NEW_DEVICE_LOGIN", "/notifications");
        if (ipAddress != null) data.put("ip", ipAddress);
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Cảnh báo đăng nhập từ thiết bị mới",
                "Phát hiện đăng nhập mới từ IP " + safeName(ipAddress) + " (" + summarizeUserAgent(userAgent) + ").",
                data,
                true
        );
    }

    // 4.7.9: Phát hiện tái sử dụng refresh token đã dùng (nghi ngờ lộ phiên đăng nhập)
    public void onRefreshTokenReuseDetected(Long accountId, Long sessionId) {
        if (accountId == null) return;
        String accountName = findAccountDisplayName(accountId);
        Map<String, Object> data = securityData("REFRESH_TOKEN_REUSE_DETECTED", "/notifications");
        data.put("ma_tai_khoan", accountId);
        data.put("ten_nguoi_dung", accountName);
        if (sessionId != null) data.put("ma_phien_dang_nhap", sessionId);

        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Cảnh báo bảo mật: Đã thu hồi toàn bộ phiên đăng nhập",
                "Hệ thống phát hiện dấu hiệu tái sử dụng refresh token bất thường và đã thu hồi toàn bộ phiên đăng nhập để bảo vệ tài khoản.",
                data,
                true
        );
        dispatch.notifyRoles(
                List.of("admin"),
                NotificationType.BAO_MAT,
                "Cảnh báo bảo mật: Nghi ngờ lộ phiên đăng nhập",
                "Tài khoản " + accountName + " vừa bị phát hiện tái sử dụng refresh token đã dùng và đã bị thu hồi toàn bộ phiên.",
                data,
                true
        );
    }

    // 4.7.10: Phiên đăng nhập bị thu hồi từ xa
    public void onSessionRevoked(Long accountId, Long sessionId, String reason) {
        if (accountId == null) return;
        Map<String, Object> data = securityData("SESSION_REVOKED", "/notifications");
        if (sessionId != null) data.put("ma_phien_dang_nhap", sessionId);
        String reasonLabel = formatSessionRevokeReason(reason);
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Phiên đăng nhập đã bị thu hồi",
                "Một phiên đăng nhập của bạn đã bị thu hồi từ xa" + (reasonLabel != null ? " (" + reasonLabel + ")" : "") + ".",
                data,
                true
        );
    }

    // 4.7.11: Tài khoản bị khóa hoặc được mở khóa hoạt động
    public void onAccountActiveStatusChanged(Long accountId, boolean active) {
        if (accountId == null) return;
        String accountName = findAccountDisplayName(accountId);
        String adminName = findCurrentActorPersonName();
        String byAdmin = adminName != null ? ("quản trị viên " + adminName) : "quản trị viên";
        Map<String, Object> data = securityData(active ? "ACCOUNT_UNLOCKED" : "ACCOUNT_LOCKED", "/users");
        data.put("ma_tai_khoan", accountId);
        data.put("ten_nguoi_dung", accountName);
        if (adminName != null) data.put("ten_nguoi_thuc_hien", adminName);
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                active ? "Tài khoản đã được mở khóa" : "Tài khoản đã bị khóa hoạt động",
                active
                        ? "Tài khoản của bạn đã được " + byAdmin + " mở khóa và có thể đăng nhập trở lại."
                        : "Tài khoản của bạn đã bị " + byAdmin + " khóa hoạt động.",
                data,
                active
        );
        dispatch.notifyRoles(
                List.of("admin"),
                NotificationType.BAO_MAT,
                active ? "Xác nhận mở khóa tài khoản " + accountName : "Xác nhận khóa tài khoản " + accountName,
                (adminName != null ? "Quản trị viên " + adminName + ": t" : "T")
                        + "rạng thái hoạt động của tài khoản " + accountName + " đã chuyển sang "
                        + (active ? "Đang hoạt động" : "Đã khóa") + ".",
                data,
                false
        );
    }

    // 4.7.12: Quản trị viên thay đổi vai trò của tài khoản
    public void onAccountRoleChanged(Long accountId, String newRoleName) {
        if (accountId == null) return;
        String roleLabel = formatRoleName(newRoleName);
        String adminName = findCurrentActorPersonName();
        String adminPhrase = adminName != null ? ("Quản trị viên " + adminName) : "Quản trị viên";
        Map<String, Object> data = securityData("ACCOUNT_ROLE_CHANGED", "/notifications");
        if (roleLabel != null) data.put("ten_vai_tro", roleLabel);
        if (adminName != null) data.put("ten_nguoi_thuc_hien", adminName);
        dispatch.notifyAccount(
                accountId,
                NotificationType.BAO_MAT,
                "Vai trò tài khoản đã được thay đổi",
                adminPhrase + " đã cập nhật vai trò của bạn" + (roleLabel != null ? " sang: " + roleLabel : "") + ".",
                data,
                true
        );
    }

    // 4.7.13: Quản trị viên thêm hoặc gỡ quyền hạn của vai trò
    public void onRolePermissionsChanged(Long roleId, String roleName, boolean added) {
        if (roleId == null) return;
        String roleLabel = formatRoleName(roleName);
        String adminName = findCurrentActorPersonName();
        String byAdmin = adminName != null ? ("quản trị viên " + adminName) : "quản trị viên";
        Map<String, Object> data = securityData(added ? "ROLE_PERMISSIONS_ADDED" : "ROLE_PERMISSIONS_REMOVED", "/roles");
        data.put("ma_vai_tro", roleId);
        if (roleLabel != null) data.put("ten_vai_tro", roleLabel);
        if (adminName != null) data.put("ten_nguoi_thuc_hien", adminName);
        String actionText = added ? "bổ sung quyền hạn" : "gỡ quyền hạn";

        dispatch.notifyRoles(
                List.of("admin"),
                NotificationType.BAO_MAT,
                "Cập nhật quyền hạn vai trò " + safeName(roleLabel),
                "Vai trò " + safeName(roleLabel) + " vừa được " + byAdmin + " " + actionText + ".",
                data,
                false
        );

        try {
            List<Long> affectedAccountIds = jdbcTemplate.queryForList("""
                    SELECT ma_tai_khoan FROM public.taikhoan
                    WHERE ma_vai_tro = ? AND trang_thai_hoat_dong = TRUE
                    """, Long.class, roleId);
            for (Long accountId : affectedAccountIds) {
                dispatch.notifyAccount(
                        accountId,
                        NotificationType.BAO_MAT,
                        "Quyền truy cập của bạn đã thay đổi",
                        "Vai trò " + safeName(roleLabel) + " của bạn vừa được " + byAdmin + " " + actionText + ".",
                        data,
                        true
                );
            }
        } catch (Exception ex) {
            log.debug("Không truy vấn được tài khoản thuộc vai trò {}: {}", roleId, ex.getMessage());
        }
    }

    // 4.7.14: Quản trị viên phân công hoặc điều chuyển chi nhánh, khoa phòng, phòng khám
    public void onStaffAssigned(Long staffPersonId, String branchName, String departmentName, String roomName) {
        if (staffPersonId == null) return;
        String adminName = findCurrentActorPersonName();
        String staffName = findPersonName(staffPersonId, null);
        StringBuilder details = new StringBuilder(
                adminName != null ? ("Bạn vừa được " + adminName + " phân công công tác") : "Bạn vừa được phân công công tác");
        if (branchName != null) details.append(" tại ").append(branchName);
        if (departmentName != null) details.append(", ").append(departmentName);
        if (roomName != null) details.append(", ").append(roomName);
        details.append(".");
        Map<String, Object> data = securityData("STAFF_ASSIGNED", "/dashboard");
        if (staffName != null) data.put("ten_nguoi_dung", staffName);
        if (adminName != null) data.put("ten_nguoi_thuc_hien", adminName);
        if (branchName != null) data.put("ten_chi_nhanh", branchName);
        if (departmentName != null) data.put("ten_khoa_phong", departmentName);
        if (roomName != null) data.put("ten_phong_kham", roomName);
        dispatch.notifyPerson(
                staffPersonId,
                NotificationType.BAO_MAT,
                "Cập nhật phân công công tác",
                details.toString(),
                data,
                true
        );
    }

    // 4.7.15: Cập nhật thông tin hồ sơ cá nhân / thông tin BHYT
    public void onPatientProfileUpdated(Long patientId, boolean insuranceUpdated) {
        if (patientId == null) return;
        dispatch.notifyPerson(
                patientId,
                NotificationType.BAO_MAT,
                insuranceUpdated ? "Đã cập nhật hồ sơ & thông tin BHYT" : "Đã cập nhật hồ sơ cá nhân",
                "Thông tin hồ sơ cá nhân của bạn đã được cập nhật thành công.",
                securityData("PROFILE_UPDATED", "/account/profile"),
                true
        );
    }

    // 4.7.16 (kèm tiếp nhận): Kiểm tra thẻ BHYT sắp hết hạn / hết hạn khi tạo hoặc tiếp nhận hồ sơ
    public void checkAndNotifyInsuranceForReception(Long patientId, Long recordId) {
        if (patientId == null) return;
        try {
            List<LocalDate> dates = jdbcTemplate.query(
                    "SELECT bhyt_gia_tri_den FROM public.benhnhan WHERE ma_benh_nhan = ? AND bhyt_gia_tri_den IS NOT NULL",
                    (rs, rowNum) -> rs.getObject(1, LocalDate.class),
                    patientId
            );
            if (dates.isEmpty() || dates.getFirst() == null) return;
            LocalDate expireDate = dates.getFirst();
            LocalDate today = LocalDate.now();
            if (!expireDate.isAfter(today.plusDays(30))) {
                boolean expired = expireDate.isBefore(today);
                String patientName = findPersonName(patientId, "Bệnh nhân");
                Map<String, Object> data = recordData(recordId, expired ? "BHYT_EXPIRED" : "BHYT_EXPIRING", "/medical-records/" + recordId);
                data.put("ma_benh_nhan", patientId);
                data.put("ten_benh_nhan", patientName);
                data.put("bhyt_gia_tri_den", expireDate.toString());
                dispatch.notifyRoles(
                        List.of("receptionist"),
                        NotificationType.BAO_MAT,
                        expired ? "Thẻ BHYT bệnh nhân đã hết hạn" : "Thẻ BHYT bệnh nhân sắp hết hạn",
                        "Bệnh nhân " + patientName + " có thẻ BHYT giá trị đến ngày " + formatDate(expireDate) + ".",
                        data,
                        true
                );
            }
        } catch (Exception ex) {
            log.debug("Không kiểm tra được BHYT của bệnh nhân {}: {}", patientId, ex.getMessage());
        }
    }

    // 4.7.17: Quản trị viên xóa tài khoản người dùng
    public void onAdminDeletedUser(Long deletedAccountId, String displayNameOrUsername) {
        String adminName = findCurrentActorPersonName();
        Map<String, Object> data = securityData("ADMIN_DELETED_USER", "/users");
        if (deletedAccountId != null) data.put("deleted_account_id", deletedAccountId);
        if (displayNameOrUsername != null) data.put("ten_nguoi_dung", displayNameOrUsername);
        if (adminName != null) data.put("ten_nguoi_thuc_hien", adminName);
        dispatch.notifyRoles(
                List.of("admin"),
                NotificationType.BAO_MAT,
                "Nhật ký quản trị: Đã xóa tài khoản " + safeName(displayNameOrUsername),
                "Tài khoản " + safeName(displayNameOrUsername) + " đã được "
                        + (adminName != null ? adminName + " " : "") + "xóa khỏi hệ thống.",
                data,
                false
        );
    }

    // ==================== 4.8 Mẫu phiếu khám & Cơ sở vật chất ====================

    // 4.8.1: Phát hành phiên bản mẫu phiếu khám mới
    public void onTemplatePublished(Long templateId, String templateName, String templateType, Integer version, boolean isPublic, Long authorId) {
        if (templateId == null) return;
        String resolvedName = findTemplateName(templateId, templateName);
        String typeLabel = formatTemplateType(templateType);
        String authorName = firstNonBlank(findPersonName(authorId, null), findCurrentActorPersonName());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ma_mau", templateId);
        data.put("ten_mau", resolvedName);
        if (authorName != null) data.put("ten_nguoi_thuc_hien", authorName);
        data.put("event_key", "TEMPLATE_PUBLISHED");
        data.put("url", "/templates/" + templateId);

        String verText = " (phiên bản " + (version == null ? 1 : version) + ")";
        String bodyForStaff = "Mẫu " + typeLabel + " \"" + resolvedName + "\"" + verText
                + (authorName != null ? " đã được " + authorName + " phát hành." : " đã được phát hành.");
        String bodyForAuthor = "Mẫu " + typeLabel + " \"" + resolvedName + "\"" + verText + " của bạn đã được phát hành.";
        if (isPublic) {
            dispatch.notifyRoles(
                    List.of("doctor", "admin"),
                    NotificationType.MAU_PHIEU_KHAM,
                    "Phát hành mẫu phiếu khám mới",
                    bodyForStaff,
                    data,
                    true
            );
        } else {
            dispatch.notifyRoles(List.of("admin"), NotificationType.MAU_PHIEU_KHAM, "Phát hành mẫu phiếu khám mới", bodyForStaff, data, false);
            if (authorId != null) {
                dispatch.notifyPerson(authorId, NotificationType.MAU_PHIEU_KHAM, "Đã phát hành mẫu phiếu của bạn", bodyForAuthor, data, true);
            }
        }
    }

    // 4.8.2: Ngừng sử dụng một mẫu phiếu khám đang dùng
    public void onTemplateDeactivated(Long templateId, String templateName, boolean isPublic, Long authorId) {
        if (templateId == null) return;
        String resolvedName = findTemplateName(templateId, templateName);
        String actorName = firstNonBlank(findCurrentActorPersonName(), findPersonName(authorId, null));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ma_mau", templateId);
        data.put("ten_mau", resolvedName);
        if (actorName != null) data.put("ten_nguoi_thuc_hien", actorName);
        data.put("event_key", "TEMPLATE_DEACTIVATED");
        data.put("url", "/templates/" + templateId);
        String body = "Mẫu phiếu \"" + resolvedName + "\""
                + (actorName != null ? " đã được " + actorName + " chuyển sang trạng thái ngừng sử dụng."
                : " đã chuyển sang trạng thái ngừng sử dụng.");

        dispatch.notifyRoles(List.of("admin"), NotificationType.MAU_PHIEU_KHAM, "Ngừng sử dụng mẫu phiếu khám", body, data, true);
        if (isPublic) {
            dispatch.notifyRoles(List.of("doctor"), NotificationType.MAU_PHIEU_KHAM, "Mẫu phiếu khám đã ngừng sử dụng", body, data, true);
        } else {
            Set<Long> doctorIds = new LinkedHashSet<>();
            if (authorId != null) doctorIds.add(authorId);
            doctorIds.addAll(findDoctorsUsingTemplate(templateId));
            dispatch.notifyPersons(doctorIds, NotificationType.MAU_PHIEU_KHAM, "Mẫu phiếu khám đã ngừng sử dụng", body, data, true);
        }
    }

    // 4.8.3: Chi nhánh thay đổi thông tin quan trọng hoặc ngừng hoạt động
    public void onBranchChanged(Long branchId, String branchName, boolean deleted) {
        if (branchId == null) return;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ma_chi_nhanh", branchId);
        if (branchName != null) data.put("ten_chi_nhanh", branchName);
        data.put("event_key", deleted ? "BRANCH_DELETED" : "BRANCH_UPDATED");
        data.put("url", "/branches");
        String title = deleted ? "Chi nhánh ngừng hoạt động" : "Cập nhật thông tin chi nhánh";
        String body = "Chi nhánh " + safeName(branchName) + (deleted ? " đã ngừng hoạt động." : " vừa cập nhật thông tin quan trọng.");

        dispatch.notifyRoles(List.of("admin"), NotificationType.CO_SO_VAT_CHAT, title, body, data, false);
        dispatch.notifyStaffByScope(branchId, null, null, List.of("doctor", "receptionist"),
                NotificationType.CO_SO_VAT_CHAT, title, body, data, true);

        Set<Long> patients = findPatientsWithUpcomingFollowUpsAtBranch(branchId);
        if (!patients.isEmpty()) {
            Map<String, Object> patientData = new LinkedHashMap<>(data);
            patientData.put("url", "/my-medical-record");
            dispatch.notifyPersons(patients, NotificationType.CO_SO_VAT_CHAT, title,
                    "Chi nhánh " + safeName(branchName) + " nơi bạn có lịch tái khám vừa có thay đổi thông tin.",
                    patientData, true);
        }
    }

    // 4.8.4: Khoa phòng bị chỉnh sửa hoặc xóa (khiến phòng khám trực thuộc chuyển về chưa gán khoa)
    public void onDepartmentChanged(Long departmentId, String departmentName, boolean deleted, Set<Long> affectedStaffIds) {
        if (departmentId == null) return;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ma_khoa_phong", departmentId);
        if (departmentName != null) data.put("ten_khoa_phong", departmentName);
        data.put("event_key", deleted ? "DEPARTMENT_DELETED" : "DEPARTMENT_UPDATED");
        data.put("url", "/departments");
        String title = deleted ? "Khoa phòng đã bị xóa" : "Cập nhật thông tin khoa phòng";
        String body = deleted
                ? "Khoa phòng " + safeName(departmentName) + " đã bị xóa; các phòng khám trực thuộc được chuyển về chưa gán khoa."
                : "Thông tin khoa phòng " + safeName(departmentName) + " vừa được cập nhật.";

        dispatch.notifyRoles(List.of("admin"), NotificationType.CO_SO_VAT_CHAT, title, body, data, false);
        if (affectedStaffIds != null && !affectedStaffIds.isEmpty()) {
            dispatch.notifyPersons(affectedStaffIds, NotificationType.CO_SO_VAT_CHAT, title, body, data, true);
        } else {
            dispatch.notifyStaffByScope(null, departmentId, null, List.of("doctor", "receptionist"),
                    NotificationType.CO_SO_VAT_CHAT, title, body, data, true);
        }
    }

    // 4.8.5: Phòng khám bị thay đổi thông tin hoặc ngừng hoạt động
    public void onRoomChanged(Long roomId, String roomName, boolean deleted, Set<Long> affectedStaffIds, Set<Long> affectedPatientIds) {
        if (roomId == null) return;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ma_phong_kham", roomId);
        if (roomName != null) data.put("ten_phong_kham", roomName);
        data.put("event_key", deleted ? "ROOM_DELETED" : "ROOM_UPDATED");
        data.put("url", "/rooms");
        String title = deleted ? "Phòng khám ngừng hoạt động" : "Cập nhật thông tin phòng khám";
        String body = "Phòng khám " + safeName(roomName) + (deleted ? " đã ngừng hoạt động." : " vừa cập nhật thông tin.");

        if (affectedStaffIds != null && !affectedStaffIds.isEmpty()) {
            dispatch.notifyPersons(affectedStaffIds, NotificationType.CO_SO_VAT_CHAT, title, body, data, true);
        } else {
            dispatch.notifyStaffByScope(null, null, roomId, List.of("doctor", "receptionist"),
                    NotificationType.CO_SO_VAT_CHAT, title, body, data, true);
        }

        if (affectedPatientIds != null && !affectedPatientIds.isEmpty()) {
            Map<String, Object> patientData = new LinkedHashMap<>(data);
            patientData.put("url", "/my-medical-record");
            dispatch.notifyPersons(affectedPatientIds, NotificationType.CO_SO_VAT_CHAT, title,
                    "Phòng khám " + safeName(roomName) + " nơi bạn có hẹn khám vừa có thay đổi.",
                    patientData, true);
        }
    }

    // ==================== 4.9 Hệ thống & Thiết bị nhận thông báo ====================

    // 4.9.1 & 4.9.2: Đăng ký thiết bị nhận thông báo đẩy thành công / chuyển tài khoản trên cùng thiết bị
    public void onDeviceTokenRegistered(Long accountId, Long deviceId, boolean transferredFromOtherAccount) {
        if (accountId == null) return;
        Map<String, Object> data = new LinkedHashMap<>();
        if (deviceId != null) data.put("ma_thiet_bi", deviceId);
        data.put("event_key", transferredFromOtherAccount ? "DEVICE_TOKEN_TRANSFERRED" : "DEVICE_TOKEN_REGISTERED");
        data.put("url", "/notifications");

        String title = transferredFromOtherAccount
                ? "Đã chuyển quyền nhận thông báo sang tài khoản này"
                : "Đã bật thông báo đẩy trên thiết bị";
        String body = transferredFromOtherAccount
                ? "Thiết bị này vừa được liên kết lại để nhận thông báo đẩy cho tài khoản hiện tại."
                : "Thiết bị của bạn đã đăng ký nhận thông báo đẩy từ DrMayDay thành công.";

        dispatch.notifyAccount(accountId, NotificationType.HE_THONG, title, body, data, true);
    }

    // 4.9.3: Token thiết bị hết hiệu lực hoặc bị gỡ khi người dùng tắt thông báo / đăng xuất
    public void onDeviceTokenRemoved(Long accountId, String reason) {
        if (accountId == null) return;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("event_key", "DEVICE_TOKEN_REMOVED");
        if (reason != null) data.put("reason", reason);
        data.put("url", "/notifications");

        String detail = switch (reason == null ? "" : reason) {
            case "DANG_XUAT" -> "Đã gỡ thiết bị nhận thông báo đẩy khi đăng xuất.";
            case "TOKEN_HET_HIEU_LUC" -> "Token thông báo đẩy của thiết bị đã hết hiệu lực và được gỡ tự động.";
            default -> "Bạn đã tắt thông báo đẩy trên thiết bị hiện tại.";
        };
        dispatch.notifyAccount(
                accountId,
                NotificationType.HE_THONG,
                "Đã tắt thông báo đẩy trên thiết bị",
                detail,
                data,
                false
        );
    }

    // ==================== Lookup & Formatting Helpers ====================

    public String findPersonName(Long personId, String fallback) {
        if (personId == null) return fallback;
        try {
            List<String> names = jdbcTemplate.queryForList(
                    "SELECT ho_ten FROM public.nguoi WHERE ma_nguoi = ?", String.class, personId);
            if (!names.isEmpty() && names.getFirst() != null && !names.getFirst().isBlank()) {
                return names.getFirst().strip();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    public String findPersonPhone(Long personId) {
        if (personId == null) return null;
        try {
            List<String> phones = jdbcTemplate.queryForList(
                    "SELECT so_dien_thoai FROM public.nguoi WHERE ma_nguoi = ?", String.class, personId);
            if (!phones.isEmpty() && phones.getFirst() != null && !phones.getFirst().isBlank()) {
                return phones.getFirst().strip();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public String findPatientNameByRecordOrId(Long recordId, Long patientId) {
        if (patientId != null) {
            String name = findPersonName(patientId, null);
            if (name != null) return name;
        }
        if (recordId != null) {
            try {
                List<String> names = jdbcTemplate.queryForList("""
                        SELECT n.ho_ten
                        FROM public.hosobenhan h
                        JOIN public.nguoi n ON n.ma_nguoi = h.ma_benh_nhan
                        WHERE h.ma_ho_so = ?
                        """, String.class, recordId);
                if (!names.isEmpty() && names.getFirst() != null && !names.getFirst().isBlank()) {
                    return names.getFirst().strip();
                }
            } catch (Exception ignored) {
            }
        }
        return "bệnh nhân";
    }

    public String findAccountDisplayName(Long accountId) {
        if (accountId == null) return "người dùng";
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                    SELECT n.ho_ten, t.ten_dang_nhap
                    FROM public.taikhoan t
                    LEFT JOIN public.nguoi n ON n.ma_nguoi = t.ma_nguoi
                    WHERE t.ma_tai_khoan = ?
                    """, accountId);
            if (!rows.isEmpty()) {
                Object name = rows.getFirst().get("ho_ten");
                Object username = rows.getFirst().get("ten_dang_nhap");
                if (name != null && !String.valueOf(name).isBlank()) {
                    return username != null && !String.valueOf(username).isBlank()
                            ? String.valueOf(name).strip() + " (" + String.valueOf(username).strip() + ")"
                            : String.valueOf(name).strip();
                }
                if (username != null && !String.valueOf(username).isBlank()) {
                    return String.valueOf(username).strip();
                }
            }
        } catch (Exception ignored) {
        }
        return "người dùng";
    }

    public String findPrescriptionMedicinesSummary(Long prescriptionId) {
        if (prescriptionId == null) return null;
        try {
            List<String> names = jdbcTemplate.queryForList("""
                    SELECT t.ten_thuoc
                    FROM public.chitietdonthuoc c
                    JOIN public.thuoc t ON t.ma_thuoc = c.ma_thuoc
                    WHERE c.ma_don_thuoc = ?
                    ORDER BY c.ma_chi_tiet_don_thuoc
                    """, String.class, prescriptionId);
            return joinSummary(names, 3);
        } catch (Exception ignored) {
            return null;
        }
    }

    public String findLabTestsSummary(Long labRequestId) {
        if (labRequestId == null) return null;
        try {
            List<String> names = jdbcTemplate.queryForList("""
                    SELECT ten_xet_nghiem
                    FROM public.chitietphieuxetnghiem
                    WHERE ma_phieu_xet_nghiem = ?
                    ORDER BY ma_chi_tiet_xn
                    """, String.class, labRequestId);
            return joinSummary(names, 3);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String findDoctorNameByPrescription(Long prescriptionId) {
        if (prescriptionId == null) return null;
        try {
            List<String> names = jdbcTemplate.queryForList("""
                    SELECT n.ho_ten
                    FROM public.donthuoc d
                    JOIN public.nguoi n ON n.ma_nguoi = d.ma_bac_si
                    WHERE d.ma_don_thuoc = ?
                    """, String.class, prescriptionId);
            return names.isEmpty() ? null : names.getFirst();
        } catch (Exception ignored) {
            return null;
        }
    }

    private String findDoctorNameByLabRequest(Long labRequestId) {
        if (labRequestId == null) return null;
        try {
            List<String> names = jdbcTemplate.queryForList("""
                    SELECT n.ho_ten
                    FROM public.phieuyeucauxetnghiem p
                    JOIN public.nguoi n ON n.ma_nguoi = p.ma_bac_si
                    WHERE p.ma_phieu_xet_nghiem = ?
                    """, String.class, labRequestId);
            return names.isEmpty() ? null : names.getFirst();
        } catch (Exception ignored) {
            return null;
        }
    }

    private String findCurrentActorPersonName() {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth == null || !auth.isAuthenticated() || auth.getName() == null) {
                return null;
            }
            Long actorId = Long.parseLong(auth.getName().strip());
            return findPersonName(actorId, null);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String findPatientNameOrNull(Long recordId, Long patientId) {
        if (patientId != null) {
            String name = findPersonName(patientId, null);
            if (name != null && !name.isBlank()) return name;
        }
        if (recordId != null) {
            try {
                List<String> names = jdbcTemplate.queryForList("""
                        SELECT n.ho_ten
                        FROM public.hosobenhan h
                        JOIN public.nguoi n ON n.ma_nguoi = h.ma_benh_nhan
                        WHERE h.ma_ho_so = ?
                        """, String.class, recordId);
                if (!names.isEmpty() && names.getFirst() != null && !names.getFirst().isBlank()) {
                    return names.getFirst().strip();
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private String formatPatientPhrase(String patientName) {
        return (patientName != null && !patientName.isBlank()) ? ("Bệnh nhân " + patientName.strip()) : "Bệnh nhân";
    }

    private String firstNonBlank(String... values) {
        if (values == null) return null;
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.strip();
        }
        return null;
    }

    private String lowercaseFirst(String text) {
        if (text == null || text.isEmpty()) return text;
        return Character.toLowerCase(text.charAt(0)) + text.substring(1);
    }

    private String findLesionEpisodeName(Long episodeId) {
        if (episodeId == null) return null;
        try {
            List<String> names = jdbcTemplate.queryForList(
                    "SELECT ten_dot_ton_thuong_da FROM public.dottonthuongda WHERE ma_dot_ton_thuong_da = ?",
                    String.class, episodeId);
            return names.isEmpty() ? null : names.getFirst();
        } catch (Exception ignored) {
            return null;
        }
    }

    private String findQuestionTextByAnswerId(Long answerId) {
        if (answerId == null) return null;
        try {
            List<String> names = jdbcTemplate.queryForList("""
                    SELECT q.noi_dung
                    FROM public.cautraloi c
                    JOIN public.cauhoi q ON q.ma_cau_hoi = c.ma_cau_hoi
                    WHERE c.ma_cau_tra_loi = ?
                    """, String.class, answerId);
            return names.isEmpty() ? null : names.getFirst();
        } catch (Exception ignored) {
            return null;
        }
    }

    private String findRoomNameForSession(Long sessionId) {
        if (sessionId == null) return null;
        try {
            List<String> names = jdbcTemplate.queryForList("""
                    SELECT r.ten_phong_kham
                    FROM public.phienkham p
                    JOIN public.phongkham r ON r.ma_phong_kham = p.ma_phong_kham
                    WHERE p.ma_phien_kham = ?
                    """, String.class, sessionId);
            return names.isEmpty() ? null : names.getFirst();
        } catch (Exception ignored) {
            return null;
        }
    }

    private String findVisitDateForSession(Long sessionId) {
        if (sessionId == null) return null;
        try {
            List<LocalDate> dates = jdbcTemplate.query(
                    "SELECT ngay_kham FROM public.phienkham WHERE ma_phien_kham = ?",
                    (rs, idx) -> rs.getObject(1, LocalDate.class),
                    sessionId);
            return dates.isEmpty() || dates.getFirst() == null ? null : formatDate(dates.getFirst());
        } catch (Exception ignored) {
            return null;
        }
    }

    private String findTemplateName(Long templateId, String fallback) {
        if (templateId != null) {
            try {
                List<String> names = jdbcTemplate.queryForList(
                        "SELECT ten_mau FROM public.maubieu WHERE ma_mau = ?", String.class, templateId);
                if (!names.isEmpty() && names.getFirst() != null && !names.getFirst().isBlank()) {
                    return names.getFirst().strip();
                }
            } catch (Exception ignored) {
            }
        }
        return safeName(fallback);
    }

    public String formatRecordType(String type) {
        if (type == null) return "Hồ sơ bệnh án";
        return switch (type.trim().toUpperCase(Locale.ROOT)) {
            case "CAP" -> "Mề đay cấp tính";
            case "MAN" -> "Mề đay mạn tính";
            case "TUY_CHINH" -> "Bệnh án tùy chỉnh";
            default -> type.trim();
        };
    }

    public String formatTemplateType(String type) {
        if (type == null) return "phiếu khám";
        return switch (type.trim().toUpperCase(Locale.ROOT)) {
            case "PHAN_LOAI" -> "phiếu phân loại";
            case "TU_KHAI_TRUOC_KHAM" -> "phiếu tự khai trước khám";
            case "BENH_AN" -> "phiếu bệnh án";
            default -> "phiếu khám";
        };
    }

    public String formatRoleName(String role) {
        if (role == null || role.isBlank()) return null;
        return switch (role.trim().toLowerCase(Locale.ROOT)) {
            case "patient", "benh_nhan" -> "Bệnh nhân";
            case "doctor", "bac_si" -> "Bác sĩ";
            case "receptionist", "le_tan" -> "Lễ tân";
            case "admin", "quan_tri_vien" -> "Quản trị viên";
            default -> role.trim();
        };
    }

    public String formatDate(LocalDate date) {
        return date == null ? "" : DATE_VN.format(date);
    }

    private String formatSessionRevokeReason(String reason) {
        if (reason == null || reason.isBlank()) return null;
        return switch (reason.trim().toUpperCase(Locale.ROOT)) {
            case "BAO_MAT_THIET_BI" -> "báo mất thiết bị";
            case "QUAN_TRI_THU_HOI" -> "quản trị viên thu hồi";
            case "TAI_SU_DUNG_REFRESH_TOKEN" -> "nghi ngờ lộ phiên đăng nhập";
            case "DANG_XUAT" -> "đăng xuất";
            default -> reason.trim();
        };
    }

    private String joinSummary(List<String> items, int maxItems) {
        if (items == null || items.isEmpty()) return null;
        List<String> clean = items.stream().filter(s -> s != null && !s.isBlank()).map(String::strip).distinct().toList();
        if (clean.isEmpty()) return null;
        if (clean.size() <= maxItems) {
            return String.join(", ", clean);
        }
        return String.join(", ", clean.subList(0, maxItems)) + " và " + (clean.size() - maxItems) + " mục khác";
    }

    public Set<Long> findDoctorsForRecord(Long recordId) {
        Set<Long> doctors = new LinkedHashSet<>();
        if (recordId == null) return doctors;
        try {
            doctors.addAll(jdbcTemplate.queryForList("""
                    SELECT DISTINCT ma_bac_si FROM public.phienkham
                    WHERE ma_ho_so = ? AND ma_bac_si IS NOT NULL
                    """, Long.class, recordId));
        } catch (Exception ex) {
            log.debug("Không truy vấn được bác sĩ cho recordId={}: {}", recordId, ex.getMessage());
        }
        return doctors;
    }

    public Long findLatestDoctorForRecord(Long recordId) {
        if (recordId == null) return null;
        try {
            List<Long> docs = jdbcTemplate.queryForList("""
                    SELECT ma_bac_si FROM public.phienkham
                    WHERE ma_ho_so = ? AND ma_bac_si IS NOT NULL
                    ORDER BY lan_kham_thu DESC, ma_phien_kham DESC
                    LIMIT 1
                    """, Long.class, recordId);
            return docs.isEmpty() ? null : docs.getFirst();
        } catch (Exception ex) {
            return null;
        }
    }

    public Optional<Long> findDoctorForSession(Long sessionId) {
        if (sessionId == null) return Optional.empty();
        try {
            List<Long> docs = jdbcTemplate.queryForList("""
                    SELECT ma_bac_si FROM public.phienkham
                    WHERE ma_phien_kham = ? AND ma_bac_si IS NOT NULL
                    """, Long.class, sessionId);
            return docs.isEmpty() ? Optional.empty() : Optional.of(docs.getFirst());
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    public Set<Long> findDoctorsForActiveChronicRecords(Long patientId) {
        Set<Long> doctors = new LinkedHashSet<>();
        if (patientId == null) return doctors;
        try {
            doctors.addAll(jdbcTemplate.queryForList("""
                    SELECT DISTINCT p.ma_bac_si
                    FROM public.phienkham p
                    JOIN public.hosobenhan h ON h.ma_ho_so = p.ma_ho_so
                    WHERE h.ma_benh_nhan = ?
                      AND h.loai_benh_an = 'MAN'
                      AND h.trang_thai = 'in_progress'
                      AND p.ma_bac_si IS NOT NULL
                    """, Long.class, patientId));
        } catch (Exception ex) {
            log.debug("Không truy vấn được bác sĩ bệnh án mạn cho patientId={}: {}", patientId, ex.getMessage());
        }
        return doctors;
    }

    public Set<Long> findStaffIdsByDepartment(Long departmentId) {
        Set<Long> ids = new LinkedHashSet<>();
        if (departmentId == null) return ids;
        try {
            ids.addAll(jdbcTemplate.queryForList("""
                    SELECT DISTINCT n.ma_nhan_vien
                    FROM public.nhanvien n
                    LEFT JOIN public.phongkham r ON r.ma_phong_kham = n.ma_phong_kham
                    WHERE n.ma_khoa_phong = ? OR r.ma_khoa_phong = ?
                    """, Long.class, departmentId, departmentId));
        } catch (Exception ex) {
            log.debug("Không truy vấn được nhân viên thuộc khoa {}: {}", departmentId, ex.getMessage());
        }
        return ids;
    }

    public Set<Long> findStaffIdsByRoom(Long roomId) {
        Set<Long> ids = new LinkedHashSet<>();
        if (roomId == null) return ids;
        try {
            ids.addAll(jdbcTemplate.queryForList("""
                    SELECT DISTINCT ma_nhan_vien FROM public.nhanvien WHERE ma_phong_kham = ?
                    """, Long.class, roomId));
        } catch (Exception ex) {
            log.debug("Không truy vấn được nhân viên thuộc phòng {}: {}", roomId, ex.getMessage());
        }
        return ids;
    }

    public Set<Long> findPatientsWithUpcomingFollowUpsAtBranch(Long branchId) {
        Set<Long> ids = new LinkedHashSet<>();
        if (branchId == null) return ids;
        try {
            ids.addAll(jdbcTemplate.queryForList("""
                    SELECT DISTINCT h.ma_benh_nhan
                    FROM public.phienkham p
                    JOIN public.hosobenhan h ON h.ma_ho_so = p.ma_ho_so
                    JOIN public.phongkham r ON r.ma_phong_kham = p.ma_phong_kham
                    JOIN public.khoaphong k ON k.ma_khoa_phong = r.ma_khoa_phong
                    WHERE k.ma_chi_nhanh = ?
                      AND p.ngay_hen_tai_kham >= CURRENT_DATE
                      AND h.trang_thai <> 'cancelled'
                    """, Long.class, branchId));
        } catch (Exception ex) {
            log.debug("Không truy vấn được bệnh nhân tái khám tại chi nhánh {}: {}", branchId, ex.getMessage());
        }
        return ids;
    }

    public Set<Long> findPatientsWithUpcomingFollowUpsAtRoom(Long roomId) {
        Set<Long> ids = new LinkedHashSet<>();
        if (roomId == null) return ids;
        try {
            ids.addAll(jdbcTemplate.queryForList("""
                    SELECT DISTINCT h.ma_benh_nhan
                    FROM public.phienkham p
                    JOIN public.hosobenhan h ON h.ma_ho_so = p.ma_ho_so
                    WHERE p.ma_phong_kham = ?
                      AND p.ngay_hen_tai_kham >= CURRENT_DATE
                      AND h.trang_thai <> 'cancelled'
                    """, Long.class, roomId));
        } catch (Exception ex) {
            log.debug("Không truy vấn được bệnh nhân tái khám tại phòng {}: {}", roomId, ex.getMessage());
        }
        return ids;
    }

    private Set<Long> findDoctorsUsingTemplate(Long templateId) {
        Set<Long> ids = new LinkedHashSet<>();
        try {
            ids.addAll(jdbcTemplate.queryForList("""
                    SELECT DISTINCT p.ma_bac_si
                    FROM public.phienkham p
                    WHERE p.ma_mau = ? AND p.ma_bac_si IS NOT NULL
                    """, Long.class, templateId));
        } catch (Exception ex) {
            log.debug("Không truy vấn được bác sĩ dùng mẫu {}: {}", templateId, ex.getMessage());
        }
        return ids;
    }

    private Map<String, Object> recordData(Long recordId, String eventKey, String url) {
        Map<String, Object> data = new LinkedHashMap<>();
        if (recordId != null) {
            data.put("ma_ho_so", recordId);
        }
        data.put("event_key", eventKey);
        if (url != null) {
            data.put("url", url);
        }
        return data;
    }

    private Map<String, Object> securityData(String eventKey, String url) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("event_key", eventKey);
        if (url != null) {
            data.put("url", url);
        }
        return data;
    }

    private String safeName(String value) {
        return (value == null || value.isBlank()) ? "hệ thống" : value.strip();
    }

    private String maskDestination(String dest) {
        if (dest == null || dest.isBlank()) return "***";
        String trimmed = dest.strip();
        if (trimmed.length() <= 4) return "****";
        return "*".repeat(trimmed.length() - 4) + trimmed.substring(trimmed.length() - 4);
    }

    private String summarizeUserAgent(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return "Thiết bị không xác định";
        String trimmed = userAgent.strip();
        return trimmed.length() > 60 ? trimmed.substring(0, 60) + "..." : trimmed;
    }

    private String truncate(String text, int maxLen) {
        if (text == null) return "";
        String trimmed = text.strip();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen - 3) + "...";
    }
}
