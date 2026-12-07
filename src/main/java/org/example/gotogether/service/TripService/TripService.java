package org.example.gotogether.service.TripService;



import org.example.gotogether.dto.request.CreateTripRequestDto;
import org.example.gotogether.dto.response.TripResponseDto;
import org.example.gotogether.dto.response.DriverProfileResponseDto;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public interface TripService {
    TripResponseDto createTrip(CreateTripRequestDto request);
    TripResponseDto updateTrip(CreateTripRequestDto request , Long id);
    List<TripResponseDto> allTrips();
    TripResponseDto findTripById(Long id);
    DriverProfileResponseDto findDriverProfileByTripId(Long tripId);
    void delete(Long id);
    TripResponseDto cancelTrip(Long id, Long userId, boolean admin);
    TripResponseDto completeTrip(Long id, Long userId, boolean admin);
}
