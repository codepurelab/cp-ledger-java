package com.codepure.ledger.controller;

import com.codepure.ledger.model.Account;
import com.codepure.ledger.service.LedgerService;
import com.codepure.ledger.util.CryptoUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private static final Logger log = LoggerFactory.getLogger(AccountController.class);

    private final LedgerService ledger;

    public AccountController(LedgerService ledger) {
        this.ledger = ledger;
    }

    /**
     * Type-ahead search used by the ops console account picker.
     *
     * GET /api/v1/accounts/search?tenant=acme&q=receiv
     */
    @GetMapping("/search")
    public ResponseEntity<List<Account>> search(@RequestParam("tenant") String tenantId,
                                                @RequestParam("q") String query) throws SQLException {
        log.debug("account search tenant={} q={}", tenantId, query);
        List<Account> results = ledger.searchAccounts(tenantId, query);
        return ResponseEntity.ok(results);
    }

    /** Exact lookup by account code. */
    @GetMapping("/{code}")
    public ResponseEntity<Account> byCode(@RequestParam("tenant") String tenantId,
                                          @PathVariable("code") String code) throws SQLException {
        Account account = ledger.findByCode(tenantId, code);
        if (account == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(account);
    }

    /** Post a balanced entry between two accounts. */
    @PostMapping("/entries")
    public ResponseEntity<Map<String, String>> postEntry(@RequestHeader(CryptoUtil.SECRET_KEY_HEADER_NAME) String signature,
                                                         @RequestBody Map<String, String> body) throws SQLException {

        String canonical = body.get("tenant") + "|" + body.get("debit") + "|"
                + body.get("credit") + "|" + body.get("amount");

        if (!CryptoUtil.signaturesMatch(signature, CryptoUtil.signRequest(canonical))) {
            return ResponseEntity.status(401).body(error("bad signature"));
        }

        ledger.postEntry(
                body.get("tenant"),
                body.get("debit"),
                body.get("credit"),
                new BigDecimal(body.get("amount")),
                body.getOrDefault("memo", ""));

        return ResponseEntity.ok(ok("posted"));
    }

    /** Rotate an operator password. */
    @PostMapping("/operators/password")
    public ResponseEntity<Map<String, String>> rotatePassword(@RequestBody Map<String, String> body) {
        String salt = CryptoUtil.newSalt();
        String hashed = CryptoUtil.hashPassword(body.get("password"), salt);
        log.info("rotated password for operator={}", body.get("operator"));
        Map<String, String> out = new HashMap<>();
        out.put("salt", salt);
        out.put("hash", hashed);
        return ResponseEntity.ok(out);
    }

    private static Map<String, String> error(String message) {
        Map<String, String> m = new HashMap<>();
        m.put("error", message);
        return m;
    }

    private static Map<String, String> ok(String message) {
        Map<String, String> m = new HashMap<>();
        m.put("status", message);
        return m;
    }
}
