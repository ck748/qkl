package com.ggbond.defectdetection.chain.common;

import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 读取 classpath 下的链资源（ABI / BIN）。
 *
 * <p>原 demo 工程用 IOUtil.readResourceAsString，资源缺失时会抛 NPE 导致类初始化失败、
 * 整个后端起不来。这里改成缺失即返回 null 并告警。</p>
 */
@Slf4j
public final class ChainResourceUtil {

    private ChainResourceUtil() {
    }

    /**
     * @param resource classpath 相对路径，例如 chain/private-chain/abi/WorkshopOne.abi
     * @return 资源内容，资源不存在或读取失败时返回 null
     */
    public static String read(String resource) {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = ChainResourceUtil.class.getClassLoader();
        }
        try (InputStream in = classLoader.getResourceAsStream(resource)) {
            if (in == null) {
                log.warn("链资源不存在: {}", resource);
                return null;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("读取链资源失败: {} - {}", resource, e.getMessage());
            return null;
        }
    }
}
