package banking.config;

import banking.adapters.InMemoryAccountRepository;
import banking.adapters.InMemoryRepository;
import banking.application.BlockedAccountRegistry;
import banking.application.TransactionJournal;
import banking.application.TransferService;
import banking.domain.AccountNumber;
import banking.domain.BankAccount;
import banking.domain.CommissionPolicy;
import banking.ports.AccountRepository;
import banking.ports.NotificationService;
import banking.ports.Repository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    @Bean
    public Repository<AccountNumber, BankAccount> accountRepository() {
        return new InMemoryRepository<>();
    }

    @Bean
    public AccountRepository accountRepositoryPort() {
        return new InMemoryAccountRepository();
    }

    @Bean
    public BlockedAccountRegistry blockedAccountRegistry() {
        return new BlockedAccountRegistry();
    }

    @Bean
    public TransactionJournal transactionJournal() {
        return new TransactionJournal();
    }

    @Bean
    public NotificationService notificationService() {
        return message -> System.out.println("[NOTIFICATION] " + message);
    }

    @Bean
    public CommissionPolicy commissionPolicy() {
        return amount -> 0.0;
    }

    @Bean
    public TransferService transferService(
            CommissionPolicy commissionPolicy,
            NotificationService notificationService,
            BlockedAccountRegistry blockedAccountRegistry,
            TransactionJournal transactionJournal
    ) {
        return new TransferService(
                commissionPolicy,
                notificationService,
                blockedAccountRegistry,
                transactionJournal
        );
    }
}