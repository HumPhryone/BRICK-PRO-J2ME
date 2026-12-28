import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

public class FontCheck {
    public static void main(String[] args) throws Exception {
        System.out.println("Font probe Java: " + System.getProperty("java.version"));
        System.out.println("Font probe home: " + System.getProperty("java.home"));
        Font physical = Font.createFont(Font.TRUETYPE_FONT, new File(args[0])).deriveFont(16f);
        BufferedImage img = new BufferedImage(160, 32, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            for (Font f : new Font[]{physical, new Font("Dialog", Font.PLAIN, 16),
                    new Font("SansSerif", Font.PLAIN, 16), new Font("Monospaced", Font.PLAIN, 16)}) {
                g.setFont(f);
                int width = g.getFontMetrics().stringWidth("Java 123");
                if (width <= 0) throw new IllegalStateException("Font width zero: " + f);
                g.drawString("Java 123", 1, 17);
                System.out.println("Font OK: " + f.getFontName() + ", width=" + width);
            }
        } finally { g.dispose(); }
        System.out.println("FONT_PROBE_OK");
    }
}
