package com.limelight.nvstream.http;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.regex.Pattern;

/** Foundation Sunshine uses the Windows device ID (not the GDI name) for display_name. */
final class SunshinePrimaryDisplay {
    private static final Pattern DEVICE_ID = Pattern.compile(
            "\\{[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\\}");

    private SunshinePrimaryDisplay() {}

    static String select(String response) throws IOException {
        try {
            JsonObject root = JsonParser.parseString(response).getAsJsonObject();
            String primary = null;
            if (root.get("status_code").getAsInt() == 200) {
                for (JsonElement entry : root.getAsJsonArray("displays")) {
                    JsonObject device = entry.getAsJsonObject();
                    if (!device.has("is_primary") || !device.get("is_primary").getAsBoolean()) {
                        continue;
                    }
                    String name = device.has("friendly_name") ? device.get("friendly_name").getAsString() : "";
                    if (name.equalsIgnoreCase("Zako HDR") || name.equalsIgnoreCase("ZakoHDR")) {
                        continue;
                    }
                    String id = device.get("device_id").getAsString();
                    if (!DEVICE_ID.matcher(id).matches()) {
                        throw new IOException("Sunshine 返回的主屏设备标识无效");
                    }
                    if (primary != null && !primary.equalsIgnoreCase(id)) {
                        throw new IOException("Sunshine 报告了多个主屏，请在 Windows 中确认游戏主屏");
                    }
                    primary = id;
                }
            }
            if (primary == null) {
                throw new IOException("未找到可用主屏，请在 Windows 将游戏所在的物理屏设为主屏");
            }
            return primary;
        } catch (RuntimeException invalid) {
            throw new IOException("无法读取 Sunshine 主屏信息", invalid);
        }
    }

    static boolean matchesCapture(String response, String expected) throws IOException {
        try {
            JsonObject capture = JsonParser.parseString(response).getAsJsonObject();
            if (capture.get("status_code").getAsInt() != 200 || !capture.get("success").getAsBoolean()) {
                throw new IOException("Sunshine 没有返回当前采集屏幕");
            }
            return capture.get("is_primary").getAsBoolean()
                    && expected.equalsIgnoreCase(capture.get("device_id").getAsString());
        } catch (RuntimeException invalid) {
            throw new IOException("无法核实 Sunshine 当前采集屏幕", invalid);
        }
    }
}
