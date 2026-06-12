package atm;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Represents a bank account stored in the ATM system.
 *
 * Seed hashes (for accounts.txt generation):
 *   hashPIN("1234") = 03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4
 *   hashPIN("5678") = ef797c8118f02dfb649607dd5d3f8c7623048c9c063d532cc95c5ed7a898a64f
 *   hashPIN("9999") = 1d7f7abc18fcb43975065399b5d2e2e6f1947534bf70e4a78f1cef14b4e7e7e9
 *   hashPIN("1111") = 0ffe1abd1a08215353c233d6e009613e95eec4253832a761af28ff37ac5a150c
 *   hashPIN("0000") = 9af15b336e6a9619928537df30b2e6a2376569fcf9d7e773eccede65606529a0
 */
public class Account {

    private static final int MAX_FAILED_ATTEMPTS = 3;

    private final String accountNumber;
    private final String holderName;
    private String pinHash;
    private double balance;
    private boolean isLocked;
    private int failedAttempts;

    public Account(String accountNumber, String holderName, String pinHash,
                   double balance, boolean isLocked) {
        this.accountNumber = accountNumber;
        this.holderName = holderName;
        this.pinHash = pinHash;
        this.balance = balance;
        this.isLocked = isLocked;
        this.failedAttempts = 0;
    }

    // ── PIN Utilities ───────────────────────────────────────────────────────────

    /**
     * Hashes a plain-text PIN using SHA-256.
     */
    public static String hashPIN(String plainPin) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(plainPin.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available on this JVM.", e);
        }
    }

    /**
     * Verifies a plain-text PIN against the stored hash.
     * Increments failedAttempts on mismatch and locks account after MAX_FAILED_ATTEMPTS.
     *
     * @return true if PIN matches
     */
    public boolean verifyPIN(String plainPin) {
        if (isLocked) {
            throw new ATMException(ATMException.ErrorCode.ACCOUNT_LOCKED);
        }
        boolean match = hashPIN(plainPin).equals(this.pinHash);
        if (match) {
            resetAttempts();
        } else {
            failedAttempts++;
            if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
                lock();
            }
        }
        return match;
    }

    // ── Financial Operations ────────────────────────────────────────────────────

    public synchronized void deposit(double amount) {
        if (amount <= 0) {
            throw new ATMException(ATMException.ErrorCode.INVALID_AMOUNT,
                    "Deposit amount must be greater than zero.");
        }
        this.balance += amount;
    }

    public synchronized void withdraw(double amount) {
        if (amount <= 0) {
            throw new ATMException(ATMException.ErrorCode.INVALID_AMOUNT,
                    "Withdrawal amount must be greater than zero.");
        }
        if (amount > this.balance) {
            throw new ATMException(ATMException.ErrorCode.INSUFFICIENT_FUNDS);
        }
        this.balance -= amount;
    }

    public double getBalance() {
        return balance;
    }

    // ── Lock / Unlock ───────────────────────────────────────────────────────────

    public void lock() {
        this.isLocked = true;
    }

    public boolean isLocked() {
        return isLocked;
    }

    public void resetAttempts() {
        this.failedAttempts = 0;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    public int getRemainingAttempts() {
        return MAX_FAILED_ATTEMPTS - failedAttempts;
    }

    // ── PIN Change ──────────────────────────────────────────────────────────────

    public void updatePINHash(String newPinHash) {
        this.pinHash = newPinHash;
    }

    // ── Getters ─────────────────────────────────────────────────────────────────

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getHolderName() {
        return holderName;
    }

    public String getPinHash() {
        return pinHash;
    }

    @Override
    public String toString() {
        return String.format("Account[%s | %s | Balance: %.2f | Locked: %s]",
                accountNumber, holderName, balance, isLocked);
    }
}
