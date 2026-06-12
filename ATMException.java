package atm;

public class ATMException extends RuntimeException {

    public enum ErrorCode {
        INVALID_PIN("Invalid PIN entered."),
        ACCOUNT_LOCKED("Account is locked due to too many failed attempts. Please contact your bank."),
        INSUFFICIENT_FUNDS("Insufficient balance to complete this transaction."),
        INVALID_AMOUNT("Invalid amount entered. Please check and try again."),
        SESSION_EXPIRED("Your session has expired due to inactivity. Please insert your card again."),
        INVALID_STATE("Invalid operation for the current session state."),
        ACCOUNT_NOT_FOUND("Account not found. Please check your account number."),
        ATM_CASH_LOW("ATM does not have sufficient cash for this transaction.");

        private final String defaultMessage;

        ErrorCode(String defaultMessage) {
            this.defaultMessage = defaultMessage;
        }

        public String getDefaultMessage() {
            return defaultMessage;
        }
    }

    private final ErrorCode errorCode;

    public ATMException(ErrorCode errorCode) {
        super(errorCode.getDefaultMessage());
        this.errorCode = errorCode;
    }

    public ATMException(ErrorCode errorCode, String customMessage) {
        super(customMessage);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
