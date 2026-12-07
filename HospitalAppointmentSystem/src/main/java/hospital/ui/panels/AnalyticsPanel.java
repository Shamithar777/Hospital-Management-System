package hospital.ui.panels;

import hospital.service.AnalyticsService;
import hospital.ui.ThemeManager;
import hospital.ui.components.*;
import hospital.ui.theme.AppIcons;
import hospital.ui.theme.ChartStyler;
import hospital.ui.theme.DesignTokens;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;

import javax.swing.*;
import java.awt.*;
import java.util.Map;

/**
 * HAMS 3.0 Intelligent Analytics & Statistical Demand Predictions module.
 */
public class AnalyticsPanel extends BasePanel {
    private final AnalyticsService analytics = new AnalyticsService();

    private StatCard forecastCard, confidenceCard, cancelRateCard, waitCard;
    private JTextArea insightsArea;
    private JPanel chartsPanel;

    public AnalyticsPanel() {
        PageHeader header = new PageHeader(
                "Intelligent Analytics & Demand Estimates",
                "Statistical moving-average forecast (not ML) and operational workload insights");
        ModernButton refreshBtn = new ModernButton("Refresh", ModernButton.Variant.PRIMARY,
                AppIcons.of(AppIcons.Type.REFRESH, 14, Color.WHITE));
        refreshBtn.addActionListener(e -> refreshData());
        header.addAction(refreshBtn);
        add(header, BorderLayout.NORTH);

        JPanel kpiRow = new JPanel(new GridLayout(1, 4, 12, 0));
        kpiRow.setOpaque(false);
        forecastCard = new StatCard("Next 7d Daily Forecast", AppIcons.Type.ANALYTICS, DesignTokens.primary());
        confidenceCard = new StatCard("Estimate Confidence", AppIcons.Type.CHECK, DesignTokens.secondary());
        cancelRateCard = new StatCard("Cancellation Rate", AppIcons.Type.ALERT, DesignTokens.DANGER);
        waitCard = new StatCard("Avg Queue Wait", AppIcons.Type.CLOCK, DesignTokens.WARNING);
        kpiRow.add(forecastCard);
        kpiRow.add(confidenceCard);
        kpiRow.add(cancelRateCard);
        kpiRow.add(waitCard);

        ModernCard insightCard = new ModernCard(new BorderLayout(0, 6));
        JLabel insTitle = new JLabel("Explainable Statistical Breakdown");
        insTitle.setFont(DesignTokens.FONT_H3);
        insTitle.setForeground(DesignTokens.textMain());
        insightsArea = new JTextArea(5, 50);
        insightsArea.setEditable(false);
        insightsArea.setFont(DesignTokens.FONT_MONO);
        insightCard.add(insTitle, BorderLayout.NORTH);
        insightCard.add(new JScrollPane(insightsArea), BorderLayout.CENTER);

        JPanel topBox = new JPanel(new BorderLayout(0, 12));
        topBox.setOpaque(false);
        topBox.add(kpiRow, BorderLayout.NORTH);
        topBox.add(insightCard, BorderLayout.CENTER);

        chartsPanel = new JPanel(new GridLayout(1, 2, 12, 0));
        chartsPanel.setOpaque(false);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        center.add(topBox, BorderLayout.NORTH);
        center.add(chartsPanel, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        ThemeManager.addThemeListener(this::refreshData);
    }

    @Override
    public void refreshData() {
        runAsync(() -> {
            Payload p = new Payload();
            p.stats = analytics.getDashboardStats(null, null);
            p.forecast = analytics.computeDemandForecast();
            p.byDoctor = analytics.getAppointmentsByDoctor(null, null);
            p.peakHours = analytics.getPeakBookingHours();
            p.byDept = analytics.getAppointmentsByDepartment(null, null);
            return p;
        }, p -> {
            double cancelRate = p.stats.totalAppointments == 0 ? 0.0
                    : (p.stats.cancelledAppointments * 100.0 / p.stats.totalAppointments);

            forecastCard.setMetric(p.forecast.predictedNext7DaysDailyAvg + " / day", p.forecast.trendDirection);
            confidenceCard.setMetric(p.forecast.confidencePercent + "%", "Statistical");
            cancelRateCard.setMetric(String.format("%.1f%%", cancelRate), p.stats.cancelledAppointments + " total");
            waitCard.setMetric(String.format("%.1f min", p.stats.avgWaitMins), "Today");

            String topDept = p.byDept.isEmpty() ? "N/A" : p.byDept.entrySet().iterator().next().getKey();
            String topDoc = p.byDoctor.isEmpty() ? "N/A" : p.byDoctor.entrySet().iterator().next().getKey();
            String peakHour = p.peakHours.isEmpty() ? "N/A" : p.peakHours.entrySet().iterator().next().getKey();

            insightsArea.setText(
                    p.forecast.explanation + "\n"
                    + String.format("• Busiest Department     : %s%n", topDept)
                    + String.format("• Busiest Doctor         : %s%n", topDoc)
                    + String.format("• Peak Booking Slot      : %s%n", peakHour)
                    + "• Note: Demand figures are historical statistical estimates, not machine learning.");

            chartsPanel.removeAll();
            DefaultCategoryDataset docDs = new DefaultCategoryDataset();
            p.byDoctor.forEach((k, v) -> docDs.addValue(v, "Appointments", k));
            JFreeChart docChart = ChartFactory.createBarChart("Doctor Workload", "Doctor", "Appointments",
                    docDs, PlotOrientation.HORIZONTAL, false, true, false);
            ModernCard docCard = new ModernCard(new BorderLayout());
            docCard.add(ChartStyler.styledPanel(docChart), BorderLayout.CENTER);
            chartsPanel.add(docCard);

            DefaultCategoryDataset hrDs = new DefaultCategoryDataset();
            p.peakHours.forEach((k, v) -> hrDs.addValue(v, "Bookings", k));
            JFreeChart hrChart = ChartFactory.createBarChart("Peak Booking Hours", "Time Slot", "Count",
                    hrDs, PlotOrientation.VERTICAL, false, true, false);
            ModernCard hrCard = new ModernCard(new BorderLayout());
            hrCard.add(ChartStyler.styledPanel(hrChart), BorderLayout.CENTER);
            chartsPanel.add(hrCard);

            chartsPanel.revalidate();
            chartsPanel.repaint();
        });
    }

    private static class Payload {
        AnalyticsService.DashboardStats stats;
        AnalyticsService.ForecastResult forecast;
        Map<String, Integer> byDoctor;
        Map<String, Integer> peakHours;
        Map<String, Integer> byDept;
    }
}
