
package banking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateAccountRequest(

        @NotBlank(message = "Account number cannot be empty")
        String number,

        @NotBlank(message = "Owner cannot be empty")
        String owner,

        @NotNull(message = "Initial balance is required")
        @DecimalMin(value = "0.00", message = "Balance cannot be negative")
        BigDecimal initialBalance,

        @NotBlank(message = "Account type cannot be empty")
        String accountType

) {
}
