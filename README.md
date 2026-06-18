# 🏦 RBU Bank ATM Simulation System

A **production-quality, CLI-based ATM simulation** written in pure Java (no external libraries).  
Designed as a showcase project featuring a real state machine, SHA-256 PIN security, session timeouts, structured logging, and a rich ANSI-coloured terminal UI.

---

## 📦 Project Structure

```
ATM_Simulation_System/
├── src/
│   └── atm/
│       ├── Main.java            ← CLI driver & ANSI UI
│       ├── ATM.java             ← Core ATM engine & business logic
│       ├── Account.java         ← Account model + SHA-256 PIN hashing
│       ├── Session.java         ← State machine + timeout management
│       ├── Transaction.java     ← Immutable transaction record + receipt
│       ├── TransactionType.java ← Enum: DEPOSIT, WITHDRAWAL, BALANCE_INQUIRY, PIN_CHANGE
│       ├── SessionState.java    ← Enum: IDLE → … → ENDED / LOCKED_OUT
│       └── ATMException.java    ← Typed exception with ErrorCode enum
├── data/
│   └── accounts.txt             ← Pipe-delimited seed data (SHA-256 PINs)
├── logs/
│   └── atm_log.txt              ← Append-only transaction + event log
├── out/                         ← Compiled .class files (generated)
├── README.md
└── run.sh                       ← One-shot build & run script
```

---

## ⚡ Quick Start

### Prerequisites
- **Java 11+** (`java -version` to verify)
- Windows: Command Prompt or PowerShell
- Linux/macOS: any terminal, or Git Bash on Windows

### Build & Run

**Windows (recommended):**
```bat
run.bat
```

**Linux / macOS / Git Bash:**
```bash
bash run.sh
```

### Manual compile & run

**Windows:**
```bat
mkdir out
javac -d out -encoding UTF-8 src\atm\*.java
java -cp out -Dfile.encoding=UTF-8 -Duser.dir=%CD% atm.Main
```

**Linux / macOS:**
```bash
mkdir -p out
javac -d out -encoding UTF-8 src/atm/*.java
java -cp out -Dfile.encoding=UTF-8 -Duser.dir=$(pwd) atm.Main
```

---

## 🔐 Dummy Account Credentials

| Account  | Holder Name   | PIN  | Balance (₹)   |
|----------|---------------|------|---------------|
| ACC001   | Rudra Sharma  | 1234 | 50,000.00     |
| ACC002   | Samruddhi S   | 5678 | 75,000.00     |
| ACC003   | Esha Ghosh    | 9999 | 30,000.00     |
| ACC004   | Samrudhi M    | 1111 | 1,20,000.00   |
| ACC005   | Test User     | 0000 | 1,000.00      |

> PINs are stored as **SHA-256 hex digests** — never in plain text.

---

## 🖥️ Sample Session Walkthrough

```
  Welcome Screen
  ──────────────
  [1] Insert Card   →  type: 1
  Enter Account Number  →  ACC001
  Enter PIN (hidden)    →  1234    ← masked with Console.readPassword()

  Main Menu
  ─────────
  [1] Check Balance         → shows receipt box
  [2] Deposit Cash          → enter amount, get receipt
  [3] Withdraw Cash         → multiples of ₹100, max ₹20,000/txn
  [4] Change PIN            → verify old, enter+confirm new
  [5] Transaction History   → table of all txns this session
  [6] Exit / Eject Card     → prints session summary
```

### Sample Receipt Output
```
╔══════════════════════════════════════╗
║       RBU BANK ATM — NAGPUR         ║
╠══════════════════════════════════════╣
║ Txn ID : A3F9C201                   ║
║ A/C    : ACC001                     ║
║ Name   : Rudra Sharma               ║
╠══════════════════════════════════════╣
║ Type   : Withdrawal                 ║
║ Amount : ₹ 2,000.00                 ║
║ Balance: ₹ 48,000.00                ║
║ Time   : 2026-06-10 14:32:11        ║
╠══════════════════════════════════════╣
║     Thank you for banking with us!  ║
╚══════════════════════════════════════╝
```

---

## 🏗️ Class Diagram (ASCII)

