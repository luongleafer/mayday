package mayday.services;

import jakarta.persistence.EntityManager;
import mayday.dto.responses.ApiResponseEnum;
import mayday.entities.hosobenhan.BenhAnMayDayMan;
import mayday.entities.hosobenhan.HoSoBenhAn;
import mayday.entities.lesion.AnhChupTonThuong;
import mayday.entities.lesion.DotTonThuongDa;
import mayday.entities.lesion.TepDinhKem;
import mayday.entities.lesion.ViTriTonThuong;
import mayday.entities.nguoi.BenhNhan;
import mayday.exceptions.api.ApiException;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.AnhChupTonThuongRepository;
import mayday.repositories.BenhNhanRepository;
import mayday.repositories.DotTonThuongDaRepository;
import mayday.repositories.HoSoBenhAnRepository;
import mayday.repositories.PhienKhamRepository;
import mayday.repositories.TepDinhKemRepository;
import mayday.repositories.ViTriTonThuongRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LesionReadAccessTests {

    private static final long PATIENT_ID = 100L;
    private static final long DOCTOR_ID = 300L;
    private static final long EPISODE_ID = 7L;
    private static final long LOCATION_ID = 8L;
    private static final long RECORD_ID = 50L;

    @Mock
    private DotTonThuongDaRepository dotTonThuongDaRepository;
    @Mock
    private ViTriTonThuongRepository viTriTonThuongRepository;
    @Mock
    private AnhChupTonThuongRepository anhChupTonThuongRepository;
    @Mock
    private TepDinhKemRepository tepDinhKemRepository;
    @Mock
    private BenhNhanRepository benhNhanRepository;
    @Mock
    private HoSoBenhAnRepository hoSoBenhAnRepository;
    @Mock
    private PhienKhamRepository phienKhamRepository;
    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private LesionEpisodeService episodeService;
    @InjectMocks
    private LesionLocationService locationService;
    @InjectMocks
    private LesionPhotoService photoService;

    private DotTonThuongDa episode;
    private ViTriTonThuong location;
    private AnhChupTonThuong photo;
    private HoSoBenhAn record;

    @BeforeEach
    void setUp() {
        BenhNhan patient = new BenhNhan();
        patient.setMaBenhNhan(PATIENT_ID);

        BenhAnMayDayMan chronic = new BenhAnMayDayMan();
        chronic.setMaHoSo(RECORD_ID);

        record = new HoSoBenhAn();
        record.setMaHoSo(RECORD_ID);
        record.setMaBenhNhan(PATIENT_ID);
        record.setBenhAnMayDayMan(chronic);

        episode = new DotTonThuongDa();
        episode.setMaDotTonThuongDa(EPISODE_ID);
        episode.setBenhNhan(patient);
        episode.setBenhAnMayDayMan(chronic);
        episode.setTenDotTonThuongDa("Đợt tay");

        TepDinhKem attachment = new TepDinhKem();
        attachment.setMaTepDinhKem(55L);
        attachment.setDuongDanUrl("https://storage.example/photo");
        attachment.setTenTepGoc("photo.png");

        location = new ViTriTonThuong();
        location.setMaViTriTonThuong(LOCATION_ID);
        location.setDotTonThuongDa(episode);
        location.setViTriCoThe("Tay");

        photo = new AnhChupTonThuong();
        photo.setMaAnh(9L);
        photo.setDotTonThuongDa(episode);
        photo.setViTriTonThuong(location);
        photo.setTepDinhKem(attachment);
        photo.setMocTienTrien("start");
    }

    @Test
    void assignedDoctorCanReadEpisodeLocationsAndPhotos() {
        Authentication doctor = auth(DOCTOR_ID, "doctor");
        when(dotTonThuongDaRepository.findById(EPISODE_ID)).thenReturn(Optional.of(episode));
        when(phienKhamRepository.existsByMaHoSoAndMaBacSi(RECORD_ID, DOCTOR_ID)).thenReturn(true);
        when(viTriTonThuongRepository
                .findByDotTonThuongDa_MaDotTonThuongDaOrderByThoiDiemTaoAscMaViTriTonThuongAsc(EPISODE_ID))
                .thenReturn(List.of(location));
        when(viTriTonThuongRepository.findById(LOCATION_ID)).thenReturn(Optional.of(location));
        when(anhChupTonThuongRepository
                .findByViTriTonThuong_MaViTriTonThuongOrderByThoiDiemChupAscMaAnhAsc(LOCATION_ID))
                .thenReturn(List.of(photo));

        var episodeResponse = episodeService.getLesionEpisode(String.valueOf(EPISODE_ID), doctor);
        assertEquals(ApiResponseEnum.OK.getCodeAsString(), episodeResponse.getCode());
        assertEquals("Đợt tay", episodeResponse.getData().getName());

        var locationResponse = locationService.getLesionLocationsByEpisode(String.valueOf(EPISODE_ID), doctor);
        assertEquals(ApiResponseEnum.OK.getCodeAsString(), locationResponse.getCode());
        assertEquals(1, locationResponse.getData().size());
        assertEquals("Tay", locationResponse.getData().getFirst().getBodyPart());

        var photoResponse = photoService.getLesionPhotosByLocation(String.valueOf(LOCATION_ID), doctor);
        assertEquals(ApiResponseEnum.OK.getCodeAsString(), photoResponse.getCode());
        assertEquals(1, photoResponse.getData().size());
        assertEquals("start", photoResponse.getData().getFirst().getMilestone());
    }

    @Test
    void unassignedDoctorCannotReadEpisodeLocationsOrPhotos() {
        Authentication doctor = auth(DOCTOR_ID, "doctor");
        when(dotTonThuongDaRepository.findById(EPISODE_ID)).thenReturn(Optional.of(episode));
        when(phienKhamRepository.existsByMaHoSoAndMaBacSi(RECORD_ID, DOCTOR_ID)).thenReturn(false);
        when(viTriTonThuongRepository.findById(LOCATION_ID)).thenReturn(Optional.of(location));

        assertForbidden(() -> episodeService.getLesionEpisode(String.valueOf(EPISODE_ID), doctor));
        assertForbidden(() -> locationService.getLesionLocationsByEpisode(String.valueOf(EPISODE_ID), doctor));
        assertForbidden(() -> photoService.getLesionPhotosByLocation(String.valueOf(LOCATION_ID), doctor));
        verify(viTriTonThuongRepository, org.mockito.Mockito.never())
                .findByDotTonThuongDa_MaDotTonThuongDaOrderByThoiDiemTaoAscMaViTriTonThuongAsc(EPISODE_ID);
        verify(anhChupTonThuongRepository, org.mockito.Mockito.never())
                .findByViTriTonThuong_MaViTriTonThuongOrderByThoiDiemChupAscMaAnhAsc(LOCATION_ID);
    }

    @Test
    void patientOwnerCanStillReadEpisodeLocationsAndPhotos() {
        Authentication patient = auth(PATIENT_ID, "patient");
        when(dotTonThuongDaRepository.findById(EPISODE_ID)).thenReturn(Optional.of(episode));
        when(benhNhanRepository.existsById(PATIENT_ID)).thenReturn(true);
        when(viTriTonThuongRepository
                .findByDotTonThuongDa_MaDotTonThuongDaOrderByThoiDiemTaoAscMaViTriTonThuongAsc(EPISODE_ID))
                .thenReturn(List.of(location));
        when(viTriTonThuongRepository.findById(LOCATION_ID)).thenReturn(Optional.of(location));
        when(anhChupTonThuongRepository
                .findByViTriTonThuong_MaViTriTonThuongOrderByThoiDiemChupAscMaAnhAsc(LOCATION_ID))
                .thenReturn(List.of(photo));

        assertEquals(ApiResponseEnum.OK.getCodeAsString(),
                episodeService.getLesionEpisode(String.valueOf(EPISODE_ID), patient).getCode());
        assertEquals(1,
                locationService.getLesionLocationsByEpisode(String.valueOf(EPISODE_ID), patient).getData().size());
        assertEquals(1,
                photoService.getLesionPhotosByLocation(String.valueOf(LOCATION_ID), patient).getData().size());
        verifyNoInteractions(phienKhamRepository);
    }

    @Test
    void adminAndReceptionistCannotReadLesionData() {
        for (String role : List.of("admin", "receptionist")) {
            Authentication caller = auth(400L, role);
            assertForbidden(() -> episodeService.getMyLesionEpisodes(String.valueOf(RECORD_ID), caller));
            assertForbidden(() -> episodeService.getLesionEpisode(String.valueOf(EPISODE_ID), caller));
            assertForbidden(() -> locationService.getLesionLocationsByEpisode(String.valueOf(EPISODE_ID), caller));
            assertForbidden(() -> photoService.getLesionPhotosByLocation(String.valueOf(LOCATION_ID), caller));
        }
        verifyNoInteractions(
                dotTonThuongDaRepository,
                viTriTonThuongRepository,
                anhChupTonThuongRepository,
                benhNhanRepository,
                hoSoBenhAnRepository,
                phienKhamRepository);
    }

    @Test
    void doctorEpisodeListRequiresAssignedMedicalRecordId() {
        Authentication doctor = auth(DOCTOR_ID, "doctor");

        ApiException missing = assertThrows(ApiException.class,
                () -> episodeService.getMyLesionEpisodes(null, doctor));
        assertEquals(ApiResponseEnum.NOT_ENOUGH_PARAMETER, missing.getApiResponse());
        assertEquals(HttpStatus.BAD_REQUEST, missing.getStatus());
        assertEquals("Medical record id is required", missing.getMessage());

        ApiException blank = assertThrows(ApiException.class,
                () -> episodeService.getMyLesionEpisodes("  ", doctor));
        assertEquals(ApiResponseEnum.NOT_ENOUGH_PARAMETER, blank.getApiResponse());
        verifyNoInteractions(hoSoBenhAnRepository, dotTonThuongDaRepository, phienKhamRepository);
    }

    @Test
    void unassignedDoctorCannotListEpisodesForRecord() {
        Authentication doctor = auth(DOCTOR_ID, "doctor");
        when(hoSoBenhAnRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));
        when(phienKhamRepository.existsByMaHoSoAndMaBacSi(RECORD_ID, DOCTOR_ID)).thenReturn(false);

        assertForbidden(() -> episodeService.getMyLesionEpisodes(String.valueOf(RECORD_ID), doctor));
        verify(dotTonThuongDaRepository, org.mockito.Mockito.never())
                .findByBenhAnMayDayMan_MaHoSoOrderByThoiDiemTaoDescMaDotTonThuongDaDesc(RECORD_ID);
    }

    @Test
    void assignedDoctorCanListEpisodesEvenWhenChronicRecordIsClosed() {
        Authentication doctor = auth(DOCTOR_ID, "doctor");
        record.setTrangThai("completed");
        when(hoSoBenhAnRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));
        when(phienKhamRepository.existsByMaHoSoAndMaBacSi(RECORD_ID, DOCTOR_ID)).thenReturn(true);
        when(dotTonThuongDaRepository
                .findByBenhAnMayDayMan_MaHoSoOrderByThoiDiemTaoDescMaDotTonThuongDaDesc(RECORD_ID))
                .thenReturn(List.of(episode));

        var response = episodeService.getMyLesionEpisodes(String.valueOf(RECORD_ID), doctor);

        assertEquals(ApiResponseEnum.OK.getCodeAsString(), response.getCode());
        assertEquals(1, response.getData().size());
        assertEquals(String.valueOf(EPISODE_ID), response.getData().getFirst().getEpisodeId());
    }

    @Test
    void doctorEpisodeListReturnsNoDataWhenRecordHasNoChronicProfile() {
        Authentication doctor = auth(DOCTOR_ID, "doctor");
        record.setBenhAnMayDayMan(null);
        when(hoSoBenhAnRepository.findById(RECORD_ID)).thenReturn(Optional.of(record));
        when(phienKhamRepository.existsByMaHoSoAndMaBacSi(RECORD_ID, DOCTOR_ID)).thenReturn(true);

        var response = episodeService.getMyLesionEpisodes(String.valueOf(RECORD_ID), doctor);

        assertEquals(ApiResponseEnum.NO_DATA.getCodeAsString(), response.getCode());
        assertTrue(response.getData() == null);
        verify(dotTonThuongDaRepository, org.mockito.Mockito.never())
                .findByBenhAnMayDayMan_MaHoSoOrderByThoiDiemTaoDescMaDotTonThuongDaDesc(RECORD_ID);
    }

    @Test
    void doctorEpisodeListRejectsMissingMedicalRecord() {
        Authentication doctor = auth(DOCTOR_ID, "doctor");
        when(hoSoBenhAnRepository.findById(RECORD_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> episodeService.getMyLesionEpisodes(String.valueOf(RECORD_ID), doctor));
    }

    private Authentication auth(long personId, String role) {
        return new UsernamePasswordAuthenticationToken(
                String.valueOf(personId), "ignored",
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    private void assertForbidden(org.junit.jupiter.api.function.Executable executable) {
        ApiException exception = assertThrows(ApiException.class, executable);
        assertEquals(ApiResponseEnum.UNAUTHORIZED, exception.getApiResponse());
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
    }
}
