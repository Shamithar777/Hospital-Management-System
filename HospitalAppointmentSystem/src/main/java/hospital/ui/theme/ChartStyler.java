package hospital.ui.theme;

import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.CategoryLabelPositions;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.labels.StandardCategoryToolTipGenerator;
import org.jfree.chart.labels.StandardPieSectionLabelGenerator;
import org.jfree.chart.labels.StandardPieToolTipGenerator;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PiePlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.LineAndShapeRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.ui.RectangleEdge;

import java.awt.*;
import java.text.NumberFormat;

/**
 * Applies cohesive HAMS 3.0 dark/light theme styling to JFreeChart instances
 * with 1:1 native text rendering (no font stretching), rotated date ticks,
 * non-overlapping pie labels, bottom legends, and crisp tooltips.
 */
public final class ChartStyler {
    private static final Color[] PALETTE = {
        DesignTokens.DARK_PRIMARY,
        DesignTokens.DARK_SECONDARY,
        DesignTokens.INFO,
        DesignTokens.PURPLE,
        DesignTokens.WARNING,
        DesignTokens.SUCCESS,
        DesignTokens.DANGER
    };

    private ChartStyler() {}

    public static ChartPanel styledPanel(JFreeChart chart) {
        style(chart);
        ChartPanel panel = new ChartPanel(chart, true);
        panel.setOpaque(false);
        panel.setBackground(DesignTokens.bgCard());
        panel.setPopupMenu(null);
        // Keep 1:1 native rendering at all window sizes and DPIs so text never stretches or squishes
        panel.setMinimumDrawWidth(10);
        panel.setMinimumDrawHeight(10);
        panel.setMaximumDrawWidth(4096);
        panel.setMaximumDrawHeight(4096);
        return panel;
    }

    public static void style(JFreeChart chart) {
        Color cardBg = DesignTokens.bgCard();
        Color text = DesignTokens.textMain();
        Color subText = DesignTokens.textSecondary();
        Color grid = DesignTokens.softTint(DesignTokens.textSecondary(), 40);

        chart.setBackgroundPaint(cardBg);
        chart.setBorderVisible(false);
        chart.setAntiAlias(true);
        chart.setTextAntiAlias(true);

        if (chart.getTitle() != null) {
            chart.getTitle().setFont(DesignTokens.FONT_H3);
            chart.getTitle().setPaint(text);
            chart.getTitle().setPadding(2, 4, 6, 4);
        }
        if (chart.getLegend() != null) {
            chart.getLegend().setPosition(RectangleEdge.BOTTOM);
            chart.getLegend().setBackgroundPaint(cardBg);
            chart.getLegend().setItemPaint(subText);
            chart.getLegend().setItemFont(DesignTokens.FONT_CAPTION);
            chart.getLegend().setBorder(0, 0, 0, 0);
        }

        if (chart.getPlot() instanceof CategoryPlot) {
            CategoryPlot plot = (CategoryPlot) chart.getPlot();
            plot.setBackgroundPaint(cardBg);
            plot.setOutlineVisible(false);
            plot.setDomainGridlinesVisible(false);
            plot.setRangeGridlinePaint(grid);
            plot.setRangeGridlineStroke(new BasicStroke(0.75f));

            CategoryAxis domainAxis = plot.getDomainAxis();
            domainAxis.setLabelFont(DesignTokens.FONT_CAPTION_BOLD);
            domainAxis.setLabelPaint(subText);
            domainAxis.setTickLabelFont(DesignTokens.FONT_CAPTION);
            domainAxis.setTickLabelPaint(subText);
            domainAxis.setAxisLinePaint(grid);

            if (plot.getOrientation() == PlotOrientation.VERTICAL) {
                domainAxis.setCategoryLabelPositions(CategoryLabelPositions.UP_45);
                domainAxis.setCategoryMargin(0.18);
            } else {
                domainAxis.setMaximumCategoryLabelWidthRatio(0.45f);
                domainAxis.setCategoryMargin(0.22);
            }

            plot.getRangeAxis().setLabelFont(DesignTokens.FONT_CAPTION_BOLD);
            plot.getRangeAxis().setLabelPaint(subText);
            plot.getRangeAxis().setTickLabelFont(DesignTokens.FONT_CAPTION);
            plot.getRangeAxis().setTickLabelPaint(subText);
            plot.getRangeAxis().setAxisLinePaint(grid);
            plot.getRangeAxis().setStandardTickUnits(NumberAxis.createIntegerTickUnits());

            if (plot.getRenderer() instanceof BarRenderer) {
                BarRenderer br = (BarRenderer) plot.getRenderer();
                br.setBarPainter(new StandardBarPainter());
                br.setShadowVisible(false);
                br.setSeriesPaint(0, DesignTokens.primary());
                br.setMaximumBarWidth(0.35);
                br.setDefaultToolTipGenerator(new StandardCategoryToolTipGenerator(
                        "{1}: {2}", NumberFormat.getInstance()));
            } else if (plot.getRenderer() instanceof LineAndShapeRenderer) {
                LineAndShapeRenderer lr = (LineAndShapeRenderer) plot.getRenderer();
                lr.setSeriesPaint(0, DesignTokens.secondary());
                lr.setSeriesStroke(0, new BasicStroke(2.2f));
                lr.setDefaultShapesVisible(true);
                lr.setDefaultToolTipGenerator(new StandardCategoryToolTipGenerator(
                        "{1}: {2}", NumberFormat.getInstance()));
            }
        } else if (chart.getPlot() instanceof PiePlot) {
            @SuppressWarnings("unchecked")
            PiePlot<String> plot = (PiePlot<String>) chart.getPlot();
            plot.setBackgroundPaint(cardBg);
            plot.setOutlineVisible(false);
            plot.setShadowPaint(null);
            plot.setCircular(true);
            plot.setInteriorGap(0.04);
            plot.setSimpleLabels(true);
            plot.setLabelGenerator(new StandardPieSectionLabelGenerator("{2}"));
            plot.setLabelBackgroundPaint(new Color(15, 23, 42, 190));
            plot.setLabelPaint(Color.WHITE);
            plot.setLabelOutlinePaint(null);
            plot.setLabelShadowPaint(null);
            plot.setLabelFont(DesignTokens.FONT_CAPTION_BOLD);
            plot.setToolTipGenerator(new StandardPieToolTipGenerator(
                    "{0}: {1} ({2})", NumberFormat.getInstance(), NumberFormat.getPercentInstance()));
            int i = 0;
            for (String key : plot.getDataset().getKeys()) {
                plot.setSectionPaint(key, PALETTE[i % PALETTE.length]);
                i++;
            }
        }
    }
}
