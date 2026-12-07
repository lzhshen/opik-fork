package com.opik.enterprise.usage.north.remote;

import com.opik.enterprise.shared.PlatformAdminOnly;
import com.opik.enterprise.usage.north.local.UnsupportedRangeException;
import com.opik.enterprise.usage.north.local.UsageAppService;
import com.opik.enterprise.usage.pl.DailySpans;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The usage queries behind the admin overview and the workspace overview/detail cards (US-ADM-02). */
@RestController
@RequestMapping("/enterprise-api/usage")
class UsageController {

    private final UsageAppService usage;

    UsageController(UsageAppService usage) {
        this.usage = usage;
    }

    @GetMapping("/daily-spans")
    @PlatformAdminOnly
    DailySpans dailySpans(@RequestParam(defaultValue = "30") int days) {
        return usage.dailySpans(days);
    }

    @ExceptionHandler(UnsupportedRangeException.class)
    ResponseEntity<Map<String, String>> unsupportedRange(UnsupportedRangeException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("code", "UNSUPPORTED_RANGE", "message", e.getMessage()));
    }
}
