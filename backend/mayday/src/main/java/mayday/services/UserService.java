package mayday.services;

import mayday.dto.requests.UserCreationRequest;
import mayday.dto.requests.UserEditRequest;
import mayday.dto.responses.UserDetailResponse;
import mayday.entities.nguoi.TaiKhoan;
import mayday.exceptions.api.NotFoundException;
import mayday.repositories.NguoiRepository;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.VaiTroRepository;
import mayday.services.notifications.BusinessNotificationService;
import mayday.utils.TextUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@PreAuthorize("hasRole('admin')")
public class UserService {

    private final TaiKhoanRepository accountsRepository;
    private final NguoiRepository peopleRepository;
    private final AccountService accountService;

    @Autowired(required = false)
    private VaiTroRepository vaiTroRepository;

    @Autowired(required = false)
    private BusinessNotificationService businessNotificationService;

    public UserService(TaiKhoanRepository accountsRepository, NguoiRepository peopleRepository, AccountService accountService) {
        this.accountsRepository = accountsRepository;
        this.peopleRepository = peopleRepository;
        this.accountService = accountService;
    }

    public Page<UserDetailResponse> getListUsers(int page, int limit, Long roleId) {
        var results = roleId == null ?
                accountsRepository.loadAllAccounts(PageRequest.of(page - 1, limit)) :
                accountsRepository.loadAllAccountsByRoleId(roleId, PageRequest.of(page - 1, limit));
        return results.map(UserDetailResponse::new);
    }

    @Transactional
    public UserDetailResponse getUserDetails(Long userId) {
        TaiKhoan account = accountsRepository.findById(userId).orElseThrow(
                () -> new NotFoundException("user", userId)
        );
        return new UserDetailResponse(account);
    }

    @Transactional
    public UserDetailResponse createUser(UserCreationRequest request) {
        TaiKhoan newAccount = accountService.signUp(request, request.getRoleId());
        if (request.getIsActive() != null && request.getIsActive() == 0) newAccount.setTrangThaiHoatDong(false);
        accountsRepository.save(newAccount);
        if (businessNotificationService != null) {
            String fullName = newAccount.getNguoi() != null ? newAccount.getNguoi().getHoTen() : null;
            String roleName = newAccount.getVaiTro() != null ? newAccount.getVaiTro().getTenHienThi() : null;
            businessNotificationService.onAdminCreatedAccount(newAccount.getMaTaiKhoan(), fullName, roleName);
        }
        return new UserDetailResponse(newAccount);
    }

    @Transactional
    public UserDetailResponse editUser(Long userId, UserEditRequest request) {
        TaiKhoan account = accountsRepository.findById(userId).orElseThrow(
                () -> new NotFoundException("user", userId)
        );
        Long previousRoleId = account.getMaVaiTro();
        boolean previousActive = Boolean.TRUE.equals(account.getTrangThaiHoatDong());
        UserCreationRequest newData = request.getUserCreationRequest();
        if (TextUtils.validString(newData.getFullName())) {
            account.getNguoi().setHoTen(newData.getFullName().strip());
        }
        if (newData.getGender() != null) {
            account.getNguoi().setGioiTinh(TextUtils.parseGender(newData.getGender()));
        }
        if (newData.getRoleId() != null) {
            account.setMaVaiTro(newData.getRoleId());
        }
        if (newData.getIsActive() != null) {
            account.setTrangThaiHoatDong(newData.getIsActive() == 1);
        }
        peopleRepository.save(account.getNguoi());
        accountsRepository.save(account);
        if (businessNotificationService != null) {
            boolean currentActive = Boolean.TRUE.equals(account.getTrangThaiHoatDong());
            if (newData.getIsActive() != null && previousActive != currentActive) {
                businessNotificationService.onAccountActiveStatusChanged(
                        account.getMaTaiKhoan(), currentActive);
            }
            if (newData.getRoleId() != null && !newData.getRoleId().equals(previousRoleId)) {
                String newRoleName = vaiTroRepository == null ? null : vaiTroRepository.findById(newData.getRoleId())
                        .map(r -> r.getTenHienThi() != null ? r.getTenHienThi() : r.getTenVaiTro())
                        .orElse(null);
                businessNotificationService.onAccountRoleChanged(account.getMaTaiKhoan(), newRoleName);
            }
        }
        return new UserDetailResponse(account);
    }

    public void deleteUser(Long userId) {
        TaiKhoan account = accountsRepository.findById(userId).orElseThrow(
                () -> new NotFoundException("user", userId)
        );
        String username = account.getTenDangNhap();
        String fullName = account.getNguoi() != null && TextUtils.validString(account.getNguoi().getHoTen())
                ? account.getNguoi().getHoTen().strip()
                : null;
        String displayName = fullName != null
                ? (TextUtils.validString(username) ? fullName + " (" + username + ")" : fullName)
                : username;
        accountsRepository.deleteById(userId);
        if (businessNotificationService != null) {
            businessNotificationService.onAdminDeletedUser(userId, displayName);
        }
    }


}
