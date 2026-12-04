package banking.concurrency;

import banking.application.TransferService;
import banking.domain.BankAccount;
import banking.domain.InvalidAmountException;
import banking.domain.TransferLimitExceededException;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

public class TransferDispatcher {

    private final ExecutorService executor;
    private final TransferService transferService;
    private final Map<String, BankAccount> accounts;
    private final long processingDelayMillis;

    private final AtomicInteger receivedRequests = new AtomicInteger();
    private final AtomicInteger submittedRequests = new AtomicInteger();
    private final AtomicInteger completedRequests = new AtomicInteger();
    private final AtomicInteger rejectedRequests = new AtomicInteger();

    private final Set<String> workerThreadNames =
            ConcurrentHashMap.newKeySet();

    public TransferDispatcher(
            ExecutorService executor,
            TransferService transferService,
            Map<String, BankAccount> accounts,
            long processingDelayMillis
    ) {
        this.executor = executor;
        this.transferService = transferService;
        this.accounts = accounts;
        this.processingDelayMillis = processingDelayMillis;
    }

    public Future<TransferResult> dispatch(TransferRequest request) {
        receivedRequests.incrementAndGet();
        submittedRequests.incrementAndGet();

        Callable<TransferResult> task = () -> processRequest(request);

        try {
            return executor.submit(task);
        } catch (RejectedExecutionException exception) {
            submittedRequests.decrementAndGet();
            rejectedRequests.incrementAndGet();

            System.err.println(
                    "Заявка " + request.id()
                            + " не принята исполнителем: "
                            + exception.getMessage()
            );

            return null;
        }
    }

    private TransferResult processRequest(TransferRequest request) {
        workerThreadNames.add(Thread.currentThread().getName());

        try {
            if (processingDelayMillis > 0) {
                Thread.sleep(processingDelayMillis);
            }

            BankAccount from = accounts.get(request.fromAccount());
            BankAccount to = accounts.get(request.toAccount());

            if (from == null || to == null) {
                return new TransferResult(
                        request.id(),
                        TransferStatus.REJECTED,
                        "Счёт отправителя или получателя не найден"
                );
            }

            transferService.transfer(from, to, request.amount());

            return new TransferResult(
                    request.id(),
                    TransferStatus.SUCCESS,
                    "Перевод успешно выполнен"
            );

        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();

            throw new RuntimeException(
                    "Обработка заявки была прервана",
                    exception
            );

        } catch (InvalidAmountException
                 | TransferLimitExceededException exception) {

            return new TransferResult(
                    request.id(),
                    TransferStatus.REJECTED,
                    exception.getMessage()
            );

        } finally {
            completedRequests.incrementAndGet();
        }
    }

    public int getReceivedRequests() {
        return receivedRequests.get();
    }

    public int getSubmittedRequests() {
        return submittedRequests.get();
    }

    public int getCompletedRequests() {
        return completedRequests.get();
    }

    public int getRejectedRequests() {
        return rejectedRequests.get();
    }

    public int getPendingRequests() {
        return submittedRequests.get() - completedRequests.get();
    }

    public int getUniqueWorkerCount() {
        return workerThreadNames.size();
    }

    public Set<String> getWorkerThreadNames() {
        return Set.copyOf(workerThreadNames);
    }
}