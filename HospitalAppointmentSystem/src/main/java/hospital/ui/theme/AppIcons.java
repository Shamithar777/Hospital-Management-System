package hospital.ui.theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Clean Lucide-style vector icons rendered via Graphics2D (no external icon font dependency).
 */
public final class AppIcons {

    public enum Type {
        DASHBOARD, CALENDAR, PATIENTS, DOCTOR, DEPARTMENT, QUEUE,
        RECORDS, PRESCRIPTION, BILLING, ANALYTICS, REPORTS, BELL,
        STAFF, SHIELD, SETTINGS, LOGOUT, SEARCH, SUN, MOON, MENU,
        PLUS, REFRESH, CHECK, ALERT, CLOCK, REVENUE, HOSPITAL, QR
    }

    private AppIcons() {}

    public static Icon of(Type type, int size, Color color) {
        return new VectorIcon(type, size, color);
    }

    public static Icon themed(Type type, int size) {
        return new VectorIcon(type, size, null);
    }

    private static final class VectorIcon implements Icon {
        private final Type type;
        private final int size;
        private final Color fixedColor;

        VectorIcon(Type type, int size, Color fixedColor) {
            this.type = type;
            this.size = size;
            this.fixedColor = fixedColor;
        }

        @Override
        public int getIconWidth() { return size; }

