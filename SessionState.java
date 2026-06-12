package atm;

public enum SessionState {
    IDLE,
    CARD_INSERTED,
    PIN_ENTRY,
    AUTHENTICATED,
    TRANSACTION,
    LOCKED_OUT,
    ENDED;

    public boolean isTerminal() {
        return this == LOCKED_OUT || this == ENDED;
    }
}
