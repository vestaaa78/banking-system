package banking.concurrency;

public record RequestStatistics(
        int received,
        int accepted,
        int successful,
        int businessRejected,
        int technicalErrors,
        int overloadRejected,
        int pending
) {
}