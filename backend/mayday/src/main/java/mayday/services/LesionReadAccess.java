package mayday.services;

import lombok.RequiredArgsConstructor;
import mayday.dto.responses.ApiResponseEnum;
import mayday.entities.lesion.DotTonThuongDa;
import mayday.exceptions.api.ApiException;
import mayday.repositories.PhienKhamRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class LesionReadAccess {
    private final PhienKhamRepository sessionRepository;

    void requireAssignedDoctor(Long recordId, Authentication authentication) {
        if (recordId == null || !hasRole(authentication, "ROLE_doctor")
                || sessionRepository.findAssignedDoctorId(recordId)
                .filter(actorId(authentication)::equals).isEmpty()) {
            throw forbidden();
        }
    }

    void requireEpisode(DotTonThuongDa episode, Authentication authentication) {
        if (episode == null) {
            throw forbidden();
        }
        if (hasRole(authentication, "ROLE_patient") && episode.getBenhNhan() != null
                && actorId(authentication).equals(episode.getBenhNhan().getMaBenhNhan())) {
            return;
        }
        requireAssignedDoctor(episode.getBenhAnMayDayMan() == null
                ? null : episode.getBenhAnMayDayMan().getMaHoSo(), authentication);
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> role.equals(authority.getAuthority()));
    }

    private Long actorId(Authentication authentication) {
        try {
            return Long.valueOf(authentication.getName());
        } catch (NumberFormatException exception) {
            throw forbidden();
        }
    }

    private ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, ApiResponseEnum.UNAUTHORIZED,
                "Bạn không có quyền xem dữ liệu tổn thương của bệnh án này.");
    }
}
