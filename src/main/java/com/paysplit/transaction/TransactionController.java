package com.paysplit.transaction;

import com.paysplit.audit.AuditService;
import com.paysplit.common.ApiException;
import com.paysplit.common.PageResponse;
import com.paysplit.ledger.LedgerAccounts;
import com.paysplit.ledger.LedgerService;
import com.paysplit.security.CurrentUser;
import com.paysplit.user.User;
import com.paysplit.user.UserRepository;
import com.paysplit.wallet.WalletRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "History", description = "Transaction history with filters, receipts and CSV/PDF statements")
public class TransactionController {

    private final TransactionRepository repository;
    private final UserRepository users;
    private final WalletRepository wallets;
    private final LedgerAccounts accounts;
    private final LedgerService ledger;
    private final DocumentRenderer renderer;
    private final AuditService audit;
    private final Clock clock;

    public TransactionController(TransactionRepository repository, UserRepository users, WalletRepository wallets,
                                 LedgerAccounts accounts, LedgerService ledger, DocumentRenderer renderer,
                                 AuditService audit, Clock clock) {
        this.repository = repository;
        this.users = users;
        this.wallets = wallets;
        this.accounts = accounts;
        this.ledger = ledger;
        this.renderer = renderer;
        this.audit = audit;
        this.clock = clock;
    }

    @GetMapping("/transactions")
    @Operation(summary = "Paginated, filterable history (type, status, direction, date range, text search)")
    public PageResponse<TransactionView> list(
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) Direction direction,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Long userId = CurrentUser.id();
        ZoneId zone = ZoneId.of(users.findById(userId).orElseThrow().getTimezone());
        Specification<Transaction> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("userId"), userId));
            if (type != null) p.add(cb.equal(root.get("type"), type));
            if (status != null) p.add(cb.equal(root.get("status"), status));
            if (direction != null) p.add(cb.equal(root.get("direction"), direction));
            if (from != null) p.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay(zone).toInstant()));
            if (to != null) p.add(cb.lessThan(root.get("createdAt"), to.plusDays(1).atStartOfDay(zone).toInstant()));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase().replace("%", "\\%").replace("_", "\\_") + "%";
                p.add(cb.or(cb.like(cb.lower(root.get("description")), like),
                        cb.like(cb.lower(root.get("reference")), like),
                        cb.like(cb.lower(cb.coalesce(root.get("counterparty"), "")), like)));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
        var pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 100), Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return PageResponse.of(repository.findAll(spec, pageable), TransactionView::from);
    }

    @GetMapping("/transactions/{id}")
    @Operation(summary = "Transaction detail")
    public TransactionView get(@PathVariable Long id) {
        return TransactionView.from(owned(id));
    }

    @GetMapping(value = "/transactions/{id}/receipt", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Download a PDF receipt")
    public ResponseEntity<byte[]> receipt(@PathVariable Long id) {
        Transaction t = owned(id);
        User user = users.findById(t.getUserId()).orElseThrow();
        return file(renderer.receiptPdf(user, t), "receipt-" + t.getReference() + ".pdf", MediaType.APPLICATION_PDF);
    }

    @GetMapping("/statements")
    @Transactional  // read-write: it writes an audit entry
    @Operation(summary = "Download a statement for a date range as CSV or PDF (format=csv|pdf)")
    public ResponseEntity<byte[]> statement(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "csv") String format) {
        if (to.isBefore(from) || from.plusYears(1).isBefore(to)) {
            throw ApiException.badRequest("INVALID_RANGE", "Use a range of at most one year with from <= to");
        }
        User user = users.findById(CurrentUser.id()).orElseThrow();
        ZoneId zone = ZoneId.of(user.getTimezone());
        Instant start = from.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();
        List<Transaction> rows = repository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(user.getId(), start, end);
        audit.record(user.getId(), "STATEMENT_DOWNLOADED", "USER", user.getId(), format + " " + from + ".." + to);
        String base = "paysplit-statement-" + from + "-to-" + to;
        if ("pdf".equalsIgnoreCase(format)) {
            long salary = ledger.balance(accounts.userSalary(user.getId(), user.getCurrency()));
            long walletsTotal = wallets.findByUserIdAndActiveTrueOrderByCreatedAtAsc(user.getId()).stream()
                    .mapToLong(w -> ledger.balance(accounts.wallet(user.getId(), w.getId(), w.getCurrency()))).sum();
            return file(renderer.statementPdf(user, rows, start, end, salary, walletsTotal), base + ".pdf", MediaType.APPLICATION_PDF);
        }
        return file(renderer.statementCsv(rows, zone), base + ".csv", new MediaType("text", "csv"));
    }

    private Transaction owned(Long id) {
        return repository.findByIdAndUserId(id, CurrentUser.id()).orElseThrow(() -> ApiException.notFound("Transaction"));
    }

    private static ResponseEntity<byte[]> file(byte[] body, String name, MediaType type) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .contentType(type)
                .body(body);
    }
}
