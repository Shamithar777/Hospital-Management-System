package hospital.ui.components;

import hospital.ui.theme.DesignTokens;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Rounded card surface using centralized DesignTokens background and border colors.
 */
public class ModernCard extends JPanel {
    private final int radius;
    private Color accentStripe;

    public ModernCard() {
        this(new BorderLayout(10, 10), DesignTokens.RADIUS_CARD);
    }

    public ModernCard(LayoutManager layout) {
        this(layout, DesignTokens.RADIUS_CARD);
    }

    public ModernCard(LayoutManager layout, int radius) {
        super(layout);
        this.radius = radius;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
    }

    public void setAccentStripe(Color accentStripe) {
        this.accentStripe = accentStripe;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();

        Shape cardShape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, radius, radius);
        g2.setColor(DesignTokens.bgCard());
        g2.fill(cardShape);

        if (accentStripe != null) {
            Shape oldClip = g2.getClip();
            g2.setClip(cardShape);
            g2.setColor(accentStripe);
            g2.fillRect(0, 0, 4, h);
            g2.setClip(oldClip);
        }

        g2.setColor(DesignTokens.border());
        g2.setStroke(new BasicStroke(1f));
        g2.draw(cardShape);
        g2.dispose();
        super.paintComponent(g);
    }
}
