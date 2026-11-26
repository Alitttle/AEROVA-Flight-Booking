package com.flightbooking.controller;

import com.flightbooking.common.R;
import com.flightbooking.config.DemoDataInitializer;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Profile("demo")
@RequiredArgsConstructor
public class DemoController {
    private final ApplicationAvailability availability;

    @GetMapping("/api/flights/demo")
    public R<Map<String, String>> demoFlightSearch() {
        if (availability.getReadinessState() != ReadinessState.ACCEPTING_TRAFFIC) {
            return R.fail(503, "演示航班正在准备，请稍后重试");
        }
        return R.ok(Map.of(
                "departure", DemoDataInitializer.DEPARTURE,
                "destination", DemoDataInitializer.DESTINATION,
                "date", DemoDataInitializer.demoDate().toString()));
    }
}
