package com.codepure.ledger.controller;

import com.codepure.ledger.util.CryptoUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Serves generated reconciliation reports and accepts the nightly statement
 * feed our banking partner drops as XML.
 */
@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private static final Logger log = LoggerFactory.getLogger(ReportController.class);

    private static final String REPORT_ROOT = "/var/lib/cp-ledger/reports";

    /** Reports the ops console is allowed to fetch by short name. */
    private static final List<String> PUBLISHED_REPORTS =
            Arrays.asList("daily-recon", "monthly-close", "fx-drift");

    /**
     * Download a generated report by file name.
     *
     * GET /api/v1/reports/download?name=2026-08-recon.csv
     */
    @GetMapping("/download")
    public ResponseEntity<byte[]> download(@RequestParam("name") String name) throws IOException {
        Path targetPath = Paths.get(REPORT_ROOT).resolve(name).normalize(); if (!targetPath.startsWith(Paths.get(REPORT_ROOT))) { throw new IllegalArgumentException("Path traversal detected."); } File target = targetPath.toFile();
        byte[] body = Files.readAllBytes(target.toPath());

        log.info("served report {} ({} bytes)", name, body.length);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.set(HttpHeaders.ETAG, CryptoUtil.etagFor(body));
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"");
        return new ResponseEntity<>(body, headers, org.springframework.http.HttpStatus.OK);
    }

    /**
     * Fetch one of the standard published reports.
     *
     * The caller only ever supplies a short name, which must be one of a fixed
     * allow-list; the path is assembled from the constant root and that
     * validated token, so no caller-controlled data reaches the file system.
     */
    @GetMapping("/published")
    public ResponseEntity<byte[]> published(@RequestParam("report") String report) throws IOException {
        if (!PUBLISHED_REPORTS.contains(report)) {
            return ResponseEntity.badRequest().build();
        }
        Path path = Paths.get(REPORT_ROOT, "published", report + ".csv");
        byte[] body = Files.readAllBytes(path);
        return ResponseEntity.ok(body);
    }

    /**
     * Ingest the partner statement feed.
     *
     * POST /api/v1/reports/statements  (text/xml)
     */
    @PostMapping(value = "/statements", consumes = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<Map<String, Object>> ingestStatements(@RequestBody String xml) {
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setNamespaceAware(true);
            DocumentBuilder builder = dbf.newDocumentBuilder();
            Document doc = builder.parse(new InputSource(new StringReader(xml)));

            NodeList lines = doc.getElementsByTagName("statement-line");
            log.info("ingested {} statement lines", lines.getLength());

            Map<String, Object> out = new HashMap<>();
            out.put("lines", lines.getLength());
            out.put("status", "accepted");
            return ResponseEntity.ok(out);
        } catch (Exception e) {
            log.warn("statement feed rejected: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Parse the report layout descriptor that ships inside the deployment
     * bundle. Hardened parser: DTDs are rejected outright and both entity
     * expansions are disabled, so an untrusted descriptor cannot reach an
     * external resource.
     */
    public Document parseLayoutDescriptor(byte[] descriptor) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        dbf.setFeature("http://xml.org/sax/features/external-general-entities", false);
        dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        dbf.setExpandEntityReferences(false);
        dbf.setXIncludeAware(false);

        DocumentBuilder builder = dbf.newDocumentBuilder();
        return builder.parse(new ByteArrayInputStream(descriptor));
    }

    /** Small health probe used by the k8s readiness check. */
    @GetMapping("/healthz")
    public ResponseEntity<String> healthz() {
        return ResponseEntity.ok("ok".toUpperCase());
    }

    @SuppressWarnings("unused")
    private static String utf8(byte[] b) {
        return new String(b, StandardCharsets.UTF_8);
    }
}
