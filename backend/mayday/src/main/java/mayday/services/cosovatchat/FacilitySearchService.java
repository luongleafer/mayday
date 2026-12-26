package mayday.services.cosovatchat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import mayday.dto.responses.BranchResponse;
import mayday.dto.responses.DepartmentResponse;
import mayday.dto.responses.FacilitySearchItem;
import mayday.exceptions.api.InvalidRequestException;
import mayday.utils.FuzzySearch;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@PreAuthorize("hasRole('admin')")
public class FacilitySearchService {
    private final ChiNhanhService branches;
    private final KhoaPhongService departments;
    private final PhongKhamService rooms;

    public FacilitySearchService(ChiNhanhService branches, KhoaPhongService departments, PhongKhamService rooms) {
        this.branches = branches;
        this.departments = departments;
        this.rooms = rooms;
    }

    private record Hit(FacilitySearchItem item, FuzzySearch.Match match) {}

    public List<FacilitySearchItem> search(String keyword, int limit) {
        if (limit < 1 || limit > 20) throw new InvalidRequestException("limit must be between 1 and 20");
        if (keyword == null || keyword.length() > 120) throw new InvalidRequestException("q must not exceed 120 characters");
        var query = FuzzySearch.query(keyword);
        if (query.isEmpty()) return List.of();

        Map<Long, BranchResponse> branchMap = branches.getListBranches().stream()
                .collect(Collectors.toMap(BranchResponse::id, Function.identity()));
        Map<Long, DepartmentResponse> departmentMap = departments.getListDepartments(null).stream()
                .collect(Collectors.toMap(DepartmentResponse::id, Function.identity()));
        var hits = new ArrayList<Hit>();
        for (var branch : branchMap.values()) {
            add(hits, query, "branches", branch.id(), branch.name(), context(branch.address(), branch.phone()));
        }
        for (var department : departmentMap.values()) {
            var branch = branchMap.get(department.branchId());
            add(hits, query, "departments", department.id(), department.name(),
                    context(branch == null ? null : branch.name(), branch == null ? null : branch.address(), department.description()));
        }
        for (var room : rooms.getListRooms(null)) {
            var department = departmentMap.get(room.departmentId());
            var branch = department == null ? null : branchMap.get(department.branchId());
            add(hits, query, "rooms", room.id(), room.name(),
                    context(department == null ? null : department.name(), branch == null ? null : branch.name(),
                            branch == null ? null : branch.address(), room.description()));
        }
        return hits.stream().sorted(Comparator.comparing(Hit::match, FuzzySearch.BEST_FIRST)
                        .thenComparing(hit -> hit.item.type()).thenComparing(hit -> hit.item.id()))
                .limit(limit).map(Hit::item).toList();
    }

    private static void add(List<Hit> hits, FuzzySearch.Query query, String type, Long id, String name, String context) {
        var match = query.match(Arrays.asList(name, context));
        if (match.matches()) hits.add(new Hit(new FacilitySearchItem(type, id, name, context, "/" + type + "/" + id), match));
    }

    private static String context(String... values) {
        return Arrays.stream(values).filter(Objects::nonNull).filter(value -> !value.isBlank()).collect(Collectors.joining(" · "));
    }
}
