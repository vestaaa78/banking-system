package banking.concurrency;

import java.util.concurrent.Future;

public record PendingTransfer(
        long requestId,
        Future<TransferResult> future
) {
}