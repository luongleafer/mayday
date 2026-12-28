package mayday.mappers;

import com.fasterxml.jackson.annotation.JsonProperty;
import mayday.entities.hosobenhan.*;
import mayday.entities.phienkham.*;
import mayday.entities.qa.Answer;
import mayday.entities.qa.Option;
import mayday.entities.qa.QuestionPrefix;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

public class AnswerListMapper {
    public static <T> List<Answer> toListOfAnswers(T record, String prefix) {
        var answers = new ArrayList<Answer>();
        ObjectMapper objectMapper = new ObjectMapper();
        var values = objectMapper.convertValue(record, new TypeReference<HashMap<String, Object>>() {
        });
        if (values == null || values.isEmpty()) return answers;
        values.forEach((key, value) ->
                       {
                           answers.add(new Answer(prefix + key, value == null ? null : String.valueOf(value)));
                       }
        );
        return answers;
    }

    public static <T> int updateFromAnswers(Class<T> type, T oldRecord, String prefix, List<Answer> answers) {
        if (oldRecord == null) {
            return 0;
        }
        HashMap<String, Object> map = new HashMap<>();
        answers.stream().filter(
                answer -> answer.getQuestionId().startsWith(prefix)
        ).forEach(
                answer -> map.put(
                        answer.getQuestionId().substring(prefix.length()),
                        answer.getAnswerValue() == null || String.valueOf(answer.getAnswerValue()).isBlank() ? null : answer.getAnswerValue()
                )
        );
        int updatedCount = 0;
        ObjectMapper objectMapper = new ObjectMapper();
        for (Field field : type.getDeclaredFields()) {
            var fieldJsonPropertyAnnotation = field.getAnnotation(JsonProperty.class);
            var fieldJsonProperty = fieldJsonPropertyAnnotation == null ? field.getName() : fieldJsonPropertyAnnotation.value();
            try {
                field.setAccessible(true);
                if (map.containsKey(fieldJsonProperty)) {
                    Object value = map.get(fieldJsonProperty);
                    field.set(oldRecord, objectMapper.convertValue(value, field.getType()));
                    updatedCount++;
                }
                field.setAccessible(false);
            } catch (IllegalAccessException | IllegalArgumentException e) {
                System.out.println("Invalid conversion " + e.getMessage());
            }
        }
        return updatedCount;
    }

    public static List<Answer> mapSessionAnswers(PhienKham session) {
        if ("CAP".equals(session.getLoaiBenhAn())) {
            return toListOfAnswers(Optional.ofNullable(session.getPhienKhamCap().getThongTinKhamCap())
                    .orElseGet(AcuteSessionInformation::new), QuestionPrefix.TRIEU_CHUNG_LAM_SANG.toString());
        }
        return toListOfAnswers(Optional.ofNullable(session.getPhienKhamMan().getThongTinKhamMan())
                .orElseGet(ChronicSessionInformation::new), QuestionPrefix.BENH_AN_MAN.toString());
    }

    public static List<Answer> map(PhienKham session) {
        HoSoBenhAn medicalRecord = session.getHoSoBenhAn();
        var answers = new ArrayList<Answer>();
        answers.addAll(toListOfAnswers(medicalRecord.getGenericRecordInformation(), QuestionPrefix.HANH_CHINH.toString()));
        answers.add(new Answer(QuestionPrefix.DAU_HIEU_SINH_TON.toString(), session.getBangDauHieuSinhTon()));
//        answers.add(new Answer(QuestionPrefix.HOAN_CANH_KHOI_PHAT.toString(),
//                               Optional.ofNullable(medicalRecord.getHoanCanhKhoiphatDiUng()).orElse(new HoanCanhKhoiphatDiUng())
//        ));
        if (medicalRecord.getLoaiBenhAn().equals("CAP")) {
            BenhAnMayDayCap acuteRecord = medicalRecord.getBenhAnMayDayCap();
            PhienKhamCap acuteSession = session.getPhienKhamCap();
            answers.addAll(toListOfAnswers(
                    Optional.ofNullable(acuteRecord.getAcuteRecordInformation()).orElse(new AcuteRecordInformation()),
                    QuestionPrefix.BENH_AN_CAP.toString()));
            answers.addAll(toListOfAnswers(
                    Optional.ofNullable(acuteRecord.getInfectionStatus()).orElse(new InfectionStatus()), QuestionPrefix.NHIEM_TRUNG.toString()));
            answers.addAll(toListOfAnswers(
                    Optional.ofNullable(acuteSession.getThongTinKhamCap()).orElse(new AcuteSessionInformation()), QuestionPrefix.TRIEU_CHUNG_LAM_SANG.toString()));
            answers.add(new Answer(QuestionPrefix.TON_THUONG_CAP_TINH.toString(),
                                   acuteSession.getTonThuongCapTinh()
            ));
        } else {
            BenhAnMayDayMan chronicRecord = medicalRecord.getBenhAnMayDayMan();
            PhienKhamMan chronicSession = session.getPhienKhamMan();
            answers.addAll(toListOfAnswers(
                    Optional.ofNullable(chronicRecord.getChronicRecordInformation()).orElse(new ChronicRecordInformation()),
                    QuestionPrefix.BENH_AN_MAN.toString()));
            answers.addAll(toListOfAnswers(
                    Optional.ofNullable(chronicRecord.getClinicHistoryDetail()).orElse(new ClinicHistoryDetail()), QuestionPrefix.BENH_SU.toString()));
            answers.addAll(toListOfAnswers(
                    Optional.ofNullable(chronicRecord.getPersonalMedicalHistory()).orElse(new PersonalMedicalHistory()), QuestionPrefix.TIEN_SU_BAN_THAN.toString()));
            answers.addAll(toListOfAnswers(
                    Optional.ofNullable(chronicSession.getThongTinKhamMan()).orElse(new ChronicSessionInformation()), QuestionPrefix.BENH_AN_MAN.toString()));
            answers.add(new Answer(QuestionPrefix.TON_THUONG_SAN_PHU.toString(), chronicSession.getTonThuongSanPhu()));
        }
        return answers;
    }
}
