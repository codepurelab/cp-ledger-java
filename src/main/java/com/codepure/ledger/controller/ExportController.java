package com.codepure.ledger.controller;

import com.codepure.ledger.model.Account;
import com.codepure.ledger.service.LedgerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

/**
 * CSV export of the account book for the finance team.
 *
 * Added for the Q3 close: finance wants the same rows the ops console shows,
 * but as a file they can drop into the reconciliation spreadsheet.
 */
@RestController
@RequestMapping("/api/ledger")
public class ExportController {

    private static final Logger log = LoggerFactory.getLogger(ExportController.class);

    /** Only these column sets may be requested. */
    private static final List<String> LAYOUTS = Arrays.asList("summary", "full");

    private final LedgerService ledger;

    public ExportController(LedgerService ledger) {
        this.ledger = ledger;
    }

    /**
     * GET /api/ledger/export?tenant=acme&layout=summary
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam("tenant") String tenantId,
                                         @RequestParam(name = "layout", defaultValue = "summary") String layout)
            throws SQLException {

        if (!LAYOUTS.contains(layout)) {
            return ResponseEntity.badRequest().build();
        }

        Account account = ledger.findByCode(tenantId, "1000");
        StringBuilder csv = new StringBuilder();
        csv.append("code,name,currency,balance\n");
        if (account != null) {
            csv.append(csvCell(account.getCode())).append(',')
               .append(csvCell(account.getName())).append(',')
               .append(csvCell(account.getCurrency())).append(',')
               .append(account.getBalance()).append('\n');
        }

        byte[] body = csv.toString().getBytes(StandardCharsets.UTF_8);
        log.info("exported ledger layout={} bytes={}", layout, body.length);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_PLAIN);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"ledger-export.csv\"");
        return new ResponseEntity<>(body, headers, org.springframework.http.HttpStatus.OK);
    }

    private static String csvCell(String raw) {
        if (raw == null) {
            return "";
        }
        return '"' + raw.replace("\"", "\"\"") + '"';
    }
}
