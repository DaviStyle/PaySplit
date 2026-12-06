package com.paysplit.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

/** A pay cycle is a calendar month in the user's own timezone, keyed "YYYY-MM". */
public final class PayCycle {

    private PayCycle() {
    }

    public static String keyFor(Instant instant, ZoneId zone) {
        return YearMonth.from(instant.atZone(zone)).toString();
    }

    /** The salary day in a given month, clamped for short months (day 31 in February becomes the 28th/29th). */
    public static LocalDate salaryDate(YearMonth month, int salaryDay) {
        return month.atDay(Math.min(salaryDay, month.lengthOfMonth()));
    }
}
