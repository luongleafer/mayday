package mayday.services.notifications;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mayday.entities.thongbao.ThongBao;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.ThongBaoRepository;
import mayday.services.FcmPushService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDispatchService {

    private static final int MAX_TITLE_LENGTH = 200;

    private final ThongBaoRepository thongBaoRepository;
    private final TaiKhoanRepository taiKhoanRepository;
    private final JdbcTemplate jdbcTemplate;
    private final FcmPushService fcmPushService;
    private final PlatformTransactionManager transactionManager;

    private final AtomicBoolean categoriesSeeded = new AtomicBoolean(false);

    @Value("${mayday.notifications.app-code:DRMAYDAY_WEB}")
    private String appCode;

    public void notifyAccount(
            Long accountId,
            String type,
            String title,
            String body,
            Map<String, Object> data,
            boolean sendPush
    ) {
        notifyAccount(accountId, appCode, type, title, body, data, sendPush);
    }

    public void notifyAccount(
            Long accountId,
            String targetAppCode,
            String type,
            String title,
            String body,
            Map<String, Object> data,
            boolean sendPush
    ) {
        if (accountId == null || accountId <= 0) {
            return;
        }
        String resolvedType = sanitizeType(type);
        String resolvedTitle = sanitizeTitle(title);
        String resolvedBody = body == null ? "" : body.strip();
        Map<String, Object> payload = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
        String effectiveAppCode = (targetAppCode != null && targetAppCode.isBlank()) ? null : targetAppCode;

        runAfterCommitOrNow(() -> executeInNewTransaction(status -> {
            if (!persistAndPush(accountId, effectiveAppCode, resolvedType, resolvedTitle, resolvedBody, payload, sendPush)) {
                status.setRollbackOnly();
            }
        }));
    }

    public void notifyPerson(
            Long personId,
            String type,
            String title,
            String body,
            Map<String, Object> data,
            boolean sendPush
    ) {
        if (personId == null || personId <= 0) {
            return;
        }
        notifyPersons(List.of(personId), type, title, body, data, sendPush);
    }

    public void notifyPersons(
            Collection<Long> personIds,
            String type,
            String title,
            String body,
            Map<String, Object> data,
            boolean sendPush
    ) {
        if (personIds == null || personIds.isEmpty()) {
            return;
        }
        Set<Long> uniquePersonIds = personIds.stream()
                .filter(id -> id != null && id > 0)
                .collect(LinkedHashSet::new, Set::add, Set::addAll);
        if (uniquePersonIds.isEmpty()) {
            return;
        }

        String resolvedType = sanitizeType(type);
        String resolvedTitle = sanitizeTitle(title);
        String resolvedBody = body == null ? "" : body.strip();
        Map<String, Object> payload = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);

        runAfterCommitOrNow(() -> executeInNewTransaction(status -> {
            Set<Long> accountIds = new LinkedHashSet<>();
            for (Long personId : uniquePersonIds) {
                try {
                    taiKhoanRepository.findActiveAccountIdByPersonId(personId).ifPresent(accountIds::add);
                } catch (Exception ex) {
                    log.debug("Không tra cứu được tài khoản cho personId={}: {}", personId, ex.getMessage());
                }
            }
            for (Long accountId : accountIds) {
                if (!persistAndPush(accountId, appCode, resolvedType, resolvedTitle, resolvedBody, payload, sendPush)) {
                    status.setRollbackOnly();
                }
            }
        }));
    }

    public void notifyRoles(
            Collection<String> roleNames,
            String type,
            String title,
            String body,
            Map<String, Object> data,
            boolean sendPush
    ) {
        if (roleNames == null || roleNames.isEmpty()) {
            return;
        }
        List<String> normalizedRoles = roleNames.stream()
                .filter(Objects::nonNull)
                .map(r -> r.trim().toLowerCase(Locale.ROOT))
                .filter(r -> !r.isEmpty())
                .distinct()
                .toList();
        if (normalizedRoles.isEmpty()) {
            return;
        }

        String resolvedType = sanitizeType(type);
        String resolvedTitle = sanitizeTitle(title);
        String resolvedBody = body == null ? "" : body.strip();
        Map<String, Object> payload = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);

        runAfterCommitOrNow(() -> executeInNewTransaction(status -> {
            List<Long> accountIds = findActiveAccountIdsByRoles(normalizedRoles);
            for (Long accountId : accountIds) {
                if (!persistAndPush(accountId, appCode, resolvedType, resolvedTitle, resolvedBody, payload, sendPush)) {
                    status.setRollbackOnly();
                }
            }
        }));
    }

    public void notifyStaffByScope(
            Long branchId,
            Long departmentId,
            Long roomId,
            Collection<String> roleNames,
            String type,
            String title,
            String body,
            Map<String, Object> data,
            boolean sendPush
    ) {
        String resolvedType = sanitizeType(type);
        String resolvedTitle = sanitizeTitle(title);
        String resolvedBody = body == null ? "" : body.strip();
        Map<String, Object> payload = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);

        List<String> normalizedRoles = roleNames == null ? List.of() : roleNames.stream()
                .filter(Objects::nonNull)
                .map(r -> r.trim().toLowerCase(Locale.ROOT))
                .filter(r -> !r.isEmpty())
                .distinct()
                .toList();

        runAfterCommitOrNow(() -> executeInNewTransaction(status -> {
            List<Long> accountIds = findActiveStaffAccountIds(branchId, departmentId, roomId, normalizedRoles);
            for (Long accountId : accountIds) {
                if (!persistAndPush(accountId, appCode, resolvedType, resolvedTitle, resolvedBody, payload, sendPush)) {
                    status.setRollbackOnly();
                }
            }
        }));
    }

    public int notifyAllActiveUsers(
            Collection<String> roleNames,
            String targetAppCode,
            String type,
            String title,
            String body,
            Map<String, Object> data,
            boolean sendPush
    ) {
        String resolvedType = sanitizeType(type);
        String resolvedTitle = sanitizeTitle(title);
        String resolvedBody = body == null ? "" : body.strip();
        Map<String, Object> payload = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
        String effectiveAppCode = (targetAppCode == null || targetAppCode.isBlank()) ? null : targetAppCode.trim().toUpperCase(Locale.ROOT);

        List<String> normalizedRoles = roleNames == null ? List.of() : roleNames.stream()
                .filter(Objects::nonNull)
                .map(r -> r.trim().toLowerCase(Locale.ROOT))
                .filter(r -> !r.isEmpty())
                .distinct()
                .toList();

        List<Long> accountIds = normalizedRoles.isEmpty()
                ? findAllActiveAccountIds()
                : findActiveAccountIdsByRoles(normalizedRoles);

        for (Long accountId : accountIds) {
            persistAndPush(accountId, effectiveAppCode, resolvedType, resolvedTitle, resolvedBody, payload, sendPush);
        }
        return accountIds.size();
    }

    public boolean existsByDedupKey(Long accountId, String dedupKey) {
        if (accountId == null || dedupKey == null || dedupKey.isBlank()) {
            return false;
        }
        try {
            Boolean exists = jdbcTemplate.queryForObject("""
                    SELECT EXISTS (
                        SELECT 1 FROM public.thongbao
                        WHERE ma_tai_khoan = ?
                          AND du_lieu ->> 'dedup_key' = ?
                    )
                    """, Boolean.class, accountId, dedupKey);
            return Boolean.TRUE.equals(exists);
        } catch (Exception ex) {
            log.debug("Không kiểm tra được dedupKey={}: {}", dedupKey, ex.getMessage());
            return false;
        }
    }

    public List<Long> findActiveAccountIdsByRoles(Collection<String> normalizedRoles) {
        if (normalizedRoles == null || normalizedRoles.isEmpty()) {
            return List.of();
        }
        try {
            String placeholders = String.join(",", normalizedRoles.stream().map(r -> "?").toList());
            String sql = """
                    SELECT DISTINCT t.ma_tai_khoan
                    FROM public.taikhoan t
                    JOIN public.vaitro v ON v.ma_vai_tro = t.ma_vai_tro
                    WHERE t.trang_thai_hoat_dong = TRUE
                      AND LOWER(v.ten_vai_tro) IN (%s)
                    """.formatted(placeholders);
            return jdbcTemplate.queryForList(sql, Long.class, normalizedRoles.toArray());
        } catch (Exception ex) {
            log.debug("Không truy vấn được tài khoản theo vai trò {}: {}", normalizedRoles, ex.getMessage());
            return List.of();
        }
    }

    public List<Long> findAllActiveAccountIds() {
        try {
            return jdbcTemplate.queryForList("""
                    SELECT ma_tai_khoan FROM public.taikhoan WHERE trang_thai_hoat_dong = TRUE
                    """, Long.class);
        } catch (Exception ex) {
            log.debug("Không truy vấn được danh sách tài khoản hoạt động: {}", ex.getMessage());
            return List.of();
        }
    }

    private List<Long> findActiveStaffAccountIds(
            Long branchId,
            Long departmentId,
            Long roomId,
            List<String> normalizedRoles
    ) {
        try {
            StringBuilder sql = new StringBuilder("""
                    SELECT DISTINCT t.ma_tai_khoan
                    FROM public.nhanvien n
                    JOIN public.taikhoan t ON t.ma_nguoi = n.ma_nhan_vien
                    JOIN public.vaitro v ON v.ma_vai_tro = t.ma_vai_tro
                    WHERE t.trang_thai_hoat_dong = TRUE
                    """);
            java.util.ArrayList<Object> params = new java.util.ArrayList<>();
            if (branchId != null) {
                sql.append(" AND n.ma_chi_nhanh = ?");
                params.add(branchId);
            }
            if (departmentId != null) {
                sql.append(" AND n.ma_khoa_phong = ?");
                params.add(departmentId);
            }
            if (roomId != null) {
                sql.append(" AND n.ma_phong_kham = ?");
                params.add(roomId);
            }
            if (normalizedRoles != null && !normalizedRoles.isEmpty()) {
                String placeholders = String.join(",", normalizedRoles.stream().map(r -> "?").toList());
                sql.append(" AND LOWER(v.ten_vai_tro) IN (").append(placeholders).append(")");
                params.addAll(normalizedRoles);
            }
            return jdbcTemplate.queryForList(sql.toString(), Long.class, params.toArray());
        } catch (Exception ex) {
            log.debug("Không truy vấn được nhân viên theo phạm vi: {}", ex.getMessage());
            return List.of();
        }
    }

    private boolean persistAndPush(
            Long accountId,
            String targetAppCode,
            String type,
            String title,
            String body,
            Map<String, Object> data,
            boolean sendPush
    ) {
        try {
            Object dedupKey = data.get("dedup_key");
            if (dedupKey != null && existsByDedupKey(accountId, String.valueOf(dedupKey))) {
                return true;
            }
            ensureCategoriesSeeded();

            ThongBao thongBao = new ThongBao();
            thongBao.setMaTaiKhoan(accountId);
            thongBao.setMaLoaiThongBao(type);
            thongBao.setMaUngDung(targetAppCode);
            thongBao.setTieuDe(title);
            thongBao.setNoiDung(body);
            thongBao.setDuLieu(data.isEmpty() ? null : data);
            ThongBao saved = thongBaoRepository.saveAndFlush(thongBao);

            if (sendPush) {
                Map<String, String> pushData = new LinkedHashMap<>();
                if (saved.getMaThongBao() != null) {
                    pushData.put("ma_thong_bao", String.valueOf(saved.getMaThongBao()));
                }
                pushData.put("ma_loai_thong_bao", type);
                pushData.put("title", title);
                pushData.put("body", body);
                data.forEach((k, v) -> {
                    if (k != null && !k.isBlank() && v != null) {
                        pushData.put(k, String.valueOf(v));
                    }
                });
                pushData.putIfAbsent("url", "/notifications");
                fcmPushService.sendToAccount(accountId, title, body, pushData);
            }
            return true;
        } catch (Exception ex) {
            log.warn("Không thể lưu/gửi thông báo cho maTaiKhoan={}, type={}: {}", accountId, type, ex.getMessage());
            return false;
        }
    }

    private void ensureCategoriesSeeded() {
        if (categoriesSeeded.get()) {
            return;
        }
        try {
            for (Map.Entry<String, String[]> entry : NotificationType.allCategories().entrySet()) {
                jdbcTemplate.update("""
                        INSERT INTO public.danhmucloaithongbao (ma_loai_thong_bao, ten_loai, mo_ta)
                        VALUES (?, ?, ?)
                        ON CONFLICT (ma_loai_thong_bao) DO NOTHING
                        """, entry.getKey(), entry.getValue()[0], entry.getValue()[1]);
            }
            categoriesSeeded.set(true);
        } catch (Exception ex) {
            // H2 hoặc test không có bảng danhmucloaithongbao: bỏ qua im lặng.
            log.debug("Bỏ qua seed danhmucloaithongbao: {}", ex.getMessage());
        }
    }

    private void runAfterCommitOrNow(Runnable task) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    private void executeInNewTransaction(java.util.function.Consumer<org.springframework.transaction.TransactionStatus> action) {
        if (transactionManager == null) {
            action.accept(new org.springframework.transaction.support.SimpleTransactionStatus());
            return;
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.executeWithoutResult(action);
    }

    private String sanitizeType(String type) {
        if (type == null || type.isBlank()) {
            return NotificationType.HE_THONG;
        }
        return type.trim().toUpperCase(Locale.ROOT);
    }

    private String sanitizeTitle(String title) {
        String trimmed = title == null || title.isBlank() ? "Thông báo DrMayDay" : title.strip();
        if (trimmed.length() <= MAX_TITLE_LENGTH) {
            return trimmed;
        }
        return trimmed.substring(0, MAX_TITLE_LENGTH - 3) + "...";
    }
}
