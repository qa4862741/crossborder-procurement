package com.crossborder.procurement.android.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class Fmt {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.getDefault());
    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault());

    private Fmt() {
    }

    public static String money(BigDecimal amount, String currency) {
        if (amount == null) {
            return "-";
        }
        return (currency == null ? "" : currency + " ")
                + String.format(Locale.US, "%,.2f", amount.setScale(2, RoundingMode.HALF_UP));
    }

    public static String quantity(BigDecimal amount, String unit) {
        if (amount == null) {
            return "-";
        }
        String value = amount.stripTrailingZeros().toPlainString();
        return unit == null ? value : value + " " + unit;
    }

    public static String date(String iso, String timezone) {
        Instant instant = parse(iso);
        if (instant == null) {
            return "-";
        }
        try {
            ZoneId zone = timezone == null || timezone.isBlank() ? ZoneId.systemDefault() : ZoneId.of(timezone);
            return ZonedDateTime.ofInstant(instant, zone).format(DATE_TIME);
        } catch (Exception ex) {
            return ZonedDateTime.ofInstant(instant, ZoneId.systemDefault()).format(DATE_TIME);
        }
    }

    /** Folio date for document headers. */
    public static String today() {
        return LocalDate.now().format(DAY);
    }

    /** Two-digit ledger count so mono columns line up. */
    public static String count(int value) {
        return String.format(Locale.US, "%02d", Math.max(0, value));
    }

    public static Instant parse(String iso) {
        if (iso == null || iso.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(iso);
        } catch (Exception ex) {
            return null;
        }
    }

    public static int progress(BigDecimal total, BigDecimal moq) {
        if (total == null || moq == null || moq.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        return total.multiply(BigDecimal.valueOf(100))
                .divide(moq, 0, RoundingMode.HALF_UP)
                .min(BigDecimal.valueOf(100))
                .intValue();
    }
}
