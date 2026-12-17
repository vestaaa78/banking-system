package banking.application;

import banking.annotation.RequiresRole;
import banking.domain.*;
import banking.ports.Repository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Predicate;

@Service
public class BankService {

    private final Repository<AccountNumber, BankAccount> accounts;
    private final TransferService transferService;
    private final BlockedAccountRegistry blockedAccounts;

    public BankService(
            Repository<AccountNumber, BankAccount> accounts,
            TransferService transferService,
            BlockedAccountRegistry blockedAccounts
    ) {
        this.accounts = Objects.requireNonNull(accounts);
        this.transferService = Objects.requireNonNull(transferService);
        this.blockedAccounts = Objects.requireNonNull(blockedAccounts);
    }

    public void openAccount(BankAccount account) {
        if (account == null) {
            throw new IllegalArgumentException("Account cannot be null");
        }
        accounts.save(account);
    }

    public BankAccount findAccount(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException("Account number cannot be null");
        }
        return accounts.findById(number);
    }

    @RequiresRole("ADMIN")
    public boolean closeAccount(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException("Account number cannot be null");
        }
        return accounts.deleteById(number);
    }

    public int accountCount() {
        return accounts.size();
    }

    public void transfer(
            AccountNumber fromNumber,
            AccountNumber toNumber,
            double amount
    ) {
        if (fromNumber == null || toNumber == null) {
            throw new IllegalArgumentException("Account numbers cannot be null");
        }

        BankAccount from = accounts.findById(fromNumber);
        if (from == null) {
            throw new IllegalArgumentException(
                    "Source account not found: " + fromNumber.value()
            );
        }

        BankAccount to = accounts.findById(toNumber);
        if (to == null) {
            throw new IllegalArgumentException(
                    "Target account not found: " + toNumber.value()
            );
        }

        transferService.transfer(from, to, amount);
    }

    public List<BankAccount> findAccounts(
            Predicate<? super BankAccount> condition
    ) {
        if (condition == null) {
            throw new IllegalArgumentException("Predicate cannot be null");
        }

        return accounts.findAll().stream()
                .filter(condition)
                .toList();
    }

    public List<BankAccount> sortedAccounts(
            Comparator<? super BankAccount> comparator
    ) {
        if (comparator == null) {
            throw new IllegalArgumentException("Comparator cannot be null");
        }

        List<BankAccount> result = new ArrayList<>(accounts.findAll());
        result.sort(comparator);
        return result;
    }

    public List<BankAccount> findRichAccounts(double minBalance) {
        return accounts.findAll().stream()
                .filter(account -> account.getBalance() >= minBalance)
                .toList();
    }

    public List<BankAccount> findDebitAccounts() {
        return accounts.findAll().stream()
                .filter(DebitAccount.class::isInstance)
                .toList();
    }

    public List<BankAccount> findAccountsByOwner(String owner) {
        return accounts.findAll().stream()
                .filter(account -> account.getOwner().equals(owner))
                .toList();
    }

    public List<AccountSummary> getAccountSummaries() {
        return accounts.findAll().stream()
                .map(this::toSummary)
                .toList();
    }

    private AccountSummary toSummary(BankAccount account) {
        return new AccountSummary(
                account.getId(),
                account.getClass().getSimpleName(),
                account.getBalance()
        );
    }

    public List<BankAccount> richestFirst() {
        return accounts.findAll().stream()
                .sorted(Comparator.comparingDouble(BankAccount::getBalance)
                        .reversed())
                .toList();
    }

    public List<BankAccount> sortedByAccountNumber() {
        return accounts.findAll().stream()
                .sorted(Comparator.comparing(
                        account -> account.getId().value()
                ))
                .toList();
    }

    public List<BankAccount> sortedByTypeThenBalance() {
        return accounts.findAll().stream()
                .sorted(Comparator
                        .comparing((BankAccount a) ->
                                a.getClass().getSimpleName())
                        .thenComparingDouble(BankAccount::getBalance))
                .toList();
    }

    public List<BankAccount> sortedByOwnerThenNumber() {
        return accounts.findAll().stream()
                .sorted(Comparator
                        .comparing(BankAccount::getOwner)
                        .thenComparing(account -> account.getId().value()))
                .toList();
    }

    public boolean allAccountsPositive() {
        return accounts.findAll().stream()
                .allMatch(account -> account.getBalance() > 0);
    }

    public boolean noCreditAccounts() {
        return accounts.findAll().stream()
                .noneMatch(CreditAccount.class::isInstance);
    }

    public boolean hasBlockedAccounts(
            BlockedAccountRegistry blockedAccounts
    ) {
        if (blockedAccounts == null) {
            throw new IllegalArgumentException(
                    "BlockedAccountRegistry cannot be null"
            );
        }

        return accounts.findAll().stream()
                .anyMatch(account ->
                        blockedAccounts.isBlocked(account.getId()));
    }

    public Optional<BankAccount> findFirstRichAccount(double minBalance) {
        return accounts.findAll().stream()
                .filter(account -> account.getBalance() >= minBalance)
                .findFirst();
    }

    public double totalBalance() {
        return accounts.findAll().stream()
                .mapToDouble(BankAccount::getBalance)
                .sum();
    }

    public OptionalDouble averageBalance() {
        return accounts.findAll().stream()
                .mapToDouble(BankAccount::getBalance)
                .average();
    }

    public Optional<BankAccount> richestAccount() {
        return accounts.findAll().stream()
                .max(Comparator.comparingDouble(BankAccount::getBalance));
    }
}
