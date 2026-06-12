package atm;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.EnumMap;

public class Session {

    private static final long SESSION_TIMEOUT_MINUTES = 5;
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Valid state transitions
    private static final Map<SessionState, Set<SessionState>> VALID_TRANSITIONS;

    static {
        VALID_TRANSITIONS = new EnumMap<>(SessionState.class);
        VALID_TRANSITIONS.put(SessionState.IDLE,
                Set.of(SessionState.CARD_INSERTED));
        VALID_TRANSITIONS.put(SessionState.CARD_INSERTED,
                Set.of(SessionState.PIN_ENTRY, SessionState.IDLE));
        VALID_TRANSITIONS.put(SessionState.PIN_ENTRY,
                Set.of(SessionState.AUTHENTICATED, SessionState.CARD_INSERTED, SessionState.LOCKED_OUT));
        VALID_TRANSITIONS.put(SessionState.AUTHENTICATED,
                Set.of(SessionState.TRANSACTION, SessionState.ENDED));
        VALID_TRANSITIONS.put(SessionState.TRANSACTION,
                Set.of(SessionState.TRANSACTION, SessionState.ENDED));
        VALID_TRANSITIONS.put(SessionState.LOCKED_OUT,
                Collections.emptySet());
        VALID_TRANSITIONS.put(SessionState.ENDED,
                Collections.emptySet());
    }

    private final String sessionId;
    private Account account;
    private SessionState currentState;
    private final LocalDateTime startTime;
    private LocalDateTime lastActivityTime;
    private final List<Transaction> transactions;

    public Session() {
        this.sessionId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.currentState = SessionState.IDLE;
        this.startTime = LocalDateTime.now();
        this.lastActivityTime = LocalDateTime.now();
        this.transactions = new ArrayList<>();
    }

    // ── State Machine ────────────────────────────────────────────────────────────

    public void transition(SessionState newState) {
        Set<SessionState> allowed = VALID_TRANSITIONS.getOrDefault(currentState, Collections.emptySet());
        if (!allowed.contains(newState)) {
            throw new ATMException(ATMException.ErrorCode.INVALID_STATE,
                    String.format("Cannot transition from %s to %s.", currentState, newState));
        }
        this.currentState = newState;
        this.lastActivityTime = LocalDateTime.now();
    }

    public SessionState getCurrentState() {
        return currentState;
    }

    // ── Timeout ──────────────────────────────────────────────────────────────────

    public boolean isExpired() {
        if (currentState.isTerminal() || currentState == SessionState.IDLE) return false;
        long minutesInactive = ChronoUnit.MINUTES.between(lastActivityTime, LocalDateTime.now());
        return minutesInactive >= SESSION_TIMEOUT_MINUTES;
    }

    public void refreshActivity() {
        this.lastActivityTime = LocalDateTime.now();
    }

    // ── Transactions ─────────────────────────────────────────────────────────────

    public void addTransaction(Transaction transaction) {
        transactions.add(transaction);
        refreshActivity();
    }

    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }

    // ── Summary ──────────────────────────────────────────────────────────────────

    public void printSessionSummary() {
        System.out.println();
        System.out.println("  ┌─────────────────────────────────────┐");
        System.out.println("  │          SESSION SUMMARY            │");
        System.out.println("  ├─────────────────────────────────────┤");
        System.out.printf ("  │ Session ID : %-23s │%n", sessionId);
        if (account != null) {
            System.out.printf("  │ Account    : %-23s │%n", account.getAccountNumber());
            System.out.printf("  │ Holder     : %-23s │%n", truncate(account.getHolderName(), 23));
        }
        System.out.printf ("  │ Started    : %-23s │%n", startTime.format(FORMATTER));
        System.out.printf ("  │ Ended      : %-23s │%n", LocalDateTime.now().format(FORMATTER));
        System.out.printf ("  │ Txns done  : %-23d │%n", transactions.size());
        System.out.println("  └─────────────────────────────────────┘");
        System.out.println();
    }

    private String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max - 1) + "…" : s;
    }

    // ── Getters / Setters ────────────────────────────────────────────────────────

    public String getSessionId() { return sessionId; }
    public Account getAccount() { return account; }
    public void setAccount(Account account) { this.account = account; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getLastActivityTime() { return lastActivityTime; }
}
