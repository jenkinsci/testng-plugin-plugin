package hudson.plugins.testng.results;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.Serializable;

@SuppressFBWarnings(
        value = "NM_CLASS_NOT_EXCEPTION",
        justification = "Not an exception, but represents one associated with a test result parsed by this plugin")
@SuppressWarnings("serial")
public class MethodResultException implements Serializable {

    private String exceptionName;
    private String message;
    private String stackTrace;

    public MethodResultException(String exceptionName, String message, String shortStackTrace, String fullStackTrace) {
        this.message = message == null || message.isBlank() ? null : message.trim();
        this.exceptionName = exceptionName;
        trySettingData(shortStackTrace, fullStackTrace);
    }

    public String getExceptionName() {
        return exceptionName;
    }

    /**
     * Magic: We changed this class to remove short st and full st fields but folks will have
     * previous builds which will have this data. With those builds, the report will display
     * incomplete information. So, to show complete information when fields are unmarshalled from
     * xml by jenkins, we go ahead and attempt to gather this information and update the new fields
     * that are now used in the UI.
     *
     * <p>Works on/updates instance variables.
     *
     * @param shortStackTrace
     * @param fullStackTrace
     */
    private void trySettingData(String shortStackTrace, String fullStackTrace) {
        // A report may omit both traces or leave the short trace blank.
        String trace = shortStackTrace == null || shortStackTrace.isBlank() ? fullStackTrace : shortStackTrace;
        stackTrace = trace == null ? "" : trace.trim();
        // TestNG usually repeats the exception header, but some reports only contain frames.
        int separator = stackTrace.indexOf(message == null ? "\n" : ": ");
        if (separator < 0 || stackTrace.startsWith("at ")) {
            return;
        }
        String name = stackTrace.substring(0, separator).stripTrailing();
        // TestNG can leave the separator after the class name for an empty message.
        if (message == null && name.endsWith(":")) {
            name = name.substring(0, name.length() - 1);
        }
        if (exceptionName == null || exceptionName.isEmpty()) {
            exceptionName = name;
        } else if (!exceptionName.equals(name)) {
            return;
        }

        if (message == null) {
            stackTrace = stackTrace.substring(separator + 1);
        } else {
            stackTrace = stackTrace.substring(separator + 2);
            if (stackTrace.equals(message)
                    || stackTrace.startsWith(message + "\n")
                    || stackTrace.startsWith(message + "\r\n")) {
                stackTrace = stackTrace.substring(message.length());
            }
        }
    }

    public String getMessage() {
        return message;
    }

    public String getStackTrace() {
        return stackTrace;
    }

    public String toString() {
        StringBuilder str = new StringBuilder();
        str.append(exceptionName).append(": ");
        if (message != null) {
            str.append(message);
        }
        str.append("\n");
        str.append(stackTrace);
        return str.toString();
    }
}
