package com.chengyi.ai;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/**
 * PaperCutRenderer —— 把生成图转换为剪纸质感
 * 作用：按亮度做二值化，只保留“纸面”和“镂空”两种颜色，
 * 让免费模型偶尔生成的立体摆件、照片质感统一收敛成平面剪刻效果。
 * 转换失败或画面不适合二值化时返回原图，不阻断生纹任务。
 */
public final class PaperCutRenderer {

    private static final int MAX_EDGE = 1024;
    private static final double MIN_INK_RATIO = 0.02;
    private static final double MAX_INK_RATIO = 0.80;
    private static final int DEFAULT_RED = 0xC62828;

    private PaperCutRenderer() {
    }

    public static byte[] flatten(byte[] origin) {
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(origin));
            if (source == null) {
                return origin;
            }
            BufferedImage image = toRgb(source);
            int width = image.getWidth();
            int height = image.getHeight();
            int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);

            int[] histogram = new int[256];
            int[] luminance = new int[pixels.length];
            for (int i = 0; i < pixels.length; i++) {
                int rgb = pixels[i];
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                int gray = (int) Math.round(0.299 * r + 0.587 * g + 0.114 * b);
                luminance[i] = gray;
                histogram[gray]++;
            }
            int threshold = otsu(histogram, pixels.length);
            int inkCount = 0;
            for (int value : luminance) {
                if (value < threshold) {
                    inkCount++;
                }
            }
            double inkRatio = (double) inkCount / pixels.length;
            if (inkRatio < MIN_INK_RATIO || inkRatio > MAX_INK_RATIO) {
                // 画面没有明显的主次关系，强行二值化只会糊成一片，保留原图。
                return origin;
            }

            int paper = pickPaperColor(pixels, luminance, threshold);
            int paperR = (paper >> 16) & 0xFF;
            int paperG = (paper >> 8) & 0xFF;
            int paperB = paper & 0xFF;

            int band = Math.max(8, threshold / 12);
            int[] output = new int[pixels.length];
            for (int i = 0; i < pixels.length; i++) {
                int value = luminance[i];
                double alpha;
                if (value <= threshold - band) {
                    alpha = 1.0;
                } else if (value >= threshold + band) {
                    alpha = 0.0;
                } else {
                    alpha = (double) (threshold + band - value) / (2.0 * band);
                }
                int r = (int) Math.round(paperR * alpha + 255 * (1 - alpha));
                int g = (int) Math.round(paperG * alpha + 255 * (1 - alpha));
                int b = (int) Math.round(paperB * alpha + 255 * (1 - alpha));
                output[i] = (0xFF << 24) | (r << 16) | (g << 8) | b;
            }

            BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            result.setRGB(0, 0, width, height, output, 0, width);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(result, "png", out);
            byte[] bytes = out.toByteArray();
            return bytes.length > 0 ? bytes : origin;
        } catch (Exception ex) {
            return origin;
        }
    }

    private static BufferedImage toRgb(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        double scale = Math.min(1.0, (double) MAX_EDGE / Math.max(width, height));
        int targetW = Math.max(1, (int) Math.round(width * scale));
        int targetH = Math.max(1, (int) Math.round(height * scale));
        BufferedImage rgb = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, targetW, targetH);
        g.drawImage(source, 0, 0, targetW, targetH, null);
        g.dispose();
        return rgb;
    }

    private static int otsu(int[] histogram, int total) {
        double sum = 0;
        for (int i = 0; i < 256; i++) {
            sum += i * (double) histogram[i];
        }
        double sumB = 0;
        int weightB = 0;
        double maxVariance = -1;
        int best = 128;
        for (int t = 0; t < 256; t++) {
            weightB += histogram[t];
            if (weightB == 0) {
                continue;
            }
            int weightF = total - weightB;
            if (weightF == 0) {
                break;
            }
            sumB += t * (double) histogram[t];
            double meanB = sumB / weightB;
            double meanF = (sum - sumB) / weightF;
            double variance = (double) weightB * weightF * (meanB - meanF) * (meanB - meanF);
            if (variance > maxVariance) {
                maxVariance = variance;
                best = t;
            }
        }
        return best;
    }

    /** 从前景中取主色作为纸色；没有明显彩色时用剪纸常用的中国红。 */
    private static int pickPaperColor(int[] pixels, int[] luminance, int threshold) {
        long r = 0;
        long g = 0;
        long b = 0;
        int count = 0;
        for (int i = 0; i < pixels.length; i++) {
            if (luminance[i] >= threshold) {
                continue;
            }
            int rgb = pixels[i];
            int pr = (rgb >> 16) & 0xFF;
            int pg = (rgb >> 8) & 0xFF;
            int pb = rgb & 0xFF;
            int max = Math.max(pr, Math.max(pg, pb));
            int min = Math.min(pr, Math.min(pg, pb));
            if (max - min < 40) {
                continue;
            }
            r += pr;
            g += pg;
            b += pb;
            count++;
        }
        if (count < 50) {
            return DEFAULT_RED;
        }
        int avgR = (int) Math.min(230, r / count);
        int avgG = (int) Math.min(230, g / count);
        int avgB = (int) Math.min(230, b / count);
        // 压深纸色，避免接近白色的浅色被当成纸面。
        return (avgR << 16) | (avgG << 8) | avgB;
    }
}
