package src.ui;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The small menu icons, drawn with Java 2D (no image files).
 * Every icon uses the same filled style and the same 18 x 18 box,
 * and takes its colour from the menu item it sits in.
 */
public final class Icons {

    private Icons() {
    }

    /** Which picture to draw. */
    public enum Kind {
        NONE, DASHBOARD, SALES, INVENTORY, REPORTS, SETTINGS
    }

    public static void draw(Graphics2D g, Kind kind, double x, double y, double s, Color color) {

        Graphics2D g2 = (Graphics2D) g.create();

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setColor(color);

        switch (kind) {
            case DASHBOARD:
                dashboard(g2, x, y, s);
                break;
            case SALES:
                cart(g2, x, y, s, color);
                break;
            case INVENTORY:
                box(g2, x, y, s, color);
                break;
            case REPORTS:
                chart(g2, x, y, s);
                break;
            case SETTINGS:
                gear(g2, x, y, s);
                break;
            default:
                break;
        }

        g2.dispose();
    }

    // -----------------------------------------------------

    /** Four tiles. */
    private static void dashboard(Graphics2D g2, double x, double y, double s) {

        double gap = s * 0.2;
        double cell = (s - gap) / 2;
        double arc = s * 0.17;

        g2.fill(new RoundRectangle2D.Double(x, y, cell, cell, arc, arc));
        g2.fill(new RoundRectangle2D.Double(x + cell + gap, y, cell, cell, arc, arc));
        g2.fill(new RoundRectangle2D.Double(x, y + cell + gap, cell, cell, arc, arc));
        g2.fill(new RoundRectangle2D.Double(x + cell + gap, y + cell + gap, cell, cell, arc, arc));
    }

    /** Shopping cart (sales). */
    private static void cart(Graphics2D g2, double x, double y, double s, Color color) {

        double u = s / 18.0;

        // handle and frame
        g2.setStroke(new BasicStroke((float) (1.9 * u), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        Path2D frame = new Path2D.Double();
        frame.moveTo(x + 0.8 * u, y + 2.2 * u);
        frame.lineTo(x + 3.4 * u, y + 2.2 * u);
        frame.lineTo(x + 5.6 * u, y + 12.2 * u);
        frame.lineTo(x + 15.2 * u, y + 12.2 * u);
        g2.draw(frame);

        // basket
        Path2D basket = new Path2D.Double();
        basket.moveTo(x + 4.1 * u, y + 4.6 * u);
        basket.lineTo(x + 17.2 * u, y + 4.6 * u);
        basket.lineTo(x + 15.5 * u, y + 10.4 * u);
        basket.lineTo(x + 5.4 * u, y + 10.4 * u);
        basket.closePath();
        g2.fill(basket);

        // wheels
        g2.fill(new Ellipse2D.Double(x + 5.4 * u, y + 13.6 * u, 3.4 * u, 3.4 * u));
        g2.fill(new Ellipse2D.Double(x + 12.4 * u, y + 13.6 * u, 3.4 * u, 3.4 * u));
    }

    /** A cube with three shaded faces (inventory / stock). */
    private static void box(Graphics2D g2, double x, double y, double s, Color color) {

        double cx = x + s / 2;

        Path2D top = new Path2D.Double();
        top.moveTo(cx, y);
        top.lineTo(x + s, y + s * 0.25);
        top.lineTo(cx, y + s * 0.5);
        top.lineTo(x, y + s * 0.25);
        top.closePath();

        Path2D left = new Path2D.Double();
        left.moveTo(x, y + s * 0.31);
        left.lineTo(cx - s * 0.03, y + s * 0.56);
        left.lineTo(cx - s * 0.03, y + s);
        left.lineTo(x, y + s * 0.75);
        left.closePath();

        Path2D right = new Path2D.Double();
        right.moveTo(x + s, y + s * 0.31);
        right.lineTo(cx + s * 0.03, y + s * 0.56);
        right.lineTo(cx + s * 0.03, y + s);
        right.lineTo(x + s, y + s * 0.75);
        right.closePath();

        g2.setColor(Theme.alpha(color, 255));
        g2.fill(top);
        g2.setColor(Theme.alpha(color, 150));
        g2.fill(left);
        g2.setColor(Theme.alpha(color, 205));
        g2.fill(right);
    }

    /** Three rising bars (reports). */
    private static void chart(Graphics2D g2, double x, double y, double s) {

        double u = s / 18.0;
        double w = 4.2 * u;
        double bottom = y + s - 0.5 * u;
        double arc = 1.6 * u;

        g2.fill(new RoundRectangle2D.Double(x + 1.0 * u, bottom - 7.5 * u, w, 7.5 * u, arc, arc));
        g2.fill(new RoundRectangle2D.Double(x + 6.9 * u, bottom - 12.0 * u, w, 12.0 * u, arc, arc));
        g2.fill(new RoundRectangle2D.Double(x + 12.8 * u, bottom - 16.5 * u, w, 16.5 * u, arc, arc));
    }

    /** Gear (settings). */
    private static void gear(Graphics2D g2, double x, double y, double s) {

        double cx = x + s / 2.0;
        double cy = y + s / 2.0;

        Area gear = new Area(new Ellipse2D.Double(cx - s * 0.34, cy - s * 0.34, s * 0.68, s * 0.68));

        for (int i = 0; i < 8; i++) {

            Area tooth = new Area(
                    new RoundRectangle2D.Double(cx - s * 0.10, cy - s / 2.0, s * 0.20, s * 0.30, 2, 2));

            tooth.transform(AffineTransform.getRotateInstance(Math.toRadians(i * 45), cx, cy));
            gear.add(tooth);
        }

        gear.subtract(new Area(new Ellipse2D.Double(cx - s * 0.16, cy - s * 0.16, s * 0.32, s * 0.32)));

        g2.fill(gear);
    }
}
