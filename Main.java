package atm;

import java.io.*;
import java.nio.file.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Main {

    // ── Formatting constants ─────────────────────────────────────────────────────
    private static final String RESET  = "\033[0m";
    private static final String BOLD   = "\033[1m";
    private static final String GREEN  = "\033[0;32m";
    private static final String CYAN   = "\033[0;36m";
    private static final String RED    = "\033[0;31m";
    private static final String YELLOW = "\033[0;33m";
    private static final String BLUE   = "\033[0;34m";

    private static ATM atm;
    private static Scanner scanner;
    private static Console console;

    // ── Entry Point ──────────────────────────────────────────────────────────────

    public static void main(String[] args) {
        console = System.console();
        scanner = new Scanner(System.in);

        // Graceful shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println();
            printBanner("  Thank you for using RBU Bank ATM. Goodbye!  ", CYAN);
            if (atm != null && atm.getCurrentSession() != null) {
                atm.ejectCard();
            }
        }));

        // Resolve paths relative to working directory
        String dataDir = resolveDataDir();
        String accountsFile = dataDir + File.separator + "accounts.txt";
        String logFile      = dataDir + File.separator + ".." + File.separator + "logs" + File.separator + "atm_log.txt";

        // Initialise ATM
        atm = new ATM("ATM-NP-001", "NAGPUR", 500_000.0,
                Paths.get(logFile).normalize().toString());

        try {
            atm.loadAccounts(accountsFile);
        } catch (IOException e) {
            printError("Could not load accounts file: " + e.getMessage());
            printError("Expected path: " + accountsFile);
            System.exit(1);
        }

        printWelcomeBanner();
        runMainLoop();
    }

    // ── Main Application Loop ────────────────────────────────────────────────────

    private static void runMainLoop() {
        while (true) {
            try {
                showWelcomeScreen();
            } catch (ExitException e) {
                break;
            } catch (ATMException e) {
                printError(e.getMessage());
            } catch (Exception e) {
                printError("Unexpected error: " + e.getMessage());
            }
        }
    }

    private static void showWelcomeScreen() {
        clearScreen();
        printWelcomeBanner();
        System.out.println();
        System.out.println(CYAN + "  ┌──────────────────────────────────┐" + RESET);
        System.out.println(CYAN + "  │        WELCOME TO RBU BANK       │" + RESET);
        System.out.println(CYAN + "  │       ATM SERVICE — NAGPUR       │" + RESET);
        System.out.println(CYAN + "  └──────────────────────────────────┘" + RESET);
        System.out.println();
        System.out.println("  [1] Insert Card (Enter Account Number)");
        System.out.println("  [0] Exit");
        System.out.println();

        String choice = prompt("  Your choice");
        switch (choice.trim()) {
            case "1" -> doInsertCard();
            case "0" -> throw new ExitException();
            default  -> {
                printError("Invalid choice. Please press 1 or 0.");
                pause();
            }
        }
    }

    // ── Card Insertion & PIN Entry ────────────────────────────────────────────────

    private static void doInsertCard() {
        clearScreen();
        printSectionHeader("CARD INSERTED");
        String accountNumber = prompt("  Enter Account Number").trim().toUpperCase();

        try {
            atm.insertCard(accountNumber);
        } catch (ATMException e) {
            printError(e.getMessage());
            pause();
            return;
        }

        doPINEntry();
    }

    private static void doPINEntry() {
        Account acc = atm.getCurrentSession().getAccount();
        int maxAttempts = 3;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            clearScreen();
            printSectionHeader("PIN ENTRY");
            System.out.printf("  Account : %s%n", acc.getAccountNumber());
            System.out.printf("  Attempt : %d of %d%n%n", attempt, maxAttempts);

            String pin = readPIN("  Enter PIN");
            if (pin == null || pin.isBlank()) {
                printError("PIN cannot be empty.");
                pause();
                continue;
            }

            try {
                boolean ok = atm.verifyPIN(pin);
                if (ok) {
                    printSuccess("  PIN verified successfully.");
                    pause(600);
                    showMainMenu();
                    return;
                } else {
                    int remaining = acc.getRemainingAttempts();
                    printError(String.format("Incorrect PIN. %d attempt(s) remaining.", remaining));
                    pause();
                }
            } catch (ATMException e) {
                printError(e.getMessage());
                pause();
                return;   // Account locked or session issue
            }
        }
        // Should not reach here — locking is handled inside verifyPIN
    }

    // ── Main Menu ────────────────────────────────────────────────────────────────

    private static void showMainMenu() {
        while (true) {
            // Check session expiry before rendering
            if (atm.getCurrentSession().isExpired()) {
                printError("Session expired due to inactivity. Please insert your card again.");
                atm.ejectCard();
                pause();
                return;
            }

            Account acc = atm.getCurrentSession().getAccount();
            clearScreen();
            System.out.println();
            System.out.println(CYAN + "  ╔══════════════════════════════════════╗" + RESET);
            System.out.printf (CYAN + "  ║  Welcome, %-28s║%n" + RESET,
                    truncate(acc.getHolderName(), 27));
            System.out.printf (CYAN + "  ║  A/C: %-33s║%n" + RESET, acc.getAccountNumber());
            System.out.println(CYAN + "  ╠══════════════════════════════════════╣" + RESET);
            System.out.println(CYAN + "  ║  MAIN MENU                           ║" + RESET);
            System.out.println(CYAN + "  ╠══════════════════════════════════════╣" + RESET);
            System.out.println(CYAN + "  ║  [1] Check Balance                   ║" + RESET);
            System.out.println(CYAN + "  ║  [2] Deposit Cash                    ║" + RESET);
            System.out.println(CYAN + "  ║  [3] Withdraw Cash                   ║" + RESET);
            System.out.println(CYAN + "  ║  [4] Change PIN                      ║" + RESET);
            System.out.println(CYAN + "  ║  [5] Transaction History             ║" + RESET);
            System.out.println(CYAN + "  ║  [6] Exit / Eject Card               ║" + RESET);
            System.out.println(CYAN + "  ╚══════════════════════════════════════╝" + RESET);
            System.out.println();

            String choice = prompt("  Select option").trim();

            try {
                switch (choice) {
                    case "1" -> doCheckBalance();
                    case "2" -> doDeposit();
                    case "3" -> doWithdraw();
                    case "4" -> doChangePIN();
                    case "5" -> doTransactionHistory();
                    case "6" -> {
                        atm.ejectCard();
                        pause(800);
                        return;
                    }
                    default  -> {
                        printError("Invalid option. Please choose 1–6.");
                        pause();
                    }
                }
            } catch (ATMException e) {
                printError(e.getMessage());
                if (e.getErrorCode() == ATMException.ErrorCode.SESSION_EXPIRED ||
                    e.getErrorCode() == ATMException.ErrorCode.ACCOUNT_LOCKED) {
                    pause();
                    return;
                }
                pause();
            }
        }
    }

    // ── Operations ────────────────────────────────────────────────────────────────

    private static void doCheckBalance() {
        Transaction txn = atm.checkBalance();
        Account acc = atm.getCurrentSession().getAccount();
        clearScreen();
        printSectionHeader("BALANCE INQUIRY");
        System.out.println();
        System.out.println(txn.toReceipt(acc.getHolderName(), atm.getLocation()));
        System.out.println();
        promptContinue();
    }

    private static void doDeposit() {
        clearScreen();
        printSectionHeader("DEPOSIT CASH");
        double amount = readAmount("  Enter deposit amount (₹)");
        if (amount < 0) return;

        Transaction txn = atm.deposit(amount);
        Account acc = atm.getCurrentSession().getAccount();
        clearScreen();
        printSectionHeader("DEPOSIT RECEIPT");
        System.out.println();
        System.out.println(txn.toReceipt(acc.getHolderName(), atm.getLocation()));
        System.out.println();
        atm.persistAccounts();
        promptContinue();
    }

    private static void doWithdraw() {
        clearScreen();
        printSectionHeader("WITHDRAW CASH");
        System.out.printf("  Max per txn : ₹20,000  |  Multiples of ₹100%n%n");
        double amount = readAmount("  Enter withdrawal amount (₹)");
        if (amount < 0) return;

        Transaction txn = atm.withdraw(amount);
        Account acc = atm.getCurrentSession().getAccount();
        clearScreen();
        printSectionHeader("WITHDRAWAL RECEIPT");
        System.out.println();
        System.out.println(txn.toReceipt(acc.getHolderName(), atm.getLocation()));
        System.out.println();
        atm.persistAccounts();
        promptContinue();
    }

    private static void doChangePIN() {
        clearScreen();
        printSectionHeader("CHANGE PIN");
        String oldPin = readPIN("  Enter current PIN");
        String newPin = readPIN("  Enter new 4-digit PIN");
        String confirm = readPIN("  Confirm new PIN");

        if (newPin == null || !newPin.equals(confirm)) {
            printError("New PINs do not match. Operation cancelled.");
            pause();
            return;
        }

        Transaction txn = atm.changePIN(oldPin, newPin);
        Account acc = atm.getCurrentSession().getAccount();
        clearScreen();
        printSectionHeader("PIN CHANGE RECEIPT");
        System.out.println();
        System.out.println(txn.toReceipt(acc.getHolderName(), atm.getLocation()));
        printSuccess("  Your PIN has been changed successfully.");
        System.out.println();
        promptContinue();
    }

    private static void doTransactionHistory() {
        clearScreen();
        printSectionHeader("TRANSACTION HISTORY — THIS SESSION");
        List<Transaction> txns = atm.getCurrentSession().getTransactions();
        if (txns.isEmpty()) {
            System.out.println(YELLOW + "  No transactions in this session yet." + RESET);
        } else {
            System.out.println();
            System.out.printf("  %-8s  %-18s  %-12s  %-12s  %-21s%n",
                    "TXN ID", "TYPE", "AMOUNT (₹)", "BALANCE (₹)", "TIMESTAMP");
            System.out.println("  " + "─".repeat(79));
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            for (Transaction t : txns) {
                String amt = t.getType() == TransactionType.BALANCE_INQUIRY ||
                             t.getType() == TransactionType.PIN_CHANGE
                             ? "N/A"
                             : String.format("%,.2f", t.getAmount());
                System.out.printf("  %-8s  %-18s  %12s  %12s  %s%n",
                        t.getTransactionId(),
                        t.getType().getDisplayName(),
                        amt,
                        String.format("%,.2f", t.getBalanceAfter()),
                        t.getTimestamp().format(fmt));
            }
        }
        System.out.println();
        promptContinue();
    }

    // ── Input Helpers ─────────────────────────────────────────────────────────────

    private static String prompt(String message) {
        System.out.print(BOLD + message + ": " + RESET);
        return scanner.nextLine();
    }

    private static String readPIN(String message) {
        if (console != null) {
            char[] pinChars = console.readPassword(BOLD + message + " (hidden): " + RESET);
            return pinChars != null ? new String(pinChars) : "";
        } else {
            // Fallback: show asterisks manually
            System.out.print(BOLD + message + ": " + RESET);
            String pin = scanner.nextLine();
            System.out.print("  [" + "*".repeat(Math.min(pin.length(), 4)) + "]");
            System.out.println();
            return pin;
        }
    }

    private static double readAmount(String message) {
        System.out.print(BOLD + message + ": ₹" + RESET);
        String input = scanner.nextLine().trim();
        try {
            // Strip commas if pasted
            input = input.replace(",", "").replace("₹", "").trim();
            double val = Double.parseDouble(input);
            if (val <= 0) {
                printError("Amount must be greater than zero.");
                return -1;
            }
            return val;
        } catch (NumberFormatException e) {
            printError("Invalid amount entered. Please enter a numeric value.");
            return -1;
        }
    }

    private static void promptContinue() {
        System.out.print(CYAN + "  Press ENTER to return to menu..." + RESET);
        scanner.nextLine();
    }

    // ── Display Helpers ───────────────────────────────────────────────────────────

    private static void clearScreen() {
        try {
            if (System.getProperty("os.name").contains("Windows")) {
                new ProcessBuilder("cmd", "/c", "cls")
                        .inheritIO().start().waitFor();
            } else {
                System.out.print("\033[H\033[2J");
                System.out.flush();
            }
        } catch (Exception ignored) {
            System.out.println("\n\n");
        }
    }

    private static void printWelcomeBanner() {
        System.out.println();
        System.out.println(BOLD + BLUE +
                "  ██████╗ ██████╗ ██╗   ██╗    ██████╗  █████╗ ███╗   ██╗██╗  ██╗" + RESET);
        System.out.println(BOLD + BLUE +
                "  ██╔══██╗██╔══██╗██║   ██║    ██╔══██╗██╔══██╗████╗  ██║██║ ██╔╝" + RESET);
        System.out.println(BOLD + BLUE +
                "  ██████╔╝██████╔╝██║   ██║    ██████╔╝███████║██╔██╗ ██║█████╔╝ " + RESET);
        System.out.println(BOLD + BLUE +
                "  ██╔══██╗██╔══██╗██║   ██║    ██╔══██╗██╔══██║██║╚██╗██║██╔═██╗ " + RESET);
        System.out.println(BOLD + BLUE +
                "  ██║  ██║██████╔╝╚██████╔╝    ██████╔╝██║  ██║██║ ╚████║██║  ██╗" + RESET);
        System.out.println(BOLD + BLUE +
                "  ╚═╝  ╚═╝╚═════╝  ╚═════╝     ╚═════╝ ╚═╝  ╚═╝╚═╝  ╚═══╝╚═╝  ╚═╝" + RESET);
        System.out.println();
        System.out.println(CYAN +
                "              Rajiv Bhatia University — ATM Simulation v1.0" + RESET);
        System.out.println(CYAN +
                "                     Nagpur Branch  |  24x7 Service" + RESET);
        System.out.println();
    }

    private static void printSectionHeader(String title) {
        System.out.println();
        System.out.println(BOLD + YELLOW + "  ▌ " + title + RESET);
        System.out.println(YELLOW + "  " + "─".repeat(title.length() + 4) + RESET);
        System.out.println();
    }

    private static void printBanner(String msg, String color) {
        int w = msg.length() + 4;
        System.out.println(color + "  ┌" + "─".repeat(w) + "┐" + RESET);
        System.out.println(color + "  │  " + msg + "  │" + RESET);
        System.out.println(color + "  └" + "─".repeat(w) + "┘" + RESET);
    }

    private static void printError(String msg) {
        System.out.println();
        System.out.println(RED + "  ✖  " + msg + RESET);
    }

    private static void printSuccess(String msg) {
        System.out.println();
        System.out.println(GREEN + "  ✔  " + msg + RESET);
    }

    private static void pause() {
        try { Thread.sleep(1500); } catch (InterruptedException ignored) {}
    }

    private static void pause(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }

    private static String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max - 1) + "…" : s;
    }

    // ── Path Resolution ───────────────────────────────────────────────────────────

    private static String resolveDataDir() {
        // If run from project root via run.sh, cwd is ATM_Simulation_System/
        Path cwd = Paths.get(System.getProperty("user.dir"));
        Path candidate = cwd.resolve("data");
        if (Files.isDirectory(candidate)) {
            return candidate.toString();
        }
        // Fallback: one level up (in case run from ATM_Simulation_System/out)
        candidate = cwd.getParent().resolve("data");
        if (Files.isDirectory(candidate)) {
            return candidate.toString();
        }
        return cwd.resolve("data").toString();
    }

    // ── Exit Sentinel ─────────────────────────────────────────────────────────────

    private static class ExitException extends RuntimeException {
        ExitException() { super(null, null, true, false); }
    }
}
