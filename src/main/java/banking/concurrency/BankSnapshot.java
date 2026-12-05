package banking.concurrency;

import java.util.List;

public record BankSnapshot(
        List<AccountBalance> accounts,
        double totalBalance,
        double expectedBalance,
        boolean invariantCorrect
) {
    public BankSnapshot {
        accounts = List.copyOf(accounts);
    }
}