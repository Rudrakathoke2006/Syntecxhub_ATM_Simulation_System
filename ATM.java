package atm;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class ATM {

    private static final double MAX_WITHDRAWAL = 20_000.0;
    private static final double WITHDRAWAL_MULTIPLE = 100.0;
    private static final DateTimeFormatter LOG_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String atmId;
    private final String location;
    private double cashAvailable;
    private final Map<String, Account> accounts;
    private Session currentSession;
    private final List<Transaction> transactionHistory;
    private final String logFilePath;
    private String dataFilePath;

    public ATM(String atmId, String location, double initialCash, String logFilePath) {
        this.atmId = atmId;
        this.location = location;
        this.cashAvailable = initialCash;
        this.accounts = new LinkedHashMap<>();
        this.transactionHistory = new ArrayList<>();
        this.logFilePath = logFilePath;
        this.dataFilePath = null;
        this.currentSession = new Session(); // starts in IDLE
    }

    // ── Account Loading ──────────────────────────────────────────────────────────

    /**
     * Reads accounts from a pipe-delimited file.
     * Format: accountNumber|pinHash|holderName|balance|isLocked
     */
    public void loadAccounts(String filePath) throws IOException {
        this.dataFilePath = filePath;
        List<String> lines = Files.readAllLines(Paths.get(filePath));
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] parts = line.split("\\|");
            if (parts.length < 5) continue;
            String accNum   = parts[0].trim();
            String pinHash  = parts[1].trim();
            String name     = parts[2].trim();
            double balance  = Double.parseDouble(parts[3].trim());
            boolean locked  = Boolean.parseBoolean(parts[4].trim());
            accounts.put(accNum, new Account(accNum, name, pinHash, balance, locked));
        }
        System.out.printf("  [ATM] Loaded %d account(s) from %s%n", accounts.size(), filePath);
    }

    // ── Card / Session ────────────────────────────────────────────────────────────

    public void insertCard(String accountNumber) {
        checkSessionExpiry();
        Account acc = accounts.get(accountNumber.toUpperCase());
        if (acc == null) {
            throw new ATMException(ATMException.ErrorCode.ACCOUNT_NOT_FOUND);
        }
        if (acc.isLocked()) {
            throw new ATMException(ATMException.ErrorCode.ACCOUNT_LOCKED);
        }
        currentSession.transition(SessionState.CARD_INSERTED);
        currentSession.setAccount(acc);
        currentSession.transition(SessionState.PIN_ENTRY);
    }

    /**
     * Verifies PIN; returns true on success, false on mismatch.
     * Throws ATMException if account becomes locked.
     */
    public boolean verifyPIN(String plainPin) {
        checkSessionExpiry();
        requireState(SessionState.PIN_ENTRY);
        Account acc = currentSession.getAccount();

        boolean ok = acc.verifyPIN(plainPin);   // verifyPIN handles locking internally
        if (acc.isLocked()) {
            currentSession.transition(SessionState.LOCKED_OUT);
            logEvent("ACCOUNT LOCKED — " + acc.getAccountNumber());
            throw new ATMException(ATMException.ErrorCode.ACCOUNT_LOCKED);
        }
        if (ok) {
            currentSession.transition(SessionState.AUTHENTICATED);
            currentSession.transition(SessionState.TRANSACTION);
            logEvent("LOGIN OK — " + acc.getAccountNumber());
        }
        return ok;
    }

    // ── Core Operations ──────────────────────────────────────────────────────────

    public Transaction checkBalance() {
        checkSessionExpiry();
        requireState(SessionState.TRANSACTION);
        Account acc = currentSession.getAccount();
        double bal = acc.getBalance();
        Transaction txn = new Transaction(acc.getAccountNumber(),
                TransactionType.BALANCE_INQUIRY, 0, bal, bal);
        currentSession.addTransaction(txn);
        transactionHistory.add(txn);
        logTransaction(txn);
        return txn;
    }

    public Transaction deposit(double amount) {
        checkSessionExpiry();
        requireState(SessionState.TRANSACTION);
        if (amount <= 0) {
            throw new ATMException(ATMException.ErrorCode.INVALID_AMOUNT,
                    "Deposit amount must be greater than ₹0.");
        }
        Account acc = currentSession.getAccount();
        double before = acc.getBalance();
        acc.deposit(amount);
        cashAvailable += amount;
        Transaction txn = new Transaction(acc.getAccountNumber(),
                TransactionType.DEPOSIT, amount, before, acc.getBalance());
        currentSession.addTransaction(txn);
        transactionHistory.add(txn);
        logTransaction(txn);
        return txn;
    }

    public Transaction withdraw(double amount) {
        checkSessionExpiry();
        requireState(SessionState.TRANSACTION);

        if (amount <= 0 || amount % WITHDRAWAL_MULTIPLE != 0) {
            throw new ATMException(ATMException.ErrorCode.INVALID_AMOUNT,
                    String.format("Amount must be a positive multiple of ₹%.0f.", WITHDRAWAL_MULTIPLE));
        }
        if (amount > MAX_WITHDRAWAL) {
            throw new ATMException(ATMException.ErrorCode.INVALID_AMOUNT,
                    String.format("Maximum withdrawal per transaction is ₹%,.0f.", MAX_WITHDRAWAL));
        }
        if (amount > cashAvailable) {
            throw new ATMException(ATMException.ErrorCode.ATM_CASH_LOW);
        }

        Account acc = currentSession.getAccount();
        double before = acc.getBalance();
        acc.withdraw(amount);       // throws INSUFFICIENT_FUNDS if needed
        cashAvailable -= amount;

        Transaction txn = new Transaction(acc.getAccountNumber(),
                TransactionType.WITHDRAWAL, amount, before, acc.getBalance());
        currentSession.addTransaction(txn);
        transactionHistory.add(txn);
        logTransaction(txn);
        return txn;
    }

    public Transaction changePIN(String oldPin, String newPin) {
        checkSessionExpiry();
        requireState(SessionState.TRANSACTION);

        Account acc = currentSession.getAccount();

        // Validate old PIN
        if (!Account.hashPIN(oldPin).equals(acc.getPinHash())) {
            throw new ATMException(ATMException.ErrorCode.INVALID_PIN,
                    "Current PIN is incorrect.");
        }
        // Validate new PIN: must be exactly 4 digits
        if (newPin == null || !newPin.matches("\\d{4}")) {
            throw new ATMException(ATMException.ErrorCode.INVALID_AMOUNT,
                    "New PIN must be exactly 4 numeric digits.");
        }
        if (newPin.equals(oldPin)) {
            throw new ATMException(ATMException.ErrorCode.INVALID_AMOUNT,
                    "New PIN must be different from the current PIN.");
        }

        acc.updatePINHash(Account.hashPIN(newPin));
        // Persist updated hash to accounts file
        persistAccounts();

        double bal = acc.getBalance();
        Transaction txn = new Transaction(acc.getAccountNumber(),
                TransactionType.PIN_CHANGE, 0, bal, bal);
        currentSession.addTransaction(txn);
        transactionHistory.add(txn);
        logTransaction(txn);
        return txn;
    }

    public void ejectCard() {
        if (!currentSession.getCurrentState().isTerminal()) {
            try {
                currentSession.transition(SessionState.ENDED);
            } catch (ATMException ignored) {
                // best-effort transition
            }
        }
        currentSession.printSessionSummary();
        logEvent("SESSION ENDED — " +
                (currentSession.getAccount() != null
                        ? currentSession.getAccount().getAccountNumber()
                        : "NO ACCOUNT"));
        currentSession = new Session();   // reset to fresh IDLE session
    }

    // ── Session Helpers ──────────────────────────────────────────────────────────

    private void checkSessionExpiry() {
        if (currentSession.isExpired()) {
            ejectCard();
            throw new ATMException(ATMException.ErrorCode.SESSION_EXPIRED);
        }
    }

    private void requireState(SessionState expected) {
        if (currentSession.getCurrentState() != expected) {
            throw new ATMException(ATMException.ErrorCode.INVALID_STATE,
                    "This operation requires state " + expected +
                    " but current state is " + currentSession.getCurrentState() + ".");
        }
    }

    // ── Persistence ──────────────────────────────────────────────────────────────

    /**
     * Rewrites accounts.txt with current in-memory state (e.g., after PIN change or lock).
     */
    void persistAccounts() {
        String accountsFile = (dataFilePath != null)
                ? dataFilePath
                : logFilePath.replace("logs/atm_log.txt", "data/accounts.txt");
        try (PrintWriter pw = new PrintWriter(new FileWriter(accountsFile, false))) {
            pw.println("# accountNumber|pinHash|holderName|balance|isLocked");
            for (Account acc : accounts.values()) {
                pw.printf("%s|%s|%s|%.2f|%b%n",
                        acc.getAccountNumber(),
                        acc.getPinHash(),
                        acc.getHolderName(),
                        acc.getBalance(),
                        acc.isLocked());
            }
        } catch (IOException e) {
            // Non-fatal — just log
            logEvent("WARN: Could not persist accounts — " + e.getMessage());
        }
    }

    // ── Logging ──────────────────────────────────────────────────────────────────

    public void logTransaction(Transaction txn) {
        logEvent(txn.toString());
    }

    private void logEvent(String message) {
        try {
            Path logPath = Paths.get(logFilePath);
            Files.createDirectories(logPath.getParent());
            String entry = String.format("[%s] %s%n",
                    LocalDateTime.now().format(LOG_FORMATTER), message);
            Files.writeString(logPath, entry,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            // Silent — logging must never crash the application
        }
    }

    // ── Getters ──────────────────────────────────────────────────────────────────

    public String getAtmId() { return atmId; }
    public String getLocation() { return location; }
    public double getCashAvailable() { return cashAvailable; }
    public Session getCurrentSession() { return currentSession; }
    public List<Transaction> getTransactionHistory() { return Collections.unmodifiableList(transactionHistory); }
    public Map<String, Account> getAccounts() { return Collections.unmodifiableMap(accounts); }
}
