package banking.application;

import banking.domain.*;
import banking.ports.NotificationService;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class TransferService {

    private static final double TRANSFER_LIMIT = 50_000;

    private final CommissionPolicy commissionPolicy;
    private final NotificationService notificationService;
    private final BlockedAccountRegistry blockedAccounts;
    private final TransactionJournal journal;

    private final AtomicLong transactionCounter = new AtomicLong();

    public TransferService(
            CommissionPolicy commissionPolicy,
            NotificationService notificationService,
            BlockedAccountRegistry blockedAccounts,
            TransactionJournal journal
    ) {
        this.commissionPolicy = Objects.requireNonNull(commissionPolicy);
        this.notificationService = Objects.requireNonNull(notificationService);
        this.blockedAccounts = Objects.requireNonNull(blockedAccounts);
        this.journal = Objects.requireNonNull(journal);
    }
    @Transactional
    public void transfer(
            BankAccount from,
            BankAccount to,
            double amount
    ) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Accounts cannot be null");
        }

        if (amount <= 0 || !Double.isFinite(amount)) {
            throw new InvalidAmountException("Amount must be positive");
        }

        if (from.equals(to)) {
            throw new IllegalArgumentException(
                    "Cannot transfer to the same account"
            );
        }

        if (blockedAccounts.isBlocked(from.getNumber())) {
            throw new IllegalStateException("Source account is blocked");
        }

        if (amount > TRANSFER_LIMIT) {
            throw new TransferLimitExceededException(
                    "Transfer limit exceeded: " + amount
            );
        }

        double commission = commissionPolicy.calculate(amount);
        double totalDebit = amount + commission;

        BankAccount firstLock;
        BankAccount secondLock;

        if (from.getNumber().value().compareTo(
                to.getNumber().value()
        ) < 0) {
            firstLock = from;
            secondLock = to;
        } else {
            firstLock = to;
            secondLock = from;
        }

        synchronized (firstLock) {
            synchronized (secondLock) {
                from.withdraw(totalDebit);
                to.deposit(amount);

                long transactionId = transactionCounter.incrementAndGet();

                synchronized (journal) {
                    journal.add(new Transaction(
                            transactionId,
                            TransactionType.TRANSFER,
                            from.getNumber(),
                            to.getNumber(),
                            amount,
                            TransactionStatus.SUCCESS
                    ));
                }
            }
        }

        notificationService.notify(
                "Transfer " + amount + " completed"
        );
    }
}
