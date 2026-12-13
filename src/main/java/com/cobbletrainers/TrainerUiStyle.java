package com.cobbletrainers.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

final class TrainerUiStyle {
    static final int INK = 0xff403d45;
    static final int CREAM = 0xfffff8dc;
    static final int BLUE = 0xffa6c8d6;
    static final int BLUE_BORDER = 0xff527c91;
    static final int LEAF = 0xff4b9c56;
    static final int DARK_LEAF = 0xff2c7045;
    static final int LIGHT_LEAF = 0xff8ad073;
    static final int GOLD = 0xfff7dc89;
    static final int DISABLED = 0xffd5d8d4;
    private TrainerUiStyle() { }

    static void panel(DrawContext c, int x, int y, int w, int h,
                      int border, int inner, int fill) {
        c.fill(x, y, x+w, y+h, border);
        c.fill(x+2, y+2, x+w-2, y+h-2, inner);
        c.fill(x+4, y+4, x+w-4, y+h-4, fill);
    }
    static String fit(TextRenderer font, String value, int width) {
        if (value == null) return "";
        if (font.getWidth(value) <= width) return value;
        return font.trimToWidth(value, Math.max(0, width-font.getWidth("..."))) + "...";
    }
    static void text(DrawContext c, TextRenderer font, String value, int x, int y, int color) {
        c.drawText(font, value, x, y, color, false);
    }
    static void button(DrawContext c, TextRenderer font, String label,
                       int x, int y, int w, int h, int fill, boolean enabled) {
        panel(c, x, y, w, h, enabled ? INK : 0xff999c98,
            enabled ? 0xffe9f4e7 : 0xffe8e8e8, enabled ? fill : DISABLED);
        String shown = fit(font, label, w-8);
        text(c, font, shown, x+(w-font.getWidth(shown))/2, y+(h-8)/2,
            enabled ? INK : 0xff858585);
    }
}
