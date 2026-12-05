package com.smartquote.module.auth.service;

import com.smartquote.common.constant.CacheKeyConstants;
import com.smartquote.common.exception.BizException;
import com.smartquote.common.exception.ErrorCode;
import com.smartquote.module.auth.vo.CaptchaVO;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

/**
 * 图形验证码：随机加减乘除算式，答案存入 Redis，60 秒过期且一次性。
 */
@Service
@RequiredArgsConstructor
public class CaptchaService {

    private static final Duration CAPTCHA_TTL = Duration.ofSeconds(60);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int IMAGE_WIDTH = 120;
    private static final int IMAGE_HEIGHT = 40;

    private final StringRedisTemplate stringRedisTemplate;

    public CaptchaVO create() {
        Expression expression = nextExpression();
        String captchaKey = "c-" + UUID.randomUUID().toString().replace("-", "");
        stringRedisTemplate.opsForValue().set(
                CacheKeyConstants.AUTH_CAPTCHA + captchaKey,
                String.valueOf(expression.answer()),
                CAPTCHA_TTL);
        CaptchaVO captcha = new CaptchaVO();
        captcha.setCaptchaKey(captchaKey);
        captcha.setImageBase64(renderImage(expression.text()));
        return captcha;
    }

    /**
     * 校验并立即失效验证码，返回是否通过。
     */
    public boolean verify(String captchaKey, String input) {
        if (captchaKey == null || input == null) {
            return false;
        }
        String expected = stringRedisTemplate.opsForValue()
                .getAndDelete(CacheKeyConstants.AUTH_CAPTCHA + captchaKey);
        return expected != null && expected.equals(input.trim());
    }

    /**
     * 生成算式：操作数均为 0–9，减数不大于被减数，除法必须整除，答案恒为非负整数。
     */
    static Expression nextExpression() {
        int operator = RANDOM.nextInt(4);
        int left;
        int right;
        int answer;
        char symbol;
        switch (operator) {
            case 0 -> {
                symbol = '+';
                left = RANDOM.nextInt(10);
                right = RANDOM.nextInt(10);
                answer = left + right;
            }
            case 1 -> {
                symbol = '-';
                left = RANDOM.nextInt(10);
                right = RANDOM.nextInt(10);
                if (left < right) {
                    int temp = left;
                    left = right;
                    right = temp;
                }
                answer = left - right;
            }
            case 2 -> {
                symbol = '*';
                left = RANDOM.nextInt(10);
                right = RANDOM.nextInt(10);
                answer = left * right;
            }
            default -> {
                symbol = '/';
                right = RANDOM.nextInt(9) + 1;
                int maxQuotient = 9 / right;
                answer = RANDOM.nextInt(maxQuotient + 1);
                left = right * answer;
            }
        }
        return new Expression(left + " " + symbol + " " + right + " = ?", answer);
    }

    private String renderImage(String text) {
        BufferedImage image = new BufferedImage(IMAGE_WIDTH, IMAGE_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(new Color(0xF5F7FA));
            graphics.fillRect(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT);

            for (int i = 0; i < 6; i++) {
                graphics.setColor(randomLightColor());
                graphics.drawLine(RANDOM.nextInt(IMAGE_WIDTH), RANDOM.nextInt(IMAGE_HEIGHT),
                        RANDOM.nextInt(IMAGE_WIDTH), RANDOM.nextInt(IMAGE_HEIGHT));
            }
            for (int i = 0; i < 24; i++) {
                graphics.setColor(randomLightColor());
                graphics.fillRect(RANDOM.nextInt(IMAGE_WIDTH), RANDOM.nextInt(IMAGE_HEIGHT), 2, 2);
            }

            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
            graphics.setColor(new Color(0x303133));
            FontMetrics metrics = graphics.getFontMetrics();
            int x = (IMAGE_WIDTH - metrics.stringWidth(text)) / 2;
            int y = (IMAGE_HEIGHT - metrics.getHeight()) / 2 + metrics.getAscent();
            graphics.drawString(text, x, y);
        } finally {
            graphics.dispose();
        }

        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", output);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (IOException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "验证码生成失败");
        }
    }

    private Color randomLightColor() {
        int bound = 60;
        return new Color(160 + RANDOM.nextInt(bound), 160 + RANDOM.nextInt(bound), 160 + RANDOM.nextInt(bound));
    }

    /**
     * 算式及其答案。
     */
    record Expression(String text, int answer) {
    }
}