```
┌────────────────────────────────────────────────────────────────────────────┐
│                         ATM Simulation — Class Map                         │
└────────────────────────────────────────────────────────────────────────────┘

  ┌──────────┐   drives    ┌──────────────────────────────────────────────┐
  │  Main    │────────────▶│                   ATM                        │
  │  (CLI)   │             │  - atmId, location, cashAvailable            │
  └──────────┘             │  - accounts: Map<String, Account>            │
                           │  - currentSession: Session                   │
                           │  - transactionHistory: List<Transaction>     │
                           │  + insertCard(), verifyPIN()                 │
                           │  + checkBalance(), deposit(), withdraw()     │
                           │  + changePIN(), ejectCard()                  │
                           │  + loadAccounts(), persistAccounts()         │
                           └───────────┬──────────────────────────────────┘
                                       │ manages
                          ┌────────────▼──────────┐
                          │       Session          │
                          │  - sessionId (UUID)    │
                          │  - currentState        │◀── SessionState (enum)
                          │  - account: Account    │     IDLE
                          │  - transactions: List  │     CARD_INSERTED
                          │  + transition()        │     PIN_ENTRY
                          │  + isExpired()         │     AUTHENTICATED
                          │  + addTransaction()    │     TRANSACTION
                          │  + printSessionSummary │     LOCKED_OUT
                          └───────────┬────────────┘     ENDED
                                      │ references
                          ┌───────────▼────────────┐
                          │       Account           │
                          │  - accountNumber        │
                          │  - holderName           │
                          │  - pinHash (SHA-256)    │
                          │  - balance              │
                          │  - isLocked             │
                          │  - failedAttempts       │
                          │  + verifyPIN()          │
                          │  + deposit()            │
                          │  + withdraw()           │
                          │  + hashPIN() [static]   │
                          └────────────────────────┘

                          ┌────────────────────────┐
                          │     Transaction         │
                          │  - transactionId (UUID) │
                          │  - accountNumber        │
                          │  - type: TxnType        │◀── TransactionType (enum)
                          │  - amount               │     DEPOSIT
                          │  - balanceBefore/After  │     WITHDRAWAL
                          │  - timestamp            │     BALANCE_INQUIRY
                          │  + toReceipt()          │     PIN_CHANGE
                          └────────────────────────┘

                          ┌────────────────────────┐
                          │    ATMException         │
                          │  (unchecked)            │
                          │  - errorCode: ErrorCode │
                          │  enum ErrorCode {       │
                          │    INVALID_PIN          │
                          │    ACCOUNT_LOCKED       │
                          │    INSUFFICIENT_FUNDS   │
                          │    INVALID_AMOUNT       │
                          │    SESSION_EXPIRED      │
                          │    INVALID_STATE        │
                          │    ACCOUNT_NOT_FOUND    │
                          │    ATM_CASH_LOW         │
                          │  }                      │
                          └────────────────────────┘
```

---

## 🔒 Security Features

| Feature | Implementation |
|---------|---------------|
| PIN storage | SHA-256 via `java.security.MessageDigest` — never plain text |
| PIN input masking | `Console.readPassword()` → hides chars; falls back to Scanner |
| Account lockout | 3 consecutive wrong PINs → `isLocked = true`, persisted to disk |
| Session timeout | 5 minutes of inactivity → auto-ejects card |
| Withdrawal limits | Max ₹20,000/txn; must be multiple of ₹100 |
| Error display | All `ATMException`s caught and shown as friendly messages — no stack traces |
| Data persistence | `accounts.txt` rewritten on PIN change or lockout |

---

## 📋 State Machine

```
  IDLE ──insertCard()──▶ CARD_INSERTED ──▶ PIN_ENTRY
                                               │
                              ┌────────────────┼────────────────┐
                              ▼                ▼                ▼
                         AUTHENTICATED    CARD_INSERTED     LOCKED_OUT
                              │            (re-enter)       (terminal)
                              ▼
                          TRANSACTION ◀──────────┐
                              │                  │ (loop per operation)
                              └──────────────────┘
                              │
                              ▼
                            ENDED (terminal)
```

---

## 📄 Log Format

Every transaction and event is appended to `logs/atm_log.txt`:

```
[2026-06-10 14:32:05] LOGIN OK — ACC001
[2026-06-10 14:32:11] [A3F9C201] Withdrawal         A/C:ACC001   Amt:   2000.00   Bal:    48000.00  2026-06-10 14:32:11
[2026-06-10 14:35:00] SESSION ENDED — ACC001
```

---

## 🛠️ Extending the Project

- **Persistence**: Replace flat-file `accounts.txt` with SQLite via JDBC
- **Network**: Wrap `ATM.java` in a REST controller (Spring Boot)
- **Multi-ATM**: Extract a `Bank` service layer shared across ATM instances
- **OTP/2FA**: Add a second factor before high-value withdrawals
- **Internationalisation**: Add `ResourceBundle` for Hindi/Marathi UI strings

---

## 👨‍💻 Author

Built as a production-quality Java project demonstrating:
- Clean OOP design with single-responsibility classes
- Enum-driven state machines with guard clauses
- Cryptographic PIN handling (SHA-256)
- Defensive programming and typed exceptions
- ANSI terminal UI without external libraries

**RBU Bank ATM Simulation v1.0** — Nagpur Branch
Linkedin Post Link:https://www.linkedin.com/posts/rudrakathoke2006_java-atmsimulation-syntecxhub-share-7473219219749244929-29Dr/?utm_source=social_share_send&utm_medium=member_desktop_web&rcm=ACoAAFIY9BEBg9nIFFUf3IwqeQksLQdYPHLdrBI
