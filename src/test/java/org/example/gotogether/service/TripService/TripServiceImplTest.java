package org.example.gotogether.service;

import org.example.gotogether.dto.response.TripResponseDto;
import org.example.gotogether.dto.response.DriverProfileResponseDto;
import org.example.gotogether.entity.Driver;
import org.example.gotogether.entity.Trip;
import org.example.gotogether.enums.TripStatus;
import org.example.gotogether.exception.InvalidValueException;
import org.example.gotogether.mapper.StopPointMapper;
import org.example.gotogether.mapper.TripMapper;
import org.example.gotogether.repository.TripRepository;
import org.example.gotogether.repository.VehicleRepository;
import org.example.gotogether.service.TripService.TripServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripServiceImplTest {
    @Mock private TripRepository tripRepository;
    @Mock private TripMapper tripMapper;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private StopPointMapper stopPointMapper;

    private TripServiceImpl tripService;
    private Trip trip;

    @BeforeEach
    void setUp() {
        tripService = new TripServiceImpl(tripRepository, tripMapper, vehicleRepository, stopPointMapper);
        Driver driver = new Driver();
        driver.setId(7L);
        trip = new Trip();
        trip.setId(11L);
        trip.setDriver(driver);
        trip.setStatus(TripStatus.PUBLIE);
        when(tripRepository.findById(11L)).thenReturn(Optional.of(trip));
    }

    private void stubSaveAndResponse() {
        when(tripRepository.save(any(Trip.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(tripMapper.toResponseDto(any(Trip.class))).thenAnswer(invocation -> {
            Trip saved = invocation.getArgument(0);
            return new TripResponseDto(saved.getId(), null, 2, saved.getStatus(), 7L, 3L, null);
        });
    }

    @Test
    void driverCanCancelOwnPublishedTrip() {
        stubSaveAndResponse();
        assertEquals(TripStatus.ANNULE, tripService.cancelTrip(11L, 7L, false).status());
        verify(tripRepository).save(trip);
    }

    @Test
    void driverCanCompleteOwnPublishedTrip() {
        stubSaveAndResponse();
        assertEquals(TripStatus.TERMINE, tripService.completeTrip(11L, 7L, false).status());
        verify(tripRepository).save(trip);
    }

    @Test
    void driverCannotChangeAnotherDriversTrip() {
        assertThrows(AccessDeniedException.class, () -> tripService.cancelTrip(11L, 8L, false));
    }

    @Test
    void tripDriverProfileIncludesContactDetailsButNoLicenseNumber() {
        trip.getDriver().setName("Samira");
        trip.getDriver().setEmail("samira@example.com");
        trip.getDriver().setPhone("0600000000");

        assertEquals(
                new DriverProfileResponseDto(7L, "Samira", "samira@example.com", "0600000000"),
                tripService.findDriverProfileByTripId(11L)
        );
    }

    @Test
    void terminalTripCannotBeChangedAgain() {
        trip.setStatus(TripStatus.ANNULE);
        assertThrows(InvalidValueException.class, () -> tripService.completeTrip(11L, 7L, false));
    }
}
