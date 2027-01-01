package com.itxinfei.callcenter.platform.log.color;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.pattern.CompositeConverter;
import org.springframework.boot.ansi.AnsiColor;
import org.springframework.boot.ansi.AnsiElement;
import org.springframework.boot.ansi.AnsiOutput;
import org.springframework.boot.ansi.AnsiStyle;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 彩色日志转换器：按关键字或日志级别着色，替代 Spring Boot 默认 clr 实现（支持 bright_* 系列）。
 *
 * @author itxinfei（心飞为你飞）
 */
public class ColorConverter extends CompositeConverter<ILoggingEvent> {

    private static final Map<String, AnsiElement> ELEMENTS = Collections.unmodifiableMap(buildElements());

    private static final Map<Integer, AnsiElement> LEVELS = Collections.unmodifiableMap(buildLevels());

    private static Map<String, AnsiElement> buildElements() {
        Map<String, AnsiElement> elements = new HashMap<>();
        elements.put("faint", AnsiStyle.FAINT);
        elements.put("red", AnsiColor.RED);
        elements.put("green", AnsiColor.GREEN);
        elements.put("yellow", AnsiColor.YELLOW);
        elements.put("blue", AnsiColor.BLUE);
        elements.put("magenta", AnsiColor.MAGENTA);
        elements.put("cyan", AnsiColor.CYAN);
        elements.put("bold", AnsiStyle.BOLD);
        elements.put("italic", AnsiStyle.ITALIC);
        elements.put("underline", AnsiStyle.UNDERLINE);
        elements.put("bright_black", AnsiColor.BRIGHT_BLACK);
        elements.put("bright_red", AnsiColor.BRIGHT_RED);
        elements.put("bright_green", AnsiColor.BRIGHT_GREEN);
        elements.put("bright_yellow", AnsiColor.BRIGHT_YELLOW);
        elements.put("bright_blue", AnsiColor.BRIGHT_BLUE);
        elements.put("bright_magenta", AnsiColor.BRIGHT_MAGENTA);
        elements.put("bright_cyan", AnsiColor.BRIGHT_CYAN);
        elements.put("bright_white", AnsiColor.BRIGHT_WHITE);
        return elements;
    }

    private static Map<Integer, AnsiElement> buildLevels() {
        Map<Integer, AnsiElement> levels = new HashMap<>();
        levels.put(Level.ERROR_INTEGER, AnsiColor.RED);
        levels.put(Level.WARN_INTEGER, AnsiColor.YELLOW);
        return levels;
    }

    @Override
    protected String transform(ILoggingEvent event, String in) {
        AnsiElement element = ELEMENTS.get(getFirstOption());
        if (element == null) {
            element = LEVELS.get(event.getLevel().toInteger());
            if (element == null) {
                element = AnsiColor.GREEN;
            }
        }
        return toAnsiString(in, element);
    }

    protected String toAnsiString(String in, AnsiElement element) {
        return AnsiOutput.toString(element, in);
    }
}
