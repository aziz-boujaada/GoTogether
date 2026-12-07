package org.example.gotogether.controller;


import jakarta.validation.Valid;
import org.example.gotogether.dto.request.CreateTripRequestDto;
import org.example.gotogether.dto.request.SearchTripRequest;
import org.example.gotogether.dto.response.DriverProfileResponseDto;
import org.example.gotogether.dto.response.TripResponseDto;
import org.example.gotogether.enums.UserRole;
import org.example.gotogether.security.AuthPrincipal;
import org.example.gotogether.service.TripService.SearchTripService;
import org.example.gotogether.service.TripService.TripService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/trips")
public class TripController {

    private final TripService tripService;
    private final SearchTripService searchTripService;
    public TripController(
            TripService tripService ,
            SearchTripService searchTripService
            ) {
        this.tripService = tripService;
        this.searchTripService = searchTripService;
    }

    @PostMapping
    public ResponseEntity<TripResponseDto> createTrip(
            @Valid @RequestBody CreateTripRequestDto request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tripService.createTrip(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TripResponseDto> updateTrip(
            @PathVariable Long id,
            @Valid @RequestBody CreateTripRequestDto request
    ) {
        return ResponseEntity.ok(
                tripService.updateTrip(request, id)
        );
    }

    @GetMapping
    public ResponseEntity<List<TripResponseDto>> getAllTrips() {
        return ResponseEntity.ok(tripService.allTrips());
    }

    @GetMapping("/{id}")
    public ResponseEntity<TripResponseDto> getTripById(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                tripService.findTripById(id)
        );
    }

    @GetMapping("/{id}/driver")
    public ResponseEntity<DriverProfileResponseDto> getTripDriver(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(tripService.findDriverProfileByTripId(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTrip(
            @PathVariable Long id
    ) {
        tripService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<TripResponseDto> cancelTrip(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return ResponseEntity.ok(
                tripService.cancelTrip(id, principal.userId(), principal.role() == UserRole.ADMIN)
        );
    }

    @PatchMapping("/{id}/complete")
    public ResponseEntity<TripResponseDto> completeTrip(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return ResponseEntity.ok(
                tripService.completeTrip(id, principal.userId(), principal.role() == UserRole.ADMIN)
        );
    }

    // search
    @GetMapping("/search")
    public ResponseEntity<List<TripResponseDto>> searchTrips(
            @ModelAttribute SearchTripRequest request
    ) {
        return ResponseEntity.ok(
                searchTripService.searchTrips(request)
        );
    }
}
