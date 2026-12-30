package com.sportstore.reporting;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

import com.sportstore.config.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class ReportingPeriodResolver {

    public DateRange resolve(String value, LocalDate from, LocalDate to) {
        Period period;
        try {
            period = Period.valueOf(value == null || value.isBlank()
                    ? Period.MONTH.name()
                    : value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kỳ báo cáo không hợp lệ.");
        }

        LocalDate today = LocalDate.now();
        DateRange range = switch (period) {
            case WEEK -> new DateRange(period,
                    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                    today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)));
            case MONTH -> new DateRange(period, today.withDayOfMonth(1), today.with(TemporalAdjusters.lastDayOfMonth()));
            case YEAR -> new DateRange(period, today.withDayOfYear(1), today.with(TemporalAdjusters.lastDayOfYear()));
            case CUSTOM -> {
                if (from == null || to == null) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Kỳ tùy chọn cần có cả ngày bắt đầu và ngày kết thúc.");
                }
                yield new DateRange(period, from, to);
            }
        };

        if (range.from().isAfter(range.to())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ngày bắt đầu không được sau ngày kết thúc.");
        }
        return range;
    }

    public enum Period {
        WEEK, MONTH, YEAR, CUSTOM
    }

    public record DateRange(Period period, LocalDate from, LocalDate to) {}
}
