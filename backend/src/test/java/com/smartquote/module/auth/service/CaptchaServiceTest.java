package com.smartquote.module.auth.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class CaptchaServiceTest {

    private static final Pattern EXPRESSION = Pattern.compile("^(\\d+) ([+\\-*/]) (\\d+) = \\?$");

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void shouldGenerateValidExpression(int round) {
        for (int i = 0; i < 500; i++) {
            CaptchaService.Expression expression = CaptchaService.nextExpression();
            Matcher matcher = EXPRESSION.matcher(expression.text());
            assertThat(matcher.matches()).as(expression.text()).isTrue();

            int left = Integer.parseInt(matcher.group(1));
            int right = Integer.parseInt(matcher.group(3));
            String operator = matcher.group(2);

            assertThat(left >= 0 && left <= 9).isTrue();
            assertThat(right >= 0 && right <= 9).isTrue();
            assertThat(expression.answer()).isGreaterThanOrEqualTo(0);

            switch (operator) {
                case "+" -> assertThat(expression.answer()).isEqualTo(left + right);
                case "-" -> {
                    assertThat(left).isGreaterThanOrEqualTo(right);
                    assertThat(expression.answer()).isEqualTo(left - right);
                }
                case "*" -> assertThat(expression.answer()).isEqualTo(left * right);
                default -> {
                    assertThat(right).isNotZero();
                    assertThat(left % right).isZero();
                    assertThat(expression.answer()).isEqualTo(left / right);
                }
            }
        }
    }

    @Test
    void shouldCoverAllFourOperators() {
        boolean plus = false;
        boolean minus = false;
        boolean multiply = false;
        boolean divide = false;
        for (int i = 0; i < 1000; i++) {
            String text = CaptchaService.nextExpression().text();
            plus |= text.contains(" + ");
            minus |= text.contains(" - ");
            multiply |= text.contains(" * ");
            divide |= text.contains(" / ");
        }
        assertThat(plus && minus && multiply && divide).isTrue();
    }
}