        @Override
        public int getIconHeight() { return size; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.translate(x, y);

            float s = size / 24.0f;
            g2.scale(s, s);
            g2.setColor(fixedColor != null ? fixedColor : DesignTokens.textSecondary());
            g2.setStroke(new BasicStroke(1.85f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            switch (type) {
                case DASHBOARD:
                    g2.draw(new RoundRectangle2D.Float(3, 3, 7, 9, 2, 2));
                    g2.draw(new RoundRectangle2D.Float(14, 3, 7, 5, 2, 2));
                    g2.draw(new RoundRectangle2D.Float(14, 12, 7, 9, 2, 2));
                    g2.draw(new RoundRectangle2D.Float(3, 16, 7, 5, 2, 2));
                    break;
                case CALENDAR:
                    g2.draw(new RoundRectangle2D.Float(3, 4, 18, 17, 2, 2));
                    g2.drawLine(3, 10, 21, 10);
                    g2.drawLine(8, 2, 8, 6);
                    g2.drawLine(16, 2, 16, 6);
                    break;
                case PATIENTS:
                case STAFF:
                    g2.draw(new Ellipse2D.Float(6, 4, 7, 7));
                    g2.draw(new Arc2D.Float(3, 14, 13, 8, 0, 180, Arc2D.OPEN));
                    g2.draw(new Arc2D.Float(13, 5, 5, 5, -90, 180, Arc2D.OPEN));
                    g2.draw(new Arc2D.Float(14, 14, 7, 7, 0, 90, Arc2D.OPEN));
                    break;
                case DOCTOR:
                    g2.draw(new Ellipse2D.Float(8, 3, 8, 8));
                    g2.draw(new Arc2D.Float(4, 14, 16, 8, 0, 180, Arc2D.OPEN));
                    g2.drawLine(12, 16, 12, 20);
                    g2.drawLine(10, 18, 14, 18);
                    break;
                case DEPARTMENT:
                case HOSPITAL:
                    g2.draw(new RoundRectangle2D.Float(4, 3, 16, 18, 2, 2));
                    g2.drawLine(12, 7, 12, 13);
                    g2.drawLine(9, 10, 15, 10);
                    g2.drawLine(9, 21, 9, 17);
                    g2.drawLine(15, 21, 15, 17);
                    break;
                case QUEUE:
                case CLOCK:
                    g2.draw(new Ellipse2D.Float(3, 3, 18, 18));
                    g2.drawLine(12, 7, 12, 12);
                    g2.drawLine(12, 12, 16, 14);
                    break;
                case RECORDS:
                case REPORTS:
                    g2.draw(new RoundRectangle2D.Float(5, 3, 14, 18, 2, 2));
                    g2.drawLine(9, 8, 15, 8);
                    g2.drawLine(9, 12, 15, 12);
                    g2.drawLine(9, 16, 13, 16);
                    break;
                case PRESCRIPTION:
                    g2.draw(new RoundRectangle2D.Float(6, 3, 12, 18, 2, 2));
                    g2.drawLine(9, 9, 15, 9);
                    g2.drawLine(12, 6, 12, 12);
                    g2.drawLine(9, 16, 15, 16);
                    break;
                case BILLING:
                case REVENUE:
                    g2.draw(new RoundRectangle2D.Float(3, 5, 18, 14, 2, 2));
                    g2.drawLine(3, 10, 21, 10);
                    g2.drawLine(7, 15, 11, 15);
                    break;
                case ANALYTICS:
                    g2.drawLine(4, 20, 20, 20);
                    g2.drawLine(7, 20, 7, 13);
                    g2.drawLine(12, 20, 12, 7);
                    g2.drawLine(17, 20, 17, 10);
                    break;
                case BELL:
                    g2.draw(new Arc2D.Float(5, 4, 14, 14, 0, 180, Arc2D.OPEN));
                    g2.drawLine(5, 11, 4, 16);
                    g2.drawLine(19, 11, 20, 16);
                    g2.drawLine(4, 16, 20, 16);
                    g2.draw(new Arc2D.Float(10, 17, 4, 3, 180, 180, Arc2D.OPEN));
                    break;
                case SHIELD:
                    Path2D shield = new Path2D.Float();
                    shield.moveTo(12, 3);
                    shield.lineTo(19, 6);
                    shield.lineTo(19, 12);
                    shield.quadTo(19, 18, 12, 21);
                    shield.quadTo(5, 18, 5, 12);
                    shield.lineTo(5, 6);
                    shield.closePath();
                    g2.draw(shield);
                    break;
                case SETTINGS:
                    g2.draw(new Ellipse2D.Float(8, 8, 8, 8));
                    g2.draw(new Ellipse2D.Float(4, 4, 16, 16));
                    break;
                case LOGOUT:
                    g2.drawLine(9, 4, 5, 4);
                    g2.drawLine(5, 4, 5, 20);
                    g2.drawLine(5, 20, 9, 20);
                    g2.drawLine(10, 12, 20, 12);
                    g2.drawLine(16, 8, 20, 12);
                    g2.drawLine(16, 16, 20, 12);
                    break;
                case SEARCH:
                    g2.draw(new Ellipse2D.Float(4, 4, 12, 12));
                    g2.draw(new Line2D.Float(14.5f, 14.5f, 20f, 20f));
                    break;
                case SUN:
                    g2.draw(new Ellipse2D.Float(8, 8, 8, 8));
                    for (int a = 0; a < 360; a += 45) {
                        double rad = Math.toRadians(a);
                        g2.draw(new Line2D.Double(12 + 6 * Math.cos(rad), 12 + 6 * Math.sin(rad),
                                12 + 9 * Math.cos(rad), 12 + 9 * Math.sin(rad)));
                    }
                    break;
                case MOON:
                    g2.draw(new Arc2D.Float(4, 4, 16, 16, 40, 240, Arc2D.OPEN));
                    break;
                case MENU:
                    g2.drawLine(4, 6, 20, 6);
                    g2.drawLine(4, 12, 20, 12);
                    g2.drawLine(4, 18, 20, 18);
                    break;
                case PLUS:
                    g2.drawLine(12, 5, 12, 19);
                    g2.drawLine(5, 12, 19, 12);
                    break;
                case REFRESH:
                    g2.draw(new Arc2D.Float(4, 4, 16, 16, 30, 280, Arc2D.OPEN));
                    g2.drawLine(18, 4, 19, 9);
                    g2.drawLine(14, 9, 19, 9);
                    break;
                case CHECK:
                    g2.drawLine(5, 12, 10, 17);
                    g2.drawLine(10, 17, 19, 7);
                    break;
                case ALERT:
                    Path2D tri = new Path2D.Float();
                    tri.moveTo(12, 3);
                    tri.lineTo(21, 19);
                    tri.lineTo(3, 19);
                    tri.closePath();
                    g2.draw(tri);
                    g2.drawLine(12, 9, 12, 13);
                    g2.draw(new Line2D.Float(12f, 16f, 12f, 16.5f));
                    break;
                case QR:
                    g2.draw(new RoundRectangle2D.Float(3, 3, 7, 7, 1, 1));
                    g2.draw(new RoundRectangle2D.Float(14, 3, 7, 7, 1, 1));
                    g2.draw(new RoundRectangle2D.Float(3, 14, 7, 7, 1, 1));
                    g2.drawLine(14, 14, 20, 14);
                    g2.drawLine(14, 14, 14, 20);
                    g2.drawLine(18, 18, 20, 20);
                    break;
            }
            g2.dispose();
        }
    }
}
