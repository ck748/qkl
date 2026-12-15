package com.ggbond.defectdetection.chain.common;

import lombok.extern.slf4j.Slf4j;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * 证书目录解析。
 *
 * <p>FISCO BCOS SDK 的 certPath 必须是文件系统目录，classpath 路径在打包成 jar 后不可用，
 * 因此这里把 classpath 下的证书复制到系统临时目录，返回绝对路径。</p>
 */
@Slf4j
public final class ChainCertResolver {

    private static final String[] CERT_FILES = {"ca.crt", "sdk.crt", "sdk.key"};

    private ChainCertResolver() {
    }

    /**
     * @param certPath  配置里的证书目录（可能是文件系统路径，也可能是 classpath 相对路径）
     * @param chainName 链标识，用于隔离临时目录
     * @return 可直接交给 SDK 的证书目录绝对路径
     */
    public static String resolve(String certPath, String chainName) {
        if (certPath == null || certPath.isBlank()) {
            throw new IllegalStateException("未配置证书目录 cert-path");
        }

        // 1. 已经是可用的文件系统目录（开发时直接指向 src/main/resources 也能命中）
        Path direct = Paths.get(certPath);
        if (Files.isDirectory(direct) && Files.exists(direct.resolve("ca.crt"))) {
            return direct.toAbsolutePath().toString();
        }

        // 2. 从 classpath 复制到临时目录
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = ChainCertResolver.class.getClassLoader();
        }
        try {
            Path target = Paths.get(System.getProperty("java.io.tmpdir"), "defect-detection-cert-" + chainName);
            Files.createDirectories(target);
            for (String fileName : CERT_FILES) {
                String resource = certPath + "/" + fileName;
                try (InputStream in = classLoader.getResourceAsStream(resource)) {
                    if (in == null) {
                        throw new IllegalStateException("classpath 下找不到证书文件: " + resource);
                    }
                    Files.copy(in, target.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            log.info("[{}] 证书已就绪: {}", chainName, target.toAbsolutePath());
            return target.toAbsolutePath().toString();
        } catch (Exception e) {
            throw new IllegalStateException("准备链证书失败: " + certPath + " - " + e.getMessage(), e);
        }
    }
}
