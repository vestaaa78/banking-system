
package banking.concurrency;

import banking.application.BlockedAccountRegistry;
import banking.application.TransactionJournal;
import banking.application.TransferService;
import banking.domain.AccountNumber;
import banking.domain.BankAccount;
import banking.domain.CommissionPolicy;
import banking.domain.DebitAccount;
import banking.ports.NotificationService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.ArrayBlockingQueue;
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

        String mode = args.length > 0
                ? args[0].toLowerCase()
                : "fixed";

        if (!List.of("single", "fixed", "cached", "overload")
                .contains(mode)) {

            throw new IllegalArgumentException(
                    "Неизвестный режим: " + mode
                            + ". Используй single, fixed, cached или overload."
            );
        }

        System.out.println("======================================");
        System.out.println("       BANKING SYSTEM SIMULATION");
        System.out.println("Режим: " + mode);
        System.out.println("Количество заявок: " + REQUEST_COUNT);
        System.out.println("======================================");

        List<TransferRequest> requests =
                createRequests(REQUEST_COUNT);

        runExperiment(mode, requests);

        System.out.println("\nБанковская симуляция завершена.");
    }

    private static void runExperiment(
            String mode,
            List<TransferRequest> requests
    ) {
        List<BankAccount> accounts = createAccounts();

        Map<String, BankAccount> accountMap =
                createAccountMap(accounts);

        CommissionPolicy commissionPolicy = amount -> 0.0;

        NotificationService notificationService = message -> {
        };

        BlockedAccountRegistry blockedAccounts =
                new BlockedAccountRegistry();

        TransactionJournal journal =
                new TransactionJournal();

        TransferService transferService = new TransferService(
                commissionPolicy,
                notificationService,
                blockedAccounts,
                journal
        );

        ExecutorService executor = createExecutor(mode);

        ScheduledExecutorService scheduler =
                Executors.newSingleThreadScheduledExecutor();

        ExecutorService reportExecutor =
                Executors.newFixedThreadPool(2);

        ScheduledFuture<?> monitorTask = null;

        TransferDispatcher dispatcher = null;

        List<PendingTransfer> pendingTransfers =
                new ArrayList<>();

        List<TransferResult> results =
                new ArrayList<>();

        int successCount = 0;
        int businessRejectedCount = 0;
        int technicalErrorCount = 0;
        int timeoutCount = 0;

        long startTime = System.nanoTime();

        try {

            dispatcher = new TransferDispatcher(
                    executor,
                    transferService,
                    accountMap,
                    mode.equals("overload")
                            ? OVERLOAD_DELAY_MS
                            : NORMAL_DELAY_MS
            );

            System.out.printf(
                    "Начальный общий баланс: %.2f%n",
                    calculateTotalBalance(accounts)
            );

            // Создаём final-копию dispatcher для использования внутри lambda
            TransferDispatcher activeDispatcher = dispatcher;

            monitorTask = scheduler.scheduleWithFixedDelay(
                    () -> printMonitor(activeDispatcher, accounts),
                    0,
                    1,
                    TimeUnit.SECONDS
            );

            System.out.println("\nНачинаем отправку заявок...");

            for (TransferRequest request : requests) {

                Future<TransferResult> future = dispatcher.dispatch(request);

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
                        "Время ожидания обработки заявок истекло."
                );

                executor.shutdownNow();

                throw new IllegalStateException(
                        "Исполнитель не завершил обработку заявок."
                );
            }

            long endTime = System.nanoTime();

            monitorTask.cancel(false);
            scheduler.shutdown();

            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }

            System.out.println("\n========== РЕЗУЛЬТАТЫ ЗАЯВОК ==========");

            for (PendingTransfer pending : pendingTransfers) {

                try {
                    TransferResult result =
                            pending.future().get(5, TimeUnit.SECONDS);

                    results.add(result);

                    System.out.println(
                            "Заявка " + result.requestId()
                                    + " | " + result.status()
                                    + " | " + result.message()
                    );

                    switch (result.status()) {
                        case SUCCESS -> successCount++;

                        case REJECTED ->
                                businessRejectedCount++;

                        case ERROR ->
                                technicalErrorCount++;
                    }

                } catch (ExecutionException exception) {

                    Throwable cause = exception.getCause();

                    String message = cause == null
                            ? exception.getMessage()
                            : cause.getMessage();

                    TransferResult errorResult =
                            new TransferResult(
                                    pending.requestId(),
                                    TransferStatus.ERROR,
                                    "Техническая ошибка: " + message
                            );

                    results.add(errorResult);
                    technicalErrorCount++;

                    System.err.println(
                            "Заявка " + pending.requestId()
                                    + " | ERROR | " + message
                    );

                } catch (TimeoutException exception) {
                    timeoutCount++;

                    TransferResult errorResult =
                            new TransferResult(
                                    pending.requestId(),
                                    TransferStatus.ERROR,
                                    "Таймаут получения результата"
                            );

                    results.add(errorResult);
                    technicalErrorCount++;

                    System.err.println(
                            "Заявка " + pending.requestId()
                                    + " | ERROR | Таймаут"
                    );

                } catch (InterruptedException exception) {

                    Thread.currentThread().interrupt();

                    throw new RuntimeException(
                            "Сбор результатов был прерван",
                            exception
                    );
                }
            }

            if (results.size() != pendingTransfers.size()) {
                throw new IllegalStateException(
                        "Количество итогов не совпадает "
                                + "с количеством принятых заявок."
                );
            }

            long uniqueResultIds = results.stream()
                    .map(TransferResult::requestId)
                    .distinct()
                    .count();

            if (uniqueResultIds != results.size()) {
                throw new IllegalStateException(
                        "Обнаружены повторяющиеся ID результатов."
                );
            }

            double finalTotal = calculateConsistentTotal(accounts);

            boolean invariantCorrect =
                    Math.abs(
                            INITIAL_TOTAL_BALANCE - finalTotal
                    ) < 0.001;

            System.out.println(
                    "\n========== СТАТИСТИКА ЗАЯВОК =========="
            );

            System.out.println(
                    "Получено заявок: "
                            + dispatcher.getReceivedRequests()
            );

            System.out.println(
                    "Принято исполнителем: "
                            + dispatcher.getSubmittedRequests()
            );

            System.out.println(
                    "Успешные переводы: " + successCount
            );

            System.out.println(
                    "Бизнес-отказы: " + businessRejectedCount
            );

            System.out.println(
                    "Технические ошибки: " + technicalErrorCount
            );

            System.out.println(
                    "Таймауты: " + timeoutCount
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
                    "Рабочие потоки: "
                            + dispatcher.getWorkerThreadNames()
            );

            System.out.printf(
                    "Время выполнения: %.3f сек.%n",
                    (endTime - startTime) / 1_000_000_000.0
            );

            System.out.println(
                    "\n========== СОСТОЯНИЕ СЧЕТОВ =========="
            );

            printAccounts(accounts);

            System.out.printf(
                    "Начальный общий баланс: %.2f%n",
                    INITIAL_TOTAL_BALANCE
            );

            System.out.printf(
                    "Итоговый общий баланс: %.2f%n",
                    finalTotal
            );

            System.out.println(
                    "Банковский инвариант: "
                            + (invariantCorrect ? "OK" : "НАРУШЕН")
            );

            System.out.println(
                    "\n========== АСИНХРОННЫЙ ОТЧЁТ =========="
            );

            AsyncReportService reportService =
                    new AsyncReportService(reportExecutor);

            CompletableFuture<CombinedReport> reportFuture =
                    reportService.createReport(
                            dispatcher,
                            accounts,
                            INITIAL_TOTAL_BALANCE,
                            successCount,
                            businessRejectedCount,
                            technicalErrorCount
                    );

            CombinedReport report = reportFuture.join();

            report.print();

            reportExecutor.shutdown();

            if (!reportExecutor.awaitTermination(
                    5,
                    TimeUnit.SECONDS
            )) {
                reportExecutor.shutdownNow();
            }

            System.out.println(
                    "\n========== VIRTUAL THREADS =========="
            );

            VirtualThreadsExperiment.run();

            System.out.println(
                    "\nВсе этапы банковской симуляции выполнены."
            );

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new RuntimeException(
                    "Главный поток был прерван.",
                    exception
            );

        } finally {

            if (monitorTask != null) {
                monitorTask.cancel(false);
            }

            shutdownExecutor(executor, "Обработка заявок");

            shutdownExecutor(scheduler, "Монитор");

            shutdownExecutor(reportExecutor, "Итоговый отчёт");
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

            String from =
                    accountNumbers[random.nextInt(accountNumbers.length)];

            String to;

            do {
                to = accountNumbers[
                        random.nextInt(accountNumbers.length)
                        ];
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

    private static void printMonitor(
            TransferDispatcher dispatcher,
            List<BankAccount> accounts
    ) {

        try {

            int received = dispatcher.getReceivedRequests();
            int completed = dispatcher.getCompletedRequests();
            int pending = dispatcher.getPendingRequests();

            double currentTotal =
                    calculateConsistentTotal(accounts);

            boolean invariantCorrect =
                    Math.abs(
                            INITIAL_TOTAL_BALANCE - currentTotal
                    ) < 0.001;

            System.out.println("\n[MONITOR]");

            System.out.println("Получено: " + received);
            System.out.println("Завершено: " + completed);
            System.out.println("Ожидает: " + pending);

            System.out.printf(
                    "Общий баланс: %.2f%n",
                    currentTotal
            );

            System.out.println(
                    "Инвариант: "
                            + (invariantCorrect ? "OK" : "ERROR")
            );

        } catch (RuntimeException exception) {

            System.err.println(
                    "Ошибка монитора: " + exception.getMessage()
            );

            throw exception;
        }
    }

    // Согласованное чтение общего баланса.
    private static double calculateConsistentTotal(
            List<BankAccount> accounts
    ) {

        List<BankAccount> ordered =
                new ArrayList<>(accounts);

        ordered.sort(Comparator.comparing(
                account -> account.getNumber().value()
        ));

        return calculateWithLocks(ordered, 0);
    }

    // Блокировка всех счетов в едином порядке.
    private static double calculateWithLocks(
            List<BankAccount> accounts,
            int index
    ) {

        if (index == accounts.size()) {

            double total = 0;

            for (BankAccount account : accounts) {
                total += account.getBalance();
            }

            return total;
        }

        BankAccount account = accounts.get(index);

        synchronized (account) {
            return calculateWithLocks(
                    accounts,
                    index + 1
            );
        }
    }

    // Обычный подсчёт баланса после завершения всех задач.
    private static double calculateTotalBalance(
            List<BankAccount> accounts
    ) {

        double total = 0;

        for (BankAccount account : accounts) {
            total += account.getBalance();
        }

        return total;
    }

    // Вывод счетов.
    private static void printAccounts(
            List<BankAccount> accounts
    ) {

        for (BankAccount account : accounts) {

            System.out.printf(
                    "%s | %s | %.2f%n",
                    account.getNumber().value(),
                    account.getOwner(),
                    account.getBalance()
            );
        }
    }

    // Корректное завершение ExecutorService.
    private static void shutdownExecutor(
            ExecutorService executor,
            String executorName
    ) {

        if (executor == null || executor.isTerminated()) {
            return;
        }

        executor.shutdown();

        try {

            if (!executor.awaitTermination(
                    30,
                    TimeUnit.SECONDS
            )) {

                System.err.println(
                        executorName
                                + ": превышено время ожидания."
                );

                List<Runnable> notStarted =
                        executor.shutdownNow();

                System.err.println(
                        executorName
                                + ": незапущенных задач: "
                                + notStarted.size()
                );

                if (!executor.awaitTermination(
                        30,
                        TimeUnit.SECONDS
                )) {

                    System.err.println(
                            executorName
                                    + ": не удалось подтвердить остановку."
                    );
                }
            }

        } catch (InterruptedException exception) {

            List<Runnable> notStarted =
                    executor.shutdownNow();

            System.err.println(
                    executorName
                            + ": ожидание прервано. "
                            + "Незапущенных задач: "
                            + notStarted.size()
            );

            Thread.currentThread().interrupt();
        }
    }
}
