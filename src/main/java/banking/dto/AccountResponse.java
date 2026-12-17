package banking.dto;

import java.math.BigDecimal;

public record AccountResponse(
        String number,
        String owner,
        BigDecimal balance,
        String type
) {
}