package banking.api;

import banking.application.BankService;
import banking.domain.AccountNumber;
import banking.domain.BankAccount;
import banking.domain.DebitAccount;
import banking.dto.AccountResponse;
import banking.dto.CreateAccountRequest;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.net.URI;
import java.security.SecureRandom;
import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final BankService bankService;
    private final SecureRandom random = new SecureRandom();

    public AccountController(BankService bankService) {
        this.bankService = bankService;
    }

    @GetMapping
    public List<AccountResponse> getAllAccounts() {
        return bankService.findAccounts(account -> true)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> getAccount(
            @PathVariable String id
    ) {
        AccountNumber number = new AccountNumber(id);

        BankAccount account = bankService.findAccount(number);

        if (account == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(toResponse(account));
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(
            @Valid @RequestBody CreateAccountRequest request
    ) {
        AccountNumber number = generateAccountNumber();

        BankAccount account = new DebitAccount(
                number,
                request.owner(),
                request.initialBalance().doubleValue()
        );

        bankService.openAccount(account);

        AccountResponse response = toResponse(account);

        URI location = URI.create(
                "/api/accounts/" + number.value()
        );

        return ResponseEntity
                .created(location)
                .body(response);
    }

    private AccountNumber generateAccountNumber() {
        for (int attempt = 0; attempt < 100; attempt++) {
            String value = String.format(
                    "%010d",
                    random.nextInt(1_000_000_000)
            );

            AccountNumber number = new AccountNumber(value);

            if (bankService.findAccount(number) == null) {
                return number;
            }
        }

        throw new IllegalStateException(
                "Could not generate a unique account number"
        );
    }

    private AccountResponse toResponse(BankAccount account) {
        return new AccountResponse(
                account.getNumber().value(),
                account.getOwner(),
                BigDecimal.valueOf(account.getBalance()),
                account.getClass().getSimpleName()
        );
    }
}