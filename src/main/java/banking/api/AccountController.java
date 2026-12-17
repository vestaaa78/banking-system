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

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final BankService bankService;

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
        if (!"DEBIT".equalsIgnoreCase(request.accountType())) {
            throw new IllegalArgumentException(
                    "Unsupported account type: " + request.accountType()
            );
        }

        AccountNumber number = new AccountNumber(request.number());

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

    private AccountResponse toResponse(BankAccount account) {
        return new AccountResponse(
                account.getNumber().value(),
                account.getOwner(),
                account.getBalance(),
                account.getClass().getSimpleName()
        );
    }
}
