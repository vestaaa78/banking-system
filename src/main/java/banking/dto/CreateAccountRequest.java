package banking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateAccountRequest(

        @NotBlank(message = "Owner cannot be empty")
        @Size(max = 100, message = "Owner name is too long")
        String owner,

        @NotNull(message = "Initial balance is required")
        @DecimalMin(
                value = "0.00",
                message = "Initial balance cannot be negative"
        )
        @Digits(
                integer = 15,
                fraction = 2,
                message = "Balance must have no more than 2 decimal places"
        )
        BigDecimal initialBalance,

        @NotBlank(message = "Account type cannot be empty")
        @Pattern(
                regexp = "(?i)DEBIT",
                message = "Only DEBIT account type is currently supported"
        )
        String accountType

) {
}
