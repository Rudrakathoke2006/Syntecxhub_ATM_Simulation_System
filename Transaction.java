package atm;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public class Transaction {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String transactionId;
    private final String accountNumber;
    private final TransactionType type;
    private final double amount;
    private final double balanceBefore;
    private final double balanceAfter;
    private final LocalDateTime timestamp;

    public Transaction(String accountNumber, TransactionType type,
                       double amount, double balanceBefore, double balanceAfter) {
        this.transactionId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.accountNumber = accountNumber;
        this.type = type;
        this.amount = amount;
        this.balanceBefore = balanceBefore;
        this.balanceAfter = balanceAfter;
        this.timestamp = LocalDateTime.now();
    }

    // ── Getters ─────────────────────────────────────────────────────────────────

    public String getTransactionId() { return transactionId; }
    public String getAccountNumber() { return accountNumber; }
    public TransactionType getType() { return type; }
    public double getAmount() { return amount; }
    public double getBalanceBefore() { return balanceBefore; }
    public double getBalanceAfter() { return balanceAfter; }
    public LocalDateTime getTimestamp() { return timestamp; }

    /**
     * Returns a formatted receipt string suitable for console display.
     */
    public String toReceipt(String holderName, String atmLocation) {
        String border   = "╔══════════════════════════════════╗";
        String divider  = "╠══════════════════════════════════╣";
        String footer   = "╚══════════════════════════════════╝";
        String blank    = "║                                  ║";

        String title    = centre("RBU BANK ATM — " + atmLocation, 34);
        String txnLine  = pad("Txn ID : " + transactionId, 34);
        String accLine  = pad("A/C    : " + accountNumber, 34);
        String nameLine = pad("Name   : " + truncate(holderName, 22), 34);
        String typeLine = pad("Type   : " + type.getDisplayName(), 34);
        String amtLine  = type == TransactionType.BALANCE_INQUIRY || type == TransactionType.PIN_CHANGE
                        ? pad("Amount : N/A", 34)
                        : pad(String.format("Amount : \u20b9 %,.2f", amount), 34);
        String balLine  = pad(String.format("Balance: \u20b9 %,.2f", balanceAfter), 34);
        String timeLine = pad("Time   : " + timestamp.format(FORMATTER), 34);
        String thankLine= centre("Thank you for banking with us!", 34);

        return String.join("\n",
                border,
                "║" + title + "║",
                divider,
                "║" + txnLine + "║",
                "║" + accLine + "║",
                "║" + nameLine + "║",
                divider,
                "║" + typeLine + "║",
                "║" + amtLine + "║",
                "║" + balLine + "║",
                "║" + timeLine + "║",
                divider,
                "║" + thankLine + "║",
                footer
        );
    }

    private String pad(String s, int width) {
        if (s.length() >= width) return " " + s.substring(0, width - 2) + " ";
        return " " + s + " ".repeat(width - s.length() - 1);
    }

    private String centre(String s, int width) {
        if (s.length() >= width) return s.substring(0, width);
        int total = width - s.length();
        int left = total / 2;
        int right = total - left;
        return " ".repeat(left) + s + " ".repeat(right);
    }

    private String truncate(String s, int max) {
        return s.length() > max ? s.substring(0, max - 1) + "…" : s;
    }

    @Override
    public String toString() {
        return String.format("[%s] %-18s A/C:%-6s  Amt:%10.2f  Bal:%12.2f  %s",
                transactionId,
                type.getDisplayName(),
                accountNumber,
                amount,
                balanceAfter,
                timestamp.format(FORMATTER));
    }
}
