package com.sportstore.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.sportstore.reporting.ReportingPeriodResolver;
import com.sportstore.reporting.ReportingPeriodResolver.DateRange;
import com.sportstore.reporting.ReportingPeriodResolver.Period;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminReportService {

    private final AdminReportRepository reports;
    private final ReportingPeriodResolver periodResolver;

    public AdminReportService(AdminReportRepository reports, ReportingPeriodResolver periodResolver) {
        this.reports = reports;
        this.periodResolver = periodResolver;
    }

    @Transactional(readOnly = true)
    public RevenueReport getRevenueReport(String period, LocalDate from, LocalDate to) {
        DateRange range = periodResolver.resolve(period, from, to);
        Object[] summary = reports.getSummary(range.from(), range.to());
        BigDecimal totalRevenue = decimal(summary[0]);
        long orderCount = number(summary[1]);
        BigDecimal avgOrderValue = orderCount == 0
                ? BigDecimal.ZERO
                : decimal(summary[4]).divide(BigDecimal.valueOf(orderCount), 0, RoundingMode.HALF_UP);
        ChannelRevenue channelRevenue = new ChannelRevenue(decimal(summary[2]), decimal(summary[3]));
        BigDecimal adminSales = decimal(summary[5]);
        BigDecimal sellerCommission = decimal(summary[6]);

        BigDecimal purchaseCost = decimal(reports.getPurchaseSummary(range.from(), range.to())[0]);
        BigDecimal profit = totalRevenue.subtract(purchaseCost);
        List<Object[]> revenueRows = reports.getDailyRevenue(range.from(), range.to());
        List<DailyRevenue> breakdown = revenueRows.stream()
                .map(row -> new DailyRevenue(
                        date(row[0]).toString(),
                        decimal(row[1]),
                        decimal(row[2]),
                        decimal(row[3]),
                        number(row[4]),
                        decimal(row[5]),
                        decimal(row[6])))
                .toList();
        List<TopProduct> topProducts = reports.getTopProducts(range.from(), range.to()).stream()
                .map(row -> new TopProduct(
                        row[0] != null ? ((Number) row[0]).longValue() : null,
                        row[1] != null ? row[1].toString() : "",
                        number(row[2]),
                        decimal(row[3])))
                .toList();

        return new RevenueReport(
                range.period().name(),
                range.from(),
                range.to(),
                totalRevenue,
                orderCount,
                avgOrderValue,
                channelRevenue,
                purchaseCost,
                adminSales,
                sellerCommission,
                profit,
                breakdown,
                topProducts,
                buildChart(range, revenueRows,
                        reports.getDailyPurchaseCost(range.from(), range.to())));
    }

    private List<ChartPoint> buildChart(DateRange range, List<Object[]> revenueRows, List<Object[]> purchaseRows) {
        Granularity granularity = granularity(range);
        LocalDate firstBucket = bucketStart(range.from(), granularity);
        Map<LocalDate, ChartAmounts> amounts = new LinkedHashMap<>();
        for (LocalDate bucket = firstBucket; !bucket.isAfter(range.to()); bucket = nextBucket(bucket, granularity)) {
            amounts.put(bucket, new ChartAmounts());
        }

        for (Object[] row : revenueRows) {
            ChartAmounts bucket = amounts.get(bucketStart(date(row[0]), granularity));
            bucket.adminSales = bucket.adminSales.add(decimal(row[5]));
            bucket.sellerCommission = bucket.sellerCommission.add(decimal(row[6]));
        }
        for (Object[] row : purchaseRows) {
            LocalDate bucket = bucketStart(date(row[0]), granularity);
            amounts.get(bucket).purchaseCost = amounts.get(bucket).purchaseCost.add(decimal(row[1]));
        }

        List<ChartPoint> points = new ArrayList<>();
        amounts.forEach((bucket, values) -> {
            LocalDate bucketFrom = bucket.isBefore(range.from()) ? range.from() : bucket;
            LocalDate bucketTo = bucketEnd(bucket, granularity).isAfter(range.to())
                    ? range.to()
                    : bucketEnd(bucket, granularity);
            points.add(new ChartPoint(
                    label(bucketFrom, bucketTo, granularity),
                    bucketFrom,
                    bucketTo,
                    values.purchaseCost,
                    values.adminSales,
                    values.sellerCommission,
                    values.adminSales.add(values.sellerCommission).subtract(values.purchaseCost)));
        });
        return points;
    }

    private Granularity granularity(DateRange range) {
        return switch (range.period()) {
            case WEEK -> Granularity.DAY;
            case MONTH -> Granularity.TEN_DAY;
            case YEAR -> Granularity.MONTH;
            case CUSTOM -> {
                long days = ChronoUnit.DAYS.between(range.from(), range.to()) + 1;
                yield days <= 31 ? Granularity.DAY : days <= 120 ? Granularity.WEEK : Granularity.MONTH;
            }
        };
    }

    private LocalDate bucketStart(LocalDate date, Granularity granularity) {
        return switch (granularity) {
            case DAY -> date;
            case WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case TEN_DAY -> date.withDayOfMonth(date.getDayOfMonth() <= 10
                    ? 1
                    : date.getDayOfMonth() <= 20 ? 11 : 21);
            case MONTH -> date.withDayOfMonth(1);
        };
    }

    private LocalDate nextBucket(LocalDate date, Granularity granularity) {
        return switch (granularity) {
            case DAY -> date.plusDays(1);
            case WEEK -> date.plusWeeks(1);
            case TEN_DAY -> date.getDayOfMonth() == 1 || date.getDayOfMonth() == 11
                    ? date.plusDays(10)
                    : date.plusMonths(1).withDayOfMonth(1);
            case MONTH -> date.plusMonths(1);
        };
    }

    private LocalDate bucketEnd(LocalDate date, Granularity granularity) {
        return switch (granularity) {
            case DAY -> date;
            case WEEK -> date.plusDays(6);
            case TEN_DAY -> date.getDayOfMonth() == 1
                    ? date.withDayOfMonth(10)
                    : date.getDayOfMonth() == 11
                            ? date.withDayOfMonth(20)
                            : date.with(TemporalAdjusters.lastDayOfMonth());
            case MONTH -> date.with(TemporalAdjusters.lastDayOfMonth());
        };
    }

    private String label(LocalDate from, LocalDate to, Granularity granularity) {
        return switch (granularity) {
            case DAY -> shortDate(from);
            case WEEK -> shortDate(from) + " - " + shortDate(to);
            case TEN_DAY -> shortDate(from) + " - " + shortDate(to);
            case MONTH -> "T" + from.getMonthValue();
        };
    }

    private String shortDate(LocalDate date) {
        return date.getDayOfMonth() + "/" + date.getMonthValue();
    }

    private LocalDate date(Object value) {
        if (value instanceof java.sql.Date sqlDate) return sqlDate.toLocalDate();
        if (value instanceof LocalDate localDate) return localDate;
        return LocalDate.parse(value.toString());
    }

    private BigDecimal decimal(Object value) {
        return value != null ? new BigDecimal(value.toString()) : BigDecimal.ZERO;
    }

    private long number(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private enum Granularity {
        DAY, WEEK, TEN_DAY, MONTH
    }

    private static class ChartAmounts {
        private BigDecimal purchaseCost = BigDecimal.ZERO;
        private BigDecimal adminSales = BigDecimal.ZERO;
        private BigDecimal sellerCommission = BigDecimal.ZERO;
    }

    public record RevenueReport(
            String period,
            LocalDate from,
            LocalDate to,
            BigDecimal totalRevenue,
            long orderCount,
            BigDecimal avgOrderValue,
            ChannelRevenue revenueByChannel,
            BigDecimal purchaseCost,
            BigDecimal adminSales,
            BigDecimal sellerCommission,
            BigDecimal profit,
            List<DailyRevenue> breakdown,
            List<TopProduct> topProducts,
            List<ChartPoint> chart) {}

    public record ChannelRevenue(BigDecimal online, BigDecimal pos) {}

    public record DailyRevenue(
            String date,
            BigDecimal revenue,
            BigDecimal onlineRevenue,
            BigDecimal posRevenue,
            long orders,
            BigDecimal adminSales,
            BigDecimal sellerCommission) {}

    public record TopProduct(Long variantId, String productName, long quantitySold, BigDecimal revenue) {}

    public record ChartPoint(
            String label,
            LocalDate from,
            LocalDate to,
            BigDecimal purchaseCost,
            BigDecimal adminSales,
            BigDecimal sellerCommission,
            BigDecimal profit) {}
}
