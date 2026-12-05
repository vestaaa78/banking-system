package banking.concurrency;

public record ReportSection<T>(
        T value,
        String error
) {
    public boolean isAvailable() {
        return error == null;
    }

    public static <T> ReportSection<T> success(T value) {
        return new ReportSection<>(value, null);
    }

    public static <T> ReportSection<T> failure(Throwable exception) {
        String message = exception.getMessage();

        if (message == null || message.isBlank()) {
            message = exception.getClass().getSimpleName();
        }

        return new ReportSection<>(null, message);
    }
}