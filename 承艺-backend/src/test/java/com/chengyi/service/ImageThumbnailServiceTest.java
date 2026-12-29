package com.chengyi.service;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * 缩略图尺寸计算与边界回退测试：只依赖 ImageIO，不启动 Spring 上下文，也不访问数据库。
 */
class ImageThumbnailServiceTest {

    @Test
    void clampWidthKeepsRequestedValueInsideBounds() {
        assertEquals(ImageThumbnailService.MIN_WIDTH, ImageThumbnailService.clampWidth(1));
        assertEquals(ImageThumbnailService.MIN_WIDTH, ImageThumbnailService.clampWidth(64));
        assertEquals(320, ImageThumbnailService.clampWidth(320));
        assertEquals(ImageThumbnailService.MAX_WIDTH, ImageThumbnailService.clampWidth(5000));
    }

    @Test
    void pngIsScaledProportionally() throws IOException {
        byte[] source = image(400, 200, "png");

        BufferedImage result = decode(ImageThumbnailService.resize(source, "image/png", 100));

        assertEquals(100, result.getWidth());
        assertEquals(50, result.getHeight());
    }

    @Test
    void widthBelowMinimumIsClampedAndHeightKeepsRatio() throws IOException {
        byte[] source = image(600, 300, "png");

        BufferedImage result = decode(ImageThumbnailService.resize(source, "image/png", 1));

        assertEquals(ImageThumbnailService.MIN_WIDTH, result.getWidth());
        assertEquals(ImageThumbnailService.MIN_WIDTH / 2, result.getHeight());
    }

    @Test
    void widthAboveMaximumIsClampedAndHeightKeepsRatio() throws IOException {
        byte[] source = image(2400, 1200, "png");

        BufferedImage result = decode(ImageThumbnailService.resize(source, "image/png", 5000));

        assertEquals(ImageThumbnailService.MAX_WIDTH, result.getWidth());
        assertEquals(ImageThumbnailService.MAX_WIDTH / 2, result.getHeight());
    }

    @Test
    void narrowerImageIsNeverUpscaled() {
        byte[] source = image(120, 80, "png");

        assertSame(source, ImageThumbnailService.resize(source, "image/png", 500));
    }

    @Test
    void webpAndUndecodableContentFallBackToOriginalBytes() {
        byte[] webp = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'};
        assertSame(webp, ImageThumbnailService.resize(webp, "image/webp", 200));

        byte[] broken = "not-an-image".getBytes(StandardCharsets.UTF_8);
        assertSame(broken, ImageThumbnailService.resize(broken, "image/png", 200));
        assertSame(broken, ImageThumbnailService.resize(broken, "image/jpeg", 200));
    }

    @Test
    void jpegStaysJpegAfterScaling() throws IOException {
        byte[] source = image(300, 300, "jpeg");

        byte[] result = ImageThumbnailService.resize(source, "image/jpeg", 100);

        assertEquals((byte) 0xFF, result[0]);
        assertEquals((byte) 0xD8, result[1]);
        BufferedImage decoded = decode(result);
        assertEquals(100, decoded.getWidth());
        assertEquals(100, decoded.getHeight());
    }

    private static byte[] image(int width, int height, String format) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.ORANGE);
            graphics.fillRect(0, 0, width, height);
        } finally {
            graphics.dispose();
        }
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ImageIO.write(image, format, output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static BufferedImage decode(byte[] bytes) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
        if (image == null) {
            throw new IOException("无法解码测试图片");
        }
        return image;
    }
}
