package com.example.bankcards.util;


import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class CardNumberGenerator {

    private static final String VISA_BIN = "400000";
    private static final int CARD_LENGTH = 16;

    public String generate() {
        log.debug("Generating new card number");
        StringBuilder cardNumber = new StringBuilder(VISA_BIN);

        for (int i = 0; i < 9; i++) {
            cardNumber.append((int) (Math.random() * 10));
        }

        int checkDigit = calculateLuhnCheckDigit(cardNumber.toString());
        cardNumber.append(checkDigit);

        String result = cardNumber.toString();

        return result;
    }

    public boolean isValid(String cardNumber) {
        if (cardNumber == null || cardNumber.length() != CARD_LENGTH || !cardNumber.matches("\\d+")) {
            return false;
        }

        int sum = 0;
        boolean doubleDigit = false;

        for (int i = cardNumber.length() - 1; i >= 0; i--) {
            int digit = cardNumber.charAt(i) - '0';

            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }

            sum += digit;
            doubleDigit = !doubleDigit;
        }

        return sum % 10 == 0;
    }

    private int calculateLuhnCheckDigit(String partialNumber) {
        int sum = 0;
        boolean doubleDigit = true;

        for (int i = partialNumber.length() - 1; i >= 0; i--) {
            int digit = partialNumber.charAt(i) - '0';

            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }

            sum += digit;
            doubleDigit = !doubleDigit;
        }

        int checkDigit = (10 - (sum % 10)) % 10;
        return checkDigit;
    }
}
