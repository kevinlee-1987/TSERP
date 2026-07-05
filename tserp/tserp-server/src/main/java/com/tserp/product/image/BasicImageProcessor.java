package com.tserp.product.image;

import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * V1 本地基础处理：等比缩放居中 + 白底方图 + JPEG 输出（渠道主图规格）。
 * 透视矫正/抠图/亮度增强/品相角标由云 API 实现替换（接口不变）。
 *
 * @author tserp
 */
@Component
public class BasicImageProcessor implements ImageProcessor {

    @Override
    public byte[] process(byte[] source, int size) {
        BufferedImage src;
        try {
            src = ImageIO.read(new ByteArrayInputStream(source));
        } catch (IOException e) {
            throw new BizException(ErrorCode.PARAM_ERROR, "图片解码失败");
        }
        if (src == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "不支持的图片格式");
        }

        // 等比缩放到不超过 size
        double scale = Math.min((double) size / src.getWidth(), (double) size / src.getHeight());
        int width = Math.max(1, (int) Math.round(src.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(src.getHeight() * scale));

        BufferedImage canvas = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, size, size);
            g.drawImage(src, (size - width) / 2, (size - height) / 2, width, height, null);
        } finally {
            g.dispose();
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(canvas, "jpg", out);
        } catch (IOException e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "图片编码失败");
        }
        return out.toByteArray();
    }
}
