package com.chengyi.service;

import com.chengyi.entity.FileAsset;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ImageThumbnailService —— 图片缩略图生成与内存缓存
 * 仅处理 JPEG / PNG；WebP 或无法解码的内容直接回退原图，保证读取接口永不因此报错。
 */
@Service
public class ImageThumbnailService {

    static final int MIN_WIDTH = 64;
    static final int MAX_WIDTH = 1200;
    private static final int MAX_ENTRIES = 300;
    private static final long MAX_CACHE_BYTES = 32L * 1024 * 1024;
    private static final float JPEG_QUALITY = 0.82f;
    private static final String JPEG = "image/jpeg";
    private static final String PNG = "image/png";

    private final StorageService storageService;
    /** 访问顺序 LRU：命中即前移，容量按条目数与总字节双上限淘汰 */
    private final LinkedHashMap<String, byte[]> cache = new LinkedHashMap<>(16, 0.75f, true);
    private long cachedBytes;

    public ImageThumbnailService(StorageService storageService) {
        this.storageService = storageService;
    }

    /**
     * 返回按宽度等比缩放的图片；width 为空、格式不支持或解码失败时返回原图字节。
     */
    public byte[] thumbnail(FileAsset asset, Integer width) {
        if (width == null || !supportsThumbnail(asset.getMime())) {
            return storageService.read(asset);
        }
        int targetWidth = clampWidth(width);
        String key = asset.getId() + ":" + targetWidth + ":" + asset.getSize();
        synchronized (cache) {
            byte[] cached = cache.get(key);
            if (cached != null) {
                return cached;
            }
        }
        byte[] original = storageService.read(asset);
        byte[] resized = resize(original, asset.getMime(), targetWidth);
        if (resized == original) {
            return original;
        }
        synchronized (cache) {
            put(key, resized);
        }
        return resized;
    }

    static int clampWidth(int width) {
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, width));
    }

    static boolean supportsThumbnail(String mime) {
        return JPEG.equals(mime) || PNG.equals(mime);
    }

    /**
     * 等比缩放到目标宽度；原图更窄、格式不支持或解码失败时返回入参原字节数组。
     */
    static byte[] resize(byte[] source, String mime, int width) {
        if (source == null || source.length == 0 || !supportsThumbnail(mime)) {
            return source;
        }
        int targetWidth = clampWidth(width);
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(source));
        } catch (IOException | RuntimeException ex) {
            return source;
        }
        if (image == null || image.getWidth() <= targetWidth) {
            return source;
        }
        int targetHeight = Math.max(1,
                (int) Math.round(image.getHeight() * (double) targetWidth / image.getWidth()));
        boolean alpha = image.getColorModel().hasAlpha();
        BufferedImage scaled = new BufferedImage(targetWidth, targetHeight,
                alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = scaled.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(image, 0, 0, targetWidth, targetHeight, null);
        } finally {
            graphics.dispose();
        }
        try {
            return encode(scaled, mime);
        } catch (IOException | RuntimeException ex) {
            return source;
        }
    }

    private static byte[] encode(BufferedImage image, String mime) throws IOException {
        String format = PNG.equals(mime) ? "png" : "jpeg";
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName(format);
        if (!writers.hasNext()) {
            throw new IOException("没有可用的图片编码器");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(output)) {
            if (stream == null) {
                throw new IOException("创建图片输出流失败");
            }
            writer.setOutput(stream);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if ("jpeg".equals(format)) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(JPEG_QUALITY);
            }
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return output.toByteArray();
    }

    private void put(String key, byte[] bytes) {
        byte[] previous = cache.put(key, bytes);
        if (previous != null) {
            cachedBytes -= previous.length;
        }
        cachedBytes += bytes.length;
        Iterator<Map.Entry<String, byte[]>> iterator = cache.entrySet().iterator();
        while ((cache.size() > MAX_ENTRIES || cachedBytes > MAX_CACHE_BYTES) && iterator.hasNext()) {
            Map.Entry<String, byte[]> eldest = iterator.next();
            cachedBytes -= eldest.getValue().length;
            iterator.remove();
        }
    }
}
