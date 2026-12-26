package mayday.controllers.cosovatchat;

import java.util.List;
import mayday.dto.responses.ApiResponse;
import mayday.dto.responses.FacilitySearchItem;
import mayday.services.cosovatchat.FacilitySearchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/search/facilities", "/api/search/facilities"})
public class FacilitySearchController {
    private final FacilitySearchService service;

    public FacilitySearchController(FacilitySearchService service) { this.service = service; }

    @GetMapping
    public ApiResponse<List<FacilitySearchItem>> search(@RequestParam("q") String keyword,
            @RequestParam(defaultValue = "8") int limit) {
        return ApiResponse.ok(service.search(keyword, limit));
    }
}
