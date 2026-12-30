package buildingapp;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.swing.UIManager;

public class Theme {

    public static final Color SIDEBAR        = new Color(0x17332D);
    public static final Color SIDEBAR_ACTIVE = new Color(0x24493F);
    public static final Color SIDEBAR_TEXT   = new Color(0xB9CCC5);
    public static final Color BRASS          = new Color(0xC9973F);

    public static final Color BACKGROUND = new Color(0xF2F4F1);
    public static final Color SURFACE    = Color.WHITE;
    public static final Color STRIPE     = new Color(0xF8FAF8);
    public static final Color LINE       = new Color(0xDDE3DE);
    public static final Color TEXT       = new Color(0x18211E);
    public static final Color MUTED      = new Color(0x66736E);

    public static final Color ACCENT       = new Color(0x1F7A63);
    public static final Color ACCENT_SOFT  = new Color(0xDDF0E8);
    public static final Color WARNING      = new Color(0x8A5A00);
    public static final Color WARNING_SOFT = new Color(0xFBEBC8);
    public static final Color DANGER       = new Color(0xB23A2E);
    public static final Color DANGER_SOFT  = new Color(0xFADFDB);

    private static String titleFamily;

    public static Font font(float size) {
        return UIManager.getFont("defaultFont").deriveFont(size);
    }

    public static Font bold(float size) {
        return font(size).deriveFont(Font.BOLD);
    }

    public static Font title(float size) {
        if (titleFamily == null) {
            List<String> installed = Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
            titleFamily = "";
            for (String family : new String[]{"Avenir Next", "Segoe UI Variable Display", "Segoe UI", "Inter Display"}) {
                if (installed.contains(family)) {
                    titleFamily = family;
                    break;
                }
            }
        }
        return titleFamily.isEmpty() ? bold(size) : new Font(titleFamily, Font.BOLD, Math.round(size));
    }

    public static void install() {
        FlatLaf.setGlobalExtraDefaults(Collections.singletonMap("@accentColor", "#1F7A63"));
        FlatLightLaf.setup();

        UIManager.put("defaultFont", UIManager.getFont("defaultFont").deriveFont(13f));

        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("Component.focusWidth", 0);
        UIManager.put("Component.innerFocusWidth", 1);
        UIManager.put("Component.focusColor", ACCENT);
        UIManager.put("Component.focusedBorderColor", ACCENT);
        UIManager.put("Component.borderColor", new Color(0xC9D1CB));

        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("Label.foreground", TEXT);

        UIManager.put("TextField.margin", new Insets(6, 8, 6, 8));
        UIManager.put("ComboBox.padding", new Insets(6, 8, 6, 8));
        UIManager.put("Button.margin", new Insets(7, 14, 7, 14));
        UIManager.put("TextField.placeholderForeground", new Color(0x98A39E));

        UIManager.put("Table.background", SURFACE);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("Table.selectionBackground", ACCENT_SOFT);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("Table.selectionInactiveBackground", ACCENT_SOFT);
        UIManager.put("Table.selectionInactiveForeground", TEXT);
        UIManager.put("Table.cellFocusColor", ACCENT_SOFT);
        UIManager.put("TableHeader.background", SURFACE);
        UIManager.put("TableHeader.foreground", MUTED);
        UIManager.put("TableHeader.separatorColor", SURFACE);
        UIManager.put("TableHeader.bottomSeparatorColor", LINE);
        UIManager.put("TableHeader.height", 40);
        UIManager.put("TableHeader.cellMargins", new Insets(0, 12, 0, 12));

        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.track", SURFACE);
    }
}
