package com.flightbooking.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.flightbooking.entity.Flight;
import com.flightbooking.entity.FlightSeat;
import com.flightbooking.entity.User;
import com.flightbooking.mapper.FlightMapper;
import com.flightbooking.mapper.FlightSeatMapper;
import com.flightbooking.mapper.UserMapper;
import com.flightbooking.service.SeatService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

@Component
@Profile("demo")
@RequiredArgsConstructor
public class DemoDataInitializer {
    public static final String DEPARTURE = "北京";
    public static final String DESTINATION = "上海";
    private static final String ZONE = "Asia/Shanghai";
    private static final ZoneId DEMO_ZONE = ZoneId.of(ZONE);
    private static final DateTimeFormatter FLIGHT_SLOT = DateTimeFormatter.ofPattern("uuMMddHHmm");

    private final FlightMapper flightMapper;
    private final FlightSeatMapper seatMapper;
    private final SeatService seatService;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public static LocalDate demoDate() {
        return LocalDate.now(DEMO_ZONE).plusDays(1);
    }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 0 0 * * *", zone = ZONE)
    @Transactional
    public void seedDemo() {
        seedUser();
        LocalDate tomorrow = demoDate();
        for (int day = 0; day < 3; day++) {
            LocalDate date = tomorrow.plusDays(day);
            seedFlight(date.atTime(8, 15), DEPARTURE, DESTINATION, "Airbus A320", 860, 130);
            seedFlight(date.atTime(14, 30), DEPARTURE, DESTINATION, "Boeing 737", 1000, 130);
            seedFlight(date.atTime(19, 10), DEPARTURE, DESTINATION, "Airbus A320", 720, 130);
            seedFlight(date.atTime(10, 25), DESTINATION, DEPARTURE, "Airbus A320", 790, 135);
            seedFlight(date.atTime(11, 45), DEPARTURE, "杭州", "Boeing 737", 680, 125);
            seedFlight(date.atTime(16, 35), "杭州", DEPARTURE, "Airbus A320", 725, 130);
        }
        // A near-term departure lets the demo exercise a different refund tier.
        LocalDateTime near = LocalDateTime.now(DEMO_ZONE).plusHours(4).truncatedTo(ChronoUnit.HOURS);
        seedFlight(near, DEPARTURE, DESTINATION, "Boeing 737", 1000, 130);
    }

    private void seedUser() {
        if (userMapper.exists(new LambdaQueryWrapper<User>().eq(User::getUsername, "demo"))) return;
        User user = new User();
        user.setUsername("demo");
        user.setPassword(passwordEncoder.encode("DemoFlight123!"));
        user.setEmail("passenger@example.test");
        user.setRole("user");
        user.setStatus("active");
        userMapper.insert(user);
    }

    private void seedFlight(LocalDateTime departureTime, String departure, String destination,
                            String aircraft, int price, int minutes) {
        String flightNo = "DEMO" + FLIGHT_SLOT.format(departureTime);
        if (flightMapper.exists(new LambdaQueryWrapper<Flight>().eq(Flight::getFlightNo, flightNo))) return;

        Flight flight = new Flight();
        flight.setFlightNo(flightNo);
        flight.setAirlineName("演示航空");
        flight.setDeparture(departure);
        flight.setDestination(destination);
        flight.setDepartureTime(departureTime);
        flight.setArrivalTime(departureTime.plusMinutes(minutes));
        flight.setAircraft(aircraft);
        flight.setPrice(price);
        flightMapper.insert(flight);
        seatService.generateSeats(flight.getId(), 180);

        LambdaQueryWrapper<FlightSeat> seats = new LambdaQueryWrapper<FlightSeat>()
                .eq(FlightSeat::getFlightId, flight.getId());
        flight.setTotalSeats(Math.toIntExact(seatMapper.selectCount(seats)));
        flight.setSeatsAvailable(Math.toIntExact(seatMapper.selectCount(seats.eq(FlightSeat::getStatus, "available"))));
        flightMapper.updateById(flight);
    }
}
