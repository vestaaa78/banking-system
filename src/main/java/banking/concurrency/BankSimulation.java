
package banking.concurrency;

import banking.application.BlockedAccountRegistry;
import banking.application.TransactionJournal;
import banking.application.TransferService;
import banking.domain.BankAccount;
import banking.domain.CommissionPolicy;
import banking.domain.DebitAccount;
import banking.domain.AccountNumber;
import banking.ports.NotificationService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class BankSimulation {

    private static final int REQUEST_COUNT = 1000;
    private static final int FIXED_POOL_SIZE = 4;

    private static final long NORMAL_DELAY_MS = 5;
    private static final long OVERLOAD_DELAY_MS = 500;

    private static final double INITIAL_ACCOUNT_BALANCE = 100_000.0;
    private static final double INITIAL_TOTAL_BALANCE = 500_000.0;

    public static void main(String[] args) {
        String mode = args.length > 0 ? args[0].toLowerCase() : "fixed";

        if (!List.of("single", "fixed", "cached", "overload").contains(mode)) {
            throw new IllegalArgumentException(
                    "Неизвестный режим: " + mode
                            + ". Используй single, fixed, cached или overload."
            );
        }

        System.out.println("======================================");
        System.out.println("        BANKING SYSTEM SIMULATION");
        System.out.println("Режим: " + mode);
        System.out.println("Количество заявок: " + REQUEST_COUNT);
        System.out.println("======================================");

        List<TransferRequest> requests = createRequests(REQUEST_COUNT);

        runExperiment(mode, requests);
    }

    private static void runExperiment(
            String mode,
            List<TransferRequest> requests
    ) {
        List<BankAccount> accounts = createAccounts();
        Map<String, BankAccount> accountMap = createAccountMap(accounts);

        CommissionPolicy commissionPolicy = amount -> 0.0;

        NotificationService notificationService = message -> {
        };

        BlockedAccountRegistry blockedAccounts =
                new BlockedAccountRegistry();

        TransactionJournal journal = new TransactionJournal();

        TransferService transferService = new TransferService(
                commissionPolicy,
                notificationService,
                blockedAccounts,
                journal
        );

        ExecutorService executor = createExecutor(mode);

        long processingDelay = mode.equals("overload")
                ? OVERLOAD_DELAY_MS
                : NORMAL_DELAY_MS;

        TransferDispatcher dispatcher = new TransferDispatcher(
                executor,
                transferService,
                accountMap,
                processingDelay
        );

        List<PendingTransfer> pendingTransfers = new ArrayList<>();

        long startTime = System.nanoTime();

        try {
            System.out.println("\nНачальный баланс: "
                    + calculateTotalBalance(accounts));

            System.out.println("Начинаем отправку заявок...\n");

            for (TransferRequest request : requests) {
                Future<TransferResult> future =
                        dispatcher.dispatch(request);

                if (future != null) {
                    pendingTransfers.add(
                            new PendingTransfer(request.id(), future)
                    );
                }
            }

            executor.shutdown();

            boolean terminated = executor.awaitTermination(
                    10,
                    TimeUnit.MINUTES
            );

            if (!terminated) {
                System.err.println(
                        "Время ожидания завершения исполнителя истекло."
                );

                List<Runnable> notStarted = executor.shutdownNow();

                System.err.println(
                        "Задач не было запущено: " + notStarted.size()
                );

                throw new IllegalStateException(
                        "Не все задачи завершились штатно."
                );
            }

            long endTime = System.nanoTime();

            int successCount = 0;
            int businessRejectedCount = 0;
            int technicalErrorCount = 0;
            int timeoutCount = 0;

            System.out.println("\n========== РЕЗУЛЬТАТЫ ЗАЯВОК ==========");

            for (PendingTransfer pending : pendingTransfers) {
                try {
                    TransferResult result =
                            pending.future().get(5, TimeUnit.SECONDS);

                    System.out.println(
                            "Заявка " + result.requestId()
                                    + " | " + result.status()
                                    + " | " + result.message()
                    );

                    switch (result.status()) {
                        case SUCCESS -> successCount++;
                        case REJECTED -> businessRejectedCount++;
                        case ERROR -> technicalErrorCount++;
                    }

                } catch (ExecutionException exception) {
                    technicalErrorCount++;

                    Throwable cause = exception.getCause();

                    String message = cause == null
                            ? exception.getMessage()
                            : cause.getMessage();

                    System.err.println(
                            "Заявка " + pending.requestId()
                                    + " | ERROR | " + message
                    );

                } catch (TimeoutException exception) {
                    timeoutCount++;

                    System.err.println(
                            "Заявка " + pending.requestId()
                                    + " | TIMEOUT | "
                                    + "Результат не получен за 5 секунд"
                    );

                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();

                    throw new RuntimeException(
                            "Сбор результатов был прерван",
                            exception
                    );
                }
            }

            double finalTotal = calculateTotalBalance(accounts);

            System.out.println("\n========== ИТОГОВАЯ СТАТИСТИКА ==========");

            System.out.println(
                    "Всего поступило заявок: "
                            + dispatcher.getReceivedRequests()
            );

            System.out.println(
                    "Принято исполнителем: "
                            + dispatcher.getSubmittedRequests()
            );

            System.out.println("Успешные переводы: " + successCount);

            System.out.println(
                    "Бизнес-отказы: " + businessRejectedCount
            );

            System.out.println(
                    "Технические ошибки: " + technicalErrorCount
            );

            System.out.println(
                    "Таймауты получения результата: " + timeoutCount
            );

            System.out.println(
                    "Отклонено из-за перегрузки: "
                            + dispatcher.getRejectedRequests()
            );

            System.out.println(
                    "Завершено задач: "
                            + dispatcher.getCompletedRequests()
            );

            System.out.println(
                    "Ожидает выполнения: "
                            + dispatcher.getPendingRequests()
            );

            System.out.println(
                    "Уникальных рабочих потоков: "
                            + dispatcher.getUniqueWorkerCount()
            );

            System.out.println(
                    "Имена рабочих потоков: "
                            + dispatcher.getWorkerThreadNames()
            );

            System.out.printf(
                    "Время выполнения: %.3f сек.%n",
                    (endTime - startTime) / 1_000_000_000.0
            );

            double elapsedSeconds =
                    (endTime - startTime) / 1_000_000_000.0;

            if (elapsedSeconds > 0) {
                System.out.printf(
                        "Производительность: %.2f заявок/сек.%n",
                        dispatcher.getSubmittedRequests() / elapsedSeconds
                );
            }

            System.out.println("\n========== БАЛАНСЫ СЧЕТОВ ==========");

            for (BankAccount account : accounts) {
                System.out.printf(
                        "%s | %s | %.2f%n",
                        account.getNumber().value(),
                        account.getOwner(),
                        account.getBalance()
                );
            }

            System.out.printf(
                    "Начальный общий баланс: %.2f%n",
                    INITIAL_TOTAL_BALANCE
            );

            System.out.printf(
                    "Итоговый общий баланс: %.2f%n",
                    finalTotal
            );

            boolean invariantCorrect =
                    Math.abs(INITIAL_TOTAL_BALANCE - finalTotal) < 0.001;

            System.out.println(
                    "Банковский инвариант: "
                            + (invariantCorrect ? "OK" : "НАРУШЕН")
            );

            System.out.println(
                    "Исполнитель завершён: " + executor.isTerminated()
            );

            System.out.println("======================================");

        } catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();

            throw new RuntimeException(
                    "Симуляция была прервана",
                    exception
            );

        } finally {
            if (!executor.isTerminated()) {
                executor.shutdownNow();

                try {
                    if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                        System.err.println(
                                "Не удалось подтвердить остановку исполнителя."
                        );
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private static List<BankAccount> createAccounts() {
        List<BankAccount> accounts = new ArrayList<>();

        accounts.add(new DebitAccount(
                new AccountNumber("1000000001"),
                "Account A",
                INITIAL_ACCOUNT_BALANCE
        ));

        accounts.add(new DebitAccount(
                new AccountNumber("1000000002"),
                "Account B",
                INITIAL_ACCOUNT_BALANCE
        ));

        accounts.add(new DebitAccount(
                new AccountNumber("1000000003"),
                "Account C",
                INITIAL_ACCOUNT_BALANCE
        ));

        accounts.add(new DebitAccount(
                new AccountNumber("1000000004"),
                "Account D",
                INITIAL_ACCOUNT_BALANCE
        ));

        accounts.add(new DebitAccount(
                new AccountNumber("1000000005"),
                "Account E",
                INITIAL_ACCOUNT_BALANCE
        ));

        return accounts;
    }

    private static Map<String, BankAccount> createAccountMap(
            List<BankAccount> accounts
    ) {
        Map<String, BankAccount> accountMap = new HashMap<>();

        for (BankAccount account : accounts) {
            accountMap.put(
                    account.getNumber().value(),
                    account
            );
        }

        return accountMap;
    }

    private static List<TransferRequest> createRequests(int count) {
        List<TransferRequest> requests = new ArrayList<>();

        Random random = new Random(42);

        String[] accountNumbers = {
                "1000000001",
                "1000000002",
                "1000000003",
                "1000000004",
                "1000000005"
        };

        for (int i = 1; i <= count; i++) {
            String from = accountNumbers[random.nextInt(accountNumbers.length)];

            String to;

            do {
                to = accountNumbers[random.nextInt(accountNumbers.length)];
            } while (from.equals(to));

            double amount;

            if (i % 25 == 0) {
                from = "9999999999";
                amount = 100.0;

            } else if (i % 20 == 0) {
                amount = -100.0;

            } else if (i % 30 == 0) {
                amount = 60_000.0;

            } else if (i % 10 == 0) {
                amount = 250.0;

            } else {
                amount = 100 + random.nextInt(900);
            }

            requests.add(new TransferRequest(
                    i,
                    from,
                    to,
                    amount
            ));
        }

        return requests;
    }

    private static ExecutorService createExecutor(String mode) {
        return switch (mode) {
            case "single" ->
                    Executors.newSingleThreadExecutor();

            case "fixed" ->
                    Executors.newFixedThreadPool(FIXED_POOL_SIZE);

            case "cached" ->
                    Executors.newCachedThreadPool();

            case "overload" ->
                    createOverloadedExecutor();

            default ->
                    throw new IllegalArgumentException(
                            "Неизвестный режим: " + mode
                    );
        };
    }

    private static ThreadPoolExecutor createOverloadedExecutor() {
        return new ThreadPoolExecutor(
                2,
                2,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(5),
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    private static double calculateTotalBalance(
            List<BankAccount> accounts
    ) {
        double total = 0;

        for (BankAccount account : accounts) {
            total += account.getBalance();
        }

        return total;
    }
}
