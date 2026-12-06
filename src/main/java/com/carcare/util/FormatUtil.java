package com.carcare.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * FormatUtil: Tiện ích định dạng tiền tệ và ngày giờ chuẩn mực Việt Nam.
 */
public final class FormatUtil {

    public static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private FormatUtil() {}

    /**
     * Định dạng số tiền sang chuỗi tiền tệ Việt Nam (ví dụ: 150.000 ₫)
     */
    public static String formatCurrency(BigDecimal amount) {
        if (amount == null) return "0 ₫";
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("vi", "VN"));
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        DecimalFormat formatter = new DecimalFormat("###,###", symbols);
        return formatter.format(amount) + " ₫";
    }

    /**
     * Định dạng LocalDateTime thành "dd/MM/yyyy HH:mm"
     */
    public static String formatDateTime(LocalDateTime dateTime) {
        if (dateTime == null) return "";
        return dateTime.format(DATE_TIME_FORMATTER);
    }

}
