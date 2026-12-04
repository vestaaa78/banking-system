package banking.concurrency;

public record TransferResult(
        long requestId,
        TransferStatus status,
        String message
) {
}