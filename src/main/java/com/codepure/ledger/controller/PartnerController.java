package com.codepure.ledger.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Pulls the daily statement bundle from a configured partner endpoint.
 */
@RestController
@RequestMapping("/api/ledger/partner")
public class PartnerController {

    private static final Logger log = LoggerFactory.getLogger(PartnerController.class);

    /**
     * Fixed partner feed endpoints, keyed by partner id. The caller selects a
     * partner by id only; the URL is NEVER taken from caller input, so an
     * attacker cannot point the fetch at an internal host (prevents SSRF /
     * CWE-918). To onboard a partner, add an entry here (reviewed in code).
     */
    private static final Map<String, String> PARTNER_FEEDS = Map.of(
            "northbank", "https://statements.northbank.example/statements/today",
            "southtrust", "https://feeds.southtrust.example/daily");

    /**
     * GET /api/ledger/partner/fetch?partner=northbank
     */
    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> fetchFeed(@RequestParam("partner") String partner) throws IOException {
        String feed = PARTNER_FEEDS.get(partner);
        if (feed == null) {
            Map<String, Object> err = new HashMap<>();
            err.put("error", "unknown partner id");
            return ResponseEntity.badRequest().body(err);
        }

        URL url = new URL(feed);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(4000);
        conn.setReadTimeout(8000);

        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try (InputStream in = conn.getInputStream()) {
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) {
                buf.write(chunk, 0, n);
            }
        }

        String payload = new String(buf.toByteArray(), StandardCharsets.UTF_8);
        log.info("pulled partner feed for {} ({} bytes)", partner, payload.length());

        Map<String, Object> out = new HashMap<>();
        out.put("partner", partner);
        out.put("status", conn.getResponseCode());
        out.put("body", payload);
        return ResponseEntity.ok(out);
    }
}
