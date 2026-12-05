package banking.concurrency;

import banking.domain.BankAccount;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public class AsyncReportService {

    private final Executor reportExecutor;

    public AsyncReportService(Executor reportExecutor) {
        this.reportExecutor = reportExecutor;
    }

    public CompletableFuture<ReportSection<RequestStatistics>>
    calculateStatistics(
            TransferDispatcher dispatcher,
            int successful,
            int businessRejected,
            int technicalErrors
    ) {
        return CompletableFuture.supplyAsync(() -> {
            RequestStatistics statistics = new RequestStatistics(
                    dispatcher.getReceivedRequests(),
                    dispatcher.getSubmittedRequests(),
                    successful,
                    businessRejected,
                    technicalErrors,
                    dispatcher.getRejectedRequests(),
                    dispatcher.getPendingRequests()
            );

            return ReportSection.success(statistics);
        }, reportExecutor).exceptionally(exception ->
                ReportSection.failure(exception)
        );
    }

    public CompletableFuture<ReportSection<BankSnapshot>>
    createBankSnapshot(
            List<BankAccount> accounts,
            double expectedBalance
    ) {
        return CompletableFuture.supplyAsync(() -> {
            BankSnapshot snapshot =
                    createConsistentSnapshot(accounts, expectedBalance);

            return ReportSection.success(snapshot);
        }, reportExecutor).exceptionally(exception ->
                ReportSection.failure(exception)
        );
    }

    public CompletableFuture<CombinedReport> createReport(
            TransferDispatcher dispatcher,
            List<BankAccount> accounts,
            double expectedBalance,
            int successful,
            int businessRejected,
            int technicalErrors
    ) {
        CompletableFuture<ReportSection<RequestStatistics>> statisticsFuture =
                calculateStatistics(
                        dispatcher,
                        successful,
                        businessRejected,
                        technicalErrors
                );

        CompletableFuture<ReportSection<BankSnapshot>> bankFuture =
                createBankSnapshot(accounts, expectedBalance);

        return statisticsFuture.thenCombine(
                bankFuture,
                CombinedReport::new
        );
    }

    private BankSnapshot createConsistentSnapshot(
            List<BankAccount> accounts,
            double expectedBalance
    ) {
        List<BankAccount> ordered = new ArrayList<>(accounts);

        ordered.sort(Comparator.comparing(
                account -> account.getNumber().value()
        ));

        List<AccountBalance> balances = readBalancesWithLocks(
                ordered,
                0
        );

        double total = balances.stream()
                .mapToDouble(AccountBalance::balance)
                .sum();

        boolean invariantCorrect =
                Math.abs(total - expectedBalance) < 0.001;

        return new BankSnapshot(
                balances,
                total,
                expectedBalance,
                invariantCorrect
        );
    }

    private List<AccountBalance> readBalancesWithLocks(
            List<BankAccount> accounts,
            int index
    ) {
        if (index == accounts.size()) {
            List<AccountBalance> result = new ArrayList<>();

            for (BankAccount account : accounts) {
                result.add(new AccountBalance(
                        account.getNumber().value(),
                        account.getOwner(),
                        account.getBalance()
                ));
            }

            return result;
        }

        BankAccount account = accounts.get(index);

        synchronized (account) {
            return readBalancesWithLocks(accounts, index + 1);
        }
    }
}