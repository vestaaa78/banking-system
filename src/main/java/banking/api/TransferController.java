
package banking.api;

import banking.application.BankService;
import banking.domain.AccountNumber;
import banking.dto.TransferRequest;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final BankService bankService;

    public TransferController(BankService bankService) {
        this.bankService = bankService;
    }

    @PostMapping
    public ResponseEntity<Void> transfer(
            @Valid @RequestBody TransferRequest request
    ) {
        AccountNumber from = new AccountNumber(request.fromId());
        AccountNumber to = new AccountNumber(request.toId());

        bankService.transfer(
                from,
                to,
                request.amount().doubleValue()
        );

        return ResponseEntity.ok().build();
    }
}
