package banking.application;

import banking.domain.AccountNumber;
import banking.domain.BankAccount;
import banking.ports.AccountRepository;
import banking.annotation.RequiresRole;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.Optional;

@Service
public class AccountService {

    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) {
        this.accounts = Objects.requireNonNull(
                accounts,
                "AccountRepository cannot be null"
        );
    }

    public void open(BankAccount account) {
        if (account == null) {
            throw new IllegalArgumentException("Account cannot be null");
        }

        accounts.save(account);
    }

    public Optional<BankAccount> find(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException(
                    "Account number cannot be null"
            );
        }

        return accounts.findById(number);
    }

    @RequiresRole("ADMIN")
    public boolean close(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException(
                    "Account number cannot be null"
            );
        }

        return accounts.deleteById(number);
    }

    public int count() {
        return accounts.size();
    }
}
