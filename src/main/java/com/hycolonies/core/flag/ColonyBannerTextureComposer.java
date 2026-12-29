package com.hycolonies.core.flag;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

/**
 * Composes a 64x128 colony banner texture from the banner_v1 sources:
 * banner_base_64x128.png, banner_shade_64x128.png and masks/emblem_&lt;pattern&gt;_32.png.
 *
 * <p>This is the seam for a later runtime texture pack. Today the same algorithm runs at build
 * time in tools/gen_flag_assets.py and the results are shipped as
 * Common/Blocks/HyColonies/Banners/HyColonies_Banner_&lt;pattern&gt;_&lt;primary&gt;_&lt;secondary&gt;.png.
 * A runtime pack can call {@link #composePng(ColonyFlag)} and register the bytes instead of
 * reading the pre-baked file named by {@link FlagAssets#bannerTexturePath(ColonyFlag)}.</p>
 *
 * <p>Contract (docs/art/flags/BANNER_APPROACH.md, matching the banner_v1 examples pixel for pixel):
 * cloth is the opaque (220,220,220) region of the base, x 10..41, y 18..111.
 * Border = primary * 0.62 when lx is 0 or 31, y is 18, or the pixel below is outside the cloth.
 * Secondary trim when lx is 1 or 30, y is 20 or 21, or y &gt;= 92 and the pixel 3 below is outside.
 * Otherwise primary. The tinted 32x32 emblem is placed at (10, 34). Cloth RGB is then multiplied
 * by the shade map with integer division by 255.</p>
 */
public final class ColonyBannerTextureComposer {

    public static final String RESOURCE_DIR = "Common/Blocks/HyColonies/Banners/";
    public static final int WIDTH = 64;
    public static final int HEIGHT = 128;

    private static final int CLOTH_GREY = 220;
    private static final double BORDER_FACTOR = 0.62;
    private static final double SHADE = 0.74;

    private ColonyBannerTextureComposer() {
    }

    public static byte[] composePng(ColonyFlag flag) throws IOException {
        ColonyFlag f = flag == null ? new ColonyFlag() : flag;
        f.ensureInitialized();
        BufferedImage image = compose(f.getPattern(), f.getPrimary(), f.getSecondary());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    public static BufferedImage compose(EmblemPattern pattern, ColonyColor primary, ColonyColor secondary)
            throws IOException {
        EmblemPattern p = pattern == null ? EmblemPattern.PLAIN : pattern;
        ColonyColor pri = primary == null ? ColonyColor.WHITE : primary;
        ColonyColor sec = secondary == null ? ColonyColor.WHITE : secondary;
        BufferedImage base = read(RESOURCE_DIR + "banner_base_64x128.png");
        BufferedImage shade = read(RESOURCE_DIR + "banner_shade_64x128.png");
        BufferedImage mask = read(RESOURCE_DIR + "masks/emblem_" + p.id() + "_32.png");
        return compose(base, shade, mask, pri, sec);
    }

    static BufferedImage compose(BufferedImage base, BufferedImage shade, BufferedImage mask,
                                 ColonyColor pri, ColonyColor sec) {
        BufferedImage out = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                out.setRGB(x, y, base.getRGB(x, y));
            }
        }
        int[] priRgb = {pri.red(), pri.green(), pri.blue()};
        int[] secRgb = {sec.red(), sec.green(), sec.blue()};
        int[][] role = new int[WIDTH][HEIGHT]; // 0 none, 1 border, 2 sec, 3 pri, 4 emblem
        int[][] emblem = new int[WIDTH][HEIGHT];
        for (int y = 18; y < 112; y++) {
            for (int x = 10; x < 42; x++) {
                if (!cloth(base, x, y)) {
                    continue;
                }
                int lx = x - 10;
                if (lx == 0 || lx == 31 || y == 18 || !cloth(base, x, y + 1)) {
                    role[x][y] = 1;
                } else if (lx == 1 || lx == 30 || y == 20 || y == 21 || (y >= 92 && !cloth(base, x, y + 3))) {
                    role[x][y] = 2;
                } else {
                    role[x][y] = 3;
                }
            }
        }
        for (int my = 0; my < 32; my++) {
            for (int mx = 0; mx < 32; mx++) {
                int c = mask.getRGB(mx, my);
                int tx = 10 + mx;
                int ty = 34 + my;
                if (((c >>> 24) & 0xFF) == 0 || !cloth(base, tx, ty)) {
                    continue;
                }
                role[tx][ty] = 4;
                emblem[tx][ty] = tintKey(c, priRgb, secRgb);
            }
        }
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int r = role[x][y];
                if (r == 0) {
                    continue;
                }
                int[] col;
                if (r == 1) {
                    col = new int[] {
                        (int) (priRgb[0] * BORDER_FACTOR),
                        (int) (priRgb[1] * BORDER_FACTOR),
                        (int) (priRgb[2] * BORDER_FACTOR)
                    };
                } else if (r == 2) {
                    col = secRgb;
                } else if (r == 3) {
                    col = priRgb;
                } else {
                    int e = emblem[x][y];
                    col = new int[] {(e >> 16) & 0xFF, (e >> 8) & 0xFF, e & 0xFF};
                }
                int sv = (shade.getRGB(x, y) >> 16) & 0xFF;
                int rgb = 0xFF000000
                        | (((col[0] * sv) / 255) << 16)
                        | (((col[1] * sv) / 255) << 8)
                        | ((col[2] * sv) / 255);
                out.setRGB(x, y, rgb);
            }
        }
        return out;
    }

    private static int tintKey(int c, int[] pri, int[] sec) {
        int rgb = c & 0xFFFFFF;
        if (rgb == 0xFF0000) {
            return pack(pri);
        }
        if (rgb == 0x00FF00) {
            return pack(sec);
        }
        if (rgb == 0x0000FF) {
            return pack(darken(pri));
        }
        if (rgb == 0x00FFFF) {
            return pack(darken(sec));
        }
        return c | 0xFF000000;
    }

    private static int[] darken(int[] c) {
        return new int[] {
            Math.max(0, (int) (c[0] * SHADE)),
            Math.max(0, (int) (c[1] * SHADE)),
            Math.max(0, (int) (c[2] * SHADE))
        };
    }

    private static int pack(int[] c) {
        return 0xFF000000 | (c[0] << 16) | (c[1] << 8) | c[2];
    }

    private static boolean cloth(BufferedImage base, int x, int y) {
        if (x < 0 || x >= WIDTH || y < 0 || y >= HEIGHT) {
            return false;
        }
        int c = base.getRGB(x, y);
        if (((c >>> 24) & 0xFF) == 0) {
            return false;
        }
        return ((c >> 16) & 0xFF) == CLOTH_GREY
                && ((c >> 8) & 0xFF) == CLOTH_GREY
                && (c & 0xFF) == CLOTH_GREY;
    }

    private static BufferedImage read(String path) throws IOException {
        ClassLoader cl = ColonyBannerTextureComposer.class.getClassLoader();
        try (InputStream in = cl.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("missing banner source " + path);
            }
            BufferedImage img = ImageIO.read(in);
            if (img == null) {
                throw new IOException("unreadable banner source " + path);
            }
            return img;
        }
    }
}
