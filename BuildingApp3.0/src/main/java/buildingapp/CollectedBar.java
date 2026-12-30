package buildingapp;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.math.BigDecimal;
import java.math.RoundingMode;
import javax.swing.JComponent;

public class CollectedBar extends JComponent {
    private String what = "";
    private BigDecimal total = BigDecimal.ZERO;
    private BigDecimal paid = BigDecimal.ZERO;

    public CollectedBar() {
        setPreferredSize(new Dimension(0, 46));
    }

    public void show(String what, BigDecimal total, BigDecimal paid) {
        this.what = what;
        this.total = total;
        this.paid = paid;
        repaint();
    }

    double share() {
        if (total.signum() == 0) {
            return 0;
        }
        return Math.min(1, paid.divide(total, 4, RoundingMode.DOWN).doubleValue());
    }

    String[] parts() {
        return new String[]{"Collected ", Ui.money(paid),
            " of " + Ui.money(total) + "  (" + (int) Math.floor(share() * 100 + 1e-9) + "%)  for " + what};
    }

    String outstanding() {
        return Ui.money(total.subtract(paid).max(BigDecimal.ZERO)) + " outstanding";
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Ui.smooth(g);

        String left = outstanding();
        g2.setFont(Theme.bold(13));
        int leftX = getWidth() - g2.getFontMetrics().stringWidth(left);
        int baseline = g2.getFontMetrics(Theme.font(13)).getAscent();
        g2.setColor(total.compareTo(paid) > 0 ? Theme.DANGER : Theme.ACCENT);
        g2.drawString(left, leftX, baseline);

        String[] parts = parts();
        int x = 0;
        for (int i = 0; i < parts.length; i++) {
            g2.setFont(i == 1 ? Theme.bold(15) : Theme.font(13));
            g2.setColor(i == 1 ? Theme.TEXT : Theme.MUTED);
            FontMetrics fm = g2.getFontMetrics();
            String text = shorten(parts[i], fm, leftX - 16 - x);
            g2.drawString(text, x, baseline);
            x += fm.stringWidth(text);
        }

        int y = getHeight() - 10;
        g2.setColor(Theme.LINE);
        g2.fillRoundRect(0, y, getWidth(), 10, 10, 10);
        g2.setColor(Theme.ACCENT);
        g2.fillRoundRect(0, y, (int) Math.round(getWidth() * share()), 10, 10, 10);
    }

    private static String shorten(String text, FontMetrics fm, int width) {
        if (fm.stringWidth(text) <= width) {
            return text;
        }
        while (!text.isEmpty() && fm.stringWidth(text + "...") > width) {
            text = text.substring(0, text.length() - 1);
        }
        return text + "...";
    }
}
