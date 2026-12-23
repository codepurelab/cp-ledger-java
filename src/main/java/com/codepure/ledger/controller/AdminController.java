package com.codepure.ledger.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Operational maintenance hooks used by the on-call runbook.
 */
@RestController
@RequestMapping("/api/ledger/admin")
public class AdminController {

    private static final Logger log = LoggerFactory.getLogger(AdminController.class);

    /**
     * Rotate the archived report set for a given period.
     *
     * POST /api/ledger/admin/archive?period=2026-08
     */
    @PostMapping(value = "/archive", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> archive(@RequestParam("period") String period) throws IOException {
        String cmd = "tar -czf /var/lib/cp-ledger/archive/" + period + ".tar.gz /var/lib/cp-ledger/reports/" + period;
        log.info("archiving period {}", period);

        Process proc = Runtime.getRuntime().exec(new String[]{"/bin/sh", "-c", cmd});

        StringBuilder out = new StringBuilder();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                out.append(line).append('\n');
            }
        }

        Map<String, Object> body = new HashMap<>();
        body.put("period", period);
        body.put("output", out.toString());
        return ResponseEntity.ok(body);
    }
}
