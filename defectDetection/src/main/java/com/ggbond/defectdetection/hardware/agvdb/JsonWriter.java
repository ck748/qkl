package com.ggbond.defectdetection.hardware.agvdb;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * 极简 JSON 输出器（零依赖）。用于 CLI / HTTP 接口输出状态。
 */
public final class JsonWriter {

    private final StringBuilder out;
    private final Deque<Ctx> stack = new ArrayDeque<>();
    private boolean afterName;

    public JsonWriter() {
        this(1024);
    }

    public JsonWriter(int capacity) {
        this.out = new StringBuilder(Math.max(32, capacity));
    }

    private static final class Ctx {
        final boolean array;
        boolean first = true;

        Ctx(boolean array) {
            this.array = array;
        }
    }

    public JsonWriter beginObject() {
        beforeValue();
        out.append('{');
        stack.push(new Ctx(false));
        return this;
    }

    public JsonWriter endObject() {
        close(false);
        return this;
    }

    public JsonWriter beginArray() {
        beforeValue();
        out.append('[');
        stack.push(new Ctx(true));
        return this;
    }

    public JsonWriter endArray() {
        close(true);
        return this;
    }

    private void close(boolean array) {
        Ctx ctx = stack.poll();
        if (ctx == null || ctx.array != array) {
            throw new IllegalStateException("unbalanced JSON container");
        }
        out.append(array ? ']' : '}');
        afterName = false;
    }

    public JsonWriter name(String name) {
        Ctx ctx = stack.peek();
        if (ctx == null || ctx.array) {
            throw new IllegalStateException("name() outside object");
        }
        if (!ctx.first) {
            out.append(',');
        }
        ctx.first = false;
        appendString(name);
        out.append(':');
        afterName = true;
        return this;
    }

    public JsonWriter field(String name, String value) {
        return name(name).value(value);
    }

    public JsonWriter field(String name, long value) {
        return name(name).value(value);
    }

    public JsonWriter field(String name, double value) {
        return name(name).value(value);
    }

    public JsonWriter field(String name, boolean value) {
        return name(name).value(value);
    }

    public JsonWriter value(String value) {
        beforeValue();
        if (value == null) {
            out.append("null");
        } else {
            appendString(value);
        }
        return this;
    }

    public JsonWriter value(long value) {
        beforeValue();
        out.append(value);
        return this;
    }

    public JsonWriter value(double value) {
        beforeValue();
        out.append(number(value));
        return this;
    }

    public JsonWriter value(boolean value) {
        beforeValue();
        out.append(value);
        return this;
    }

    public JsonWriter nullValue() {
        beforeValue();
        out.append("null");
        return this;
    }

    private void beforeValue() {
        if (afterName) {
            afterName = false;
            return;
        }
        Ctx ctx = stack.peek();
        if (ctx != null) {
            if (!ctx.first) {
                out.append(',');
            }
            ctx.first = false;
        }
    }

    private void appendString(String s) {
        out.append('"');
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                default -> {
                    if (ch < 0x20) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int) ch));
                    } else {
                        out.append(ch);
                    }
                }
            }
        }
        out.append('"');
    }

    public static String number(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return "null";
        }
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            return Long.toString((long) v);
        }
        return String.format(Locale.ROOT, "%.2f", v);
    }

    @Override
    public String toString() {
        if (!stack.isEmpty()) {
            throw new IllegalStateException("unclosed JSON container");
        }
        if (afterName) {
            throw new IllegalStateException("missing JSON field value");
        }
        return out.toString();
    }
}
