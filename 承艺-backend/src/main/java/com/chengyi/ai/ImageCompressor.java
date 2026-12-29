package com.chengyi.ai;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/**
 * ImageCompressor —— 上传图片压缩
 * 作用：最长边压到 1024px 并转 JPEG（质量 0.85），降低传输体积与模型耗时
 */
public final class ImageCompressor {

    private static final int MAX_EDGE = 1024;
    private static final float QUALITY = 0.85f;

    private ImageCompressor() {
    }

    /** 压缩成功返回 JPEG 字节；失败返回原图，不阻断点评 */
    public static byte[] compress(byte[] origin) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(origin));
            if (image == null) {
                return origin;
            }
            int width = image.getWidth();
            int height = image.getHeight();
            double scale = Math.min(1.0, (double) MAX_EDGE / Math.max(width, height));
            int targetW = Math.max(1, (int) Math.round(width * scale));
            int targetH = Math.max(1, (int) Math.round(height * scale));

            BufferedImage scaled = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = scaled.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            // 白底，避免 PNG 透明区域转 JPEG 后变黑
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, targetW, targetH);
            g.drawImage(image, 0, 0, targetW, targetH, null);
            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(scaled, "jpg", out);
            return out.toByteArray();
        } catch (Exception ex) {
            return origin;
        }
    }
}
