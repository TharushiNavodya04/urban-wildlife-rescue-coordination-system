package rescue;

// Custom CHECKED exception (it extends Exception): any method that can throw it must either
// catch it or declare "throws RescueException" - the same idea as OutOfStockException in the tutorial.
// It carries an error type code so the user interface and the logs can tell the problems apart.
public class RescueException extends Exception {
    private static final long serialVersionUID = 1L;

    // Error type codes in one place, so they are never mistyped
    public static final String INVALID_ANIMAL_TYPE = "INVALID_ANIMAL_TYPE";
    public static final String INVALID_CONDITION = "INVALID_CONDITION";
    public static final String MISSING_LOCATION = "MISSING_LOCATION";
    public static final String MISSING_CONTACT = "MISSING_CONTACT";
    public static final String INVALID_INPUT = "INVALID_INPUT";
    public static final String DUPLICATE_ID = "DUPLICATE_ID";
    public static final String INVALID_PRIORITY = "INVALID_PRIORITY";
    public static final String INVALID_TEAM = "INVALID_TEAM";
    public static final String TEAM_UNAVAILABLE = "TEAM_UNAVAILABLE";
    public static final String MISSING_EQUIPMENT = "MISSING_EQUIPMENT";
    public static final String INCIDENT_NOT_FOUND = "INCIDENT_NOT_FOUND";
    public static final String INVALID_STATUS_CHANGE = "INVALID_STATUS_CHANGE";
    public static final String NO_INCIDENTS = "NO_INCIDENTS";
    public static final String INVALID_CSV = "INVALID_CSV";
    public static final String FILE_ERROR = "FILE_ERROR";

    private final String errorType;

    public RescueException(String message, String errorType) {
        super(message);                 // Exception already stores the message and provides getMessage()
        this.errorType = errorType;
    }

    public RescueException(String message, String errorType, Throwable cause) {
        super(message, cause);
        this.errorType = errorType;
    }

    public String getErrorType() { return errorType; }
}
