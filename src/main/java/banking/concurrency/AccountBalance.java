package banking.concurrency;

public record AccountBalance(
        String accountNumber,
        String owner,
        double balance
) {
}