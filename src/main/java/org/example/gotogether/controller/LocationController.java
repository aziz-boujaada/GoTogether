package org.example.gotogether.controller;

import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.example.gotogether.dto.response.ApiErrorResponse;
import org.example.gotogether.dto.response.LocationResponse;
import org.example.gotogether.service.LocationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/locations")
public class LocationController {
    private final LocationService locationService;

    public LocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    @GetMapping("/search")
    public ResponseEntity<List<LocationResponse>> search(
            @RequestParam("q") String query,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(locationService.search(query, request.getRemoteAddr()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorResponse> handleLocationError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode())
                .body(new ApiErrorResponse(
                        exception.getReason() == null ? "Impossible de rechercher des lieux." : exception.getReason(),
                        Map.of()
                ));
    }
}
