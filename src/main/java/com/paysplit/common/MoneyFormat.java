package com.paysplit.common;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.Locale;

/** Formats integer minor units for humans (emails, receipts). Only used for display, never for arithmetic. */
public final class MoneyFormat {

    private MoneyFormat() {
    }

    public static String format(long minor, String currency) {
        Currency c = Currency.getInstance(currency);
        NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-NG"));
        nf.setCurrency(c);
        int digits = c.getDefaultFractionDigits();
        nf.setMinimumFractionDigits(digits);
        nf.setMaximumFractionDigits(digits);
        return nf.format(BigDecimal.valueOf(minor, digits));
    }
}
