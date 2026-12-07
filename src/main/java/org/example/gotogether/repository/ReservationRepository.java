package org.example.gotogether.repository;

import org.example.gotogether.dto.response.ReservationResponseDto;
import org.example.gotogether.entity.Reservation;
import org.example.gotogether.enums.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation , Long> {
    @Query("""
     SELECT COALESCE(SUM(r.numberOfSeats), 0)
     FROM Reservation  r
     WHERE r.trip.id = :tripId
     AND r.departurePoint.stopOrder <= :segmentOrder
     AND r.arrivalPoint.stopOrder > :segmentOrder
     AND r.status = :status
""")
    Long countReservedSeatsBySegment(
           @Param("tripId") Long tripId ,
           @Param("segmentOrder") Integer segmentOrder,
           @Param("status") ReservationStatus status
    );

    List<Reservation> findAllByPassengerId(Long passengerId);

    @Query("""
     SELECT r
     FROM Reservation r
     ORDER BY r.reservationDate DESC
    """)
    List<Reservation> findAllForAdmin();

    @Query("""
     SELECT r
     FROM Reservation r
     WHERE r.trip.driver.id = :driverId
     ORDER BY r.reservationDate DESC
    """)
    List<Reservation> findAllByDriverId(@Param("driverId") Long driverId);

   @Query("""
  SELECT p.name , COUNT(r) AS total_res
  FROM Reservation  r
  JOIN Passenger  p ON r.passenger.id = p.id
  WHERE r.status = :status
  GROUP BY p.name
  ORDER BY total_res desc
""")

    List<Object[]> countPassengerReservation(@Param("status") ReservationStatus status);
}

////  un passager veut voir ses réservations confirmées,
///de la plus récente à la plus ancienne, avec la ville de départ,
//// la ville d'arrivée, la date, le nombre de places et le prix total.




