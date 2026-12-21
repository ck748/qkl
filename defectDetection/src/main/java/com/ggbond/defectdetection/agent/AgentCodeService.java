package com.ggbond.defectdetection.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 项目代码上下文服务：让智能体广场在调用扣子智能体时能看到本地项目代码。
 *
 * <p>安全约束：只读、限制在项目根目录内（防目录穿越）、按扩展名白名单过滤、
 * 跳过构建产物与依赖目录、自动脱敏配置中的 token / password 等敏感行。
 */
@Slf4j
@Service
public class AgentCodeService {

    /** 单个文件索引/预览最多字符数 */
    private static final int MAX_FILE_CHARS = 20000;
    /** 单个文件附带进对话时最多字符数（太大扣子会超时） */
    private static final int ATTACH_MAX_FILE_CHARS = 4500;
    /** 一次对话附带的代码总字符预算（含目录清单） */
    private static final int MAX_TOTAL_CHARS = 12000;
    /** 目录清单最多字符数 */
    private static final int MAX_TREE_CHARS = 1200;
    /** 目录清单最多文件数 */
    private static final int MAX_FILES = 3000;
    /** 单次读取的字节上限 */
    private static final int MAX_READ_BYTES = 400_000;

    /** 可读取的文本扩展名（白名单） */
    private static final Set<String> ALLOWED_EXT = new HashSet<>(Arrays.asList(
            "java", "vue", "js", "ts", "json", "xml", "yaml", "yml", "properties",
            "md", "sql", "py", "sh", "ps1", "conf", "html", "css", "scss", "txt",
            "gradle", "bat", "cmd", "ini", "env"));

    /** 跳过目录（构建产物、依赖、凭据与二进制目录） */
    private static final Set<String> SKIP_DIRS = new HashSet<>(Arrays.asList(
            ".git", ".idea", ".gradle", ".qoder", ".hbuilderx", "node_modules", "target",
            "dist", "build", "uploads", "detectpicture", "logs", "log", "uni_modules",
            "src copy", "detectPicture".toLowerCase(Locale.ROOT)));

    /** 敏感文件：含凭据操作脚本，不读取 */
    private static final Set<String> SKIP_FILES = new HashSet<>(Arrays.asList(
            "ssh-exec.py", "ssh-upload.py"));

    /** 敏感配置行：token / password / secret / 私钥 等，值统一脱敏 */
    private static final Pattern SENSITIVE_LINE = Pattern.compile(
            "(?im)^(\\s*[\"']?(?:token|password|passwd|pwd|secret|private-?key|api-?key|access-?key|sdk-?key)[\"']?\\s*[:=]\\s*).*$");

    /** 扣子令牌字面量兜底脱敏 */
    private static final Pattern PAT_PATTERN = Pattern.compile("pat_[A-Za-z0-9]{16,}");

    /** 检索停用词（英文） */
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "java", "vue", "js", "ts", "json", "html", "css", "md", "sql", "py", "src", "web",
            "public", "the", "and", "for", "with", "this", "that", "not", "can", "how", "why",
            "what", "please", "http", "https", "api", "function", "return", "class", "import",
            "const", "let", "var", "def", "null", "true", "false", "void", "new", "private",
            "static", "if", "else", "do", "to", "in", "of", "is", "on", "it", "my", "me", "we",
            "you", "are", "file", "files", "code", "page", "data"));

    /** 检索停用词（中文泛词） */
    private static final List<String> CN_STOP = Arrays.asList(
            "为什么", "怎么样", "怎么", "如何", "帮我", "一下", "这个", "那个", "里面", "代码",
            "文件", "可以", "什么", "没有", "查看", "看看", "分析", "修改", "需要", "我们", "你们",
            "调用", "使用", "实现",
            "的", "了", "吗", "呢", "是", "在", "和", "与", "我", "你", "他");

    /** 自动检索最多附带的文件个数 */
    private static final int AUTO_MAX_FILES = 4;

    /** 自动检索附带文件的最低分数阈值 */
    private static final int AUTO_MIN_SCORE = 12;

    /** 文件内容索引（检索用），带 mtime 做增量刷新 */
    private final Map<String, Doc> index = new HashMap<>();
    private volatile long indexBuiltAt;
    private static final long INDEX_TTL_MS = 30_000L;

    @Value("${agent.code-root:}")
    private String configuredRoot;

    private volatile Path codeRoot;

    /**
     * 项目代码根目录：优先取配置 agent.code-root，否则向上探测工作区根（含 AGENTS.md 的目录）。
     */
    public Path root() {
        Path r = codeRoot;
        if (r != null && Files.isDirectory(r)) {
            return r;
        }
        synchronized (this) {
            if (codeRoot != null && Files.isDirectory(codeRoot)) {
                return codeRoot;
            }
            Path p = null;
            if (StringUtils.hasText(configuredRoot)) {
                p = Paths.get(configuredRoot.trim());
            }
            if (p == null || !Files.isDirectory(p)) {
                p = locateRoot();
            }
            codeRoot = p.toAbsolutePath().normalize();
            log.info("[AgentCode] 项目代码根目录: {}", codeRoot);
            return codeRoot;
        }
    }

    private Path locateRoot() {
        Path cur = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        for (int i = 0; i < 4; i++) {
            if (Files.exists(cur.resolve("AGENTS.md"))
                    || (Files.isDirectory(cur.resolve("web")) && Files.isDirectory(cur.resolve("defectDetection")))) {
                return cur;
            }
            Path parent = cur.getParent();
            if (parent == null) {
                break;
            }
            cur = parent;
        }
        return Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
    }

    /**
     * 列出可附加的项目文件（相对路径，/ 分隔，排序）。
     */
    public List<String> listFiles() {
        Path root = root();
        List<String> files = new ArrayList<>();
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    if (!dir.equals(root) && skipDir(dir)) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (!attrs.isRegularFile() || !allowedFile(file)) {
                        return FileVisitResult.CONTINUE;
                    }
                    if (files.size() >= MAX_FILES) {
                        return FileVisitResult.TERMINATE;
                    }
                    files.add(rel(root, file));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            log.warn("[AgentCode] 扫描项目目录失败: {}", e.getMessage());
        }
        Collections.sort(files);
        return files;
    }

    private boolean skipDir(Path dir) {
        Path fn = dir.getFileName();
        if (fn == null) {
            return false;
        }
        return SKIP_DIRS.contains(fn.toString().toLowerCase(Locale.ROOT));
    }

    private boolean allowedFile(Path file) {
        Path fn = file.getFileName();
        if (fn == null) {
            return false;
        }
        String name = fn.toString().toLowerCase(Locale.ROOT);
        if (SKIP_FILES.contains(name)) {
            return false;
        }
        // 证书与密钥目录（chain/**/conf）不读取
        String p = file.toAbsolutePath().toString().replace('\\', '/').toLowerCase(Locale.ROOT);
        if (p.contains("/chain/") && (p.contains("/conf/") || p.endsWith(".key") || p.endsWith(".crt"))) {
            return false;
        }
        int dot = name.lastIndexOf('.');
        if (dot < 0) {
            return false;
        }
        return ALLOWED_EXT.contains(name.substring(dot + 1));
    }

    private String rel(Path root, Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }

    /**
     * 读取单个文件（脱敏、截断）。路径必须落在项目根目录内。
     */
    public Map<String, Object> readFile(String path) {
        Path root = root();
        String relPath = StringUtils.hasText(path) ? path.trim().replace('\\', '/') : "";
        while (relPath.startsWith("/")) {
            relPath = relPath.substring(1);
        }
        if (relPath.isEmpty()) {
            throw new IllegalArgumentException("path 不能为空");
        }
        Path target = root.resolve(relPath).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("路径不在项目目录内: " + path);
        }
        if (!Files.isRegularFile(target)) {
            throw new IllegalArgumentException("文件不存在: " + path);
        }
        if (!allowedFile(target)) {
            throw new IllegalArgumentException("该文件不允许读取（敏感或非文本文件）: " + path);
        }
        String content;
        try {
            content = readText(target);
        } catch (IOException e) {
            throw new IllegalStateException("读取失败: " + e.getMessage());
        }
        boolean truncated = content.endsWith(TRUNC_SUFFIX);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("path", root.relativize(target).toString().replace('\\', '/'));
        m.put("chars", content.length());
        m.put("truncated", truncated);
        m.put("content", content);
        return m;
    }

    private static final String TRUNC_SUFFIX = "…（内容过长已截断）";

    /**
     * 读文本：UTF-8、限字节、脱敏、限字符。
     */
    private String readText(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        int len = Math.min(bytes.length, MAX_READ_BYTES);
        String content = new String(bytes, 0, len, StandardCharsets.UTF_8);
        content = sanitize(content);
        if (content.length() > MAX_FILE_CHARS) {
            content = content.substring(0, MAX_FILE_CHARS) + TRUNC_SUFFIX;
        }
        return content;
    }

    // ---------- 自动检索（按问题关键词匹配代码文件） ----------

    private static class Doc {
        final String path;
        final long mtime;
        final String content;

        Doc(String path, long mtime, String content) {
            this.path = path;
            this.mtime = mtime;
            this.content = content;
        }
    }

    /**
     * 维护内存索引：按 mtime 增量刷新，仅重建变化的文件。
     */
    private void ensureIndex() {
        long now = System.currentTimeMillis();
        if (now - indexBuiltAt < INDEX_TTL_MS && !index.isEmpty()) {
            return;
        }
        synchronized (this) {
            if (now - indexBuiltAt < INDEX_TTL_MS && !index.isEmpty()) {
                return;
            }
            Path root = root();
            List<String> all = listFiles();
            Set<String> seen = new HashSet<>();
            for (String rel : all) {
                Path p = root.resolve(rel);
                long mtime;
                try {
                    mtime = Files.getLastModifiedTime(p).toMillis();
                } catch (IOException e) {
                    continue;
                }
                Doc old = index.get(rel);
                if (old != null && old.mtime == mtime) {
                    seen.add(rel);
                    continue;
                }
                try {
                    index.put(rel, new Doc(rel, mtime, readText(p)));
                    seen.add(rel);
                } catch (IOException e) {
                    index.remove(rel);
                }
            }
            index.keySet().retainAll(seen);
            indexBuiltAt = System.currentTimeMillis();
        }
    }

    /**
     * 按问题自动检索最相关的代码文件（文件名/路径命中权重高，内容命中权重低）。
     */
    public List<String> search(String query, int maxFiles) {
        List<String> tokens = extractTokens(query);
        if (tokens.isEmpty()) {
            return new ArrayList<>();
        }
        ensureIndex();
        Map<String, Integer> scores = new HashMap<>();
        for (Doc d : index.values()) {
            String pathLow = d.path.toLowerCase(Locale.ROOT);
            int slash = pathLow.lastIndexOf('/');
            String base = slash >= 0 ? pathLow.substring(slash + 1) : pathLow;
            int dot = base.lastIndexOf('.');
            String stem = dot > 0 ? base.substring(0, dot) : base;
            int score = 0;
            for (String t : tokens) {
                boolean cn = t.charAt(0) > 0x4e00;
                if (!cn) {
                    if (stem.equals(t)) {
                        score += 24;
                    } else if (stem.contains(t)) {
                        score += 12;
                    } else if (pathLow.contains(t)) {
                        score += 6;
                    }
                }
                int count = countOccurrences(d.content, t, 12);
                if (count > 0) {
                    score += Math.min(count, 8) * (cn ? 2 : 1);
                }
            }
            if (score > 0) {
                scores.put(d.path, score);
            }
        }
        List<Map.Entry<String, Integer>> list = new ArrayList<>(scores.entrySet());
        list.sort((a, b) -> {
            int c = b.getValue().compareTo(a.getValue());
            return c != 0 ? c : a.getKey().compareTo(b.getKey());
        });
        List<String> out = new ArrayList<>();
        Set<String> seenBase = new HashSet<>();
        for (Map.Entry<String, Integer> e : list) {
            if (out.size() >= maxFiles) {
                break;
            }
            if (e.getValue() < AUTO_MIN_SCORE) {
                break;
            }
            String p = e.getKey();
            int slash = p.lastIndexOf('/');
            String base = (slash >= 0 ? p.substring(slash + 1) : p).toLowerCase(Locale.ROOT);
            // 同名文件（如 qkl/ 下的旧副本）只取分数最高的一个
            if (!seenBase.add(base)) {
                continue;
            }
            out.add(p);
        }
        return out;
    }

    /**
     * 从用户问题中提取检索词：英文标识符（拆驼峰/分隔符）+ 中文词组（2-gram）。
     */
    private List<String> extractTokens(String query) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (!StringUtils.hasText(query)) {
            return new ArrayList<>();
        }
        Matcher m = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$./-]{1,}").matcher(query);
        while (m.find() && out.size() < 14) {
            String raw = m.group();
            for (String part : raw.split("[^A-Za-z0-9_]+")) {
                if (part.isEmpty()) {
                    continue;
                }
                for (String sub : part.split("(?=[A-Z])")) {
                    String s = sub.toLowerCase(Locale.ROOT);
                    if (s.length() >= 2 && !STOP_WORDS.contains(s)) {
                        out.add(s);
                    }
                }
            }
        }
        // 中文：先按停用词切分，短段直接用，长段取 2-gram
        String cn = query;
        for (String stop : CN_STOP) {
            cn = cn.replace(stop, " ");
        }
        Matcher cm = Pattern.compile("[\\u4e00-\\u9fa5]{2,}").matcher(cn);
        while (cm.find() && out.size() < 22) {
            String raw = cm.group();
            if (raw.length() <= 4) {
                out.add(raw);
            } else {
                for (int i = 0; i + 2 <= raw.length() && out.size() < 22; i++) {
                    out.add(raw.substring(i, i + 2));
                }
            }
        }
        return new ArrayList<>(out);
    }

    private int countOccurrences(String text, String token, int max) {
        if (!StringUtils.hasText(text) || !StringUtils.hasText(token)) {
            return 0;
        }
        int count = 0;
        int from = 0;
        while (count < max) {
            int i = text.indexOf(token, from);
            if (i < 0) {
                break;
            }
            count++;
            from = i + token.length();
        }
        return count;
    }

    /**
     * 拼装对话用的代码上下文：项目文件清单 + 自动检索到的相关文件（脱敏后），受限字符预算。
     */
    public Map<String, Object> buildContext(String query, List<String> files) {
        Path root = root();
        List<String> all = listFiles();

        StringBuilder sb = new StringBuilder();
        sb.append("【项目代码上下文】\n");
        sb.append("项目根目录：").append(root.getFileName()).append("\n");

        StringBuilder tree = new StringBuilder();
        int shown = 0;
        for (String f : all) {
            if (tree.length() + f.length() + 1 > MAX_TREE_CHARS) {
                break;
            }
            tree.append(f).append('\n');
            shown++;
        }
        sb.append("\n项目文件清单（共 ").append(all.size()).append(" 个可读文件");
        if (shown < all.size()) {
            sb.append("，下列仅前 ").append(shown).append(" 个");
        }
        sb.append("）：\n").append(tree);

        List<String> attached = new ArrayList<>();
        int budget = MAX_TOTAL_CHARS - sb.length();
        // 自动检索：按用户问题关键词匹配最相关的代码文件，无需手动指定
        List<String> autoFound = search(query, AUTO_MAX_FILES);
        List<String> targets = new ArrayList<>();
        if (files != null) {
            for (String f : files) {
                if (StringUtils.hasText(f)) {
                    String p = f.trim().replace('\\', '/');
                    if (!targets.contains(p)) {
                        targets.add(p);
                    }
                }
            }
        }
        for (String p : autoFound) {
            if (!targets.contains(p)) {
                targets.add(p);
            }
        }
        if (!targets.isEmpty()) {
            for (String p : targets) {
                try {
                    String content;
                    Doc doc = index.get(p);
                    if (doc != null && doc.content != null) {
                        content = doc.content;
                    } else {
                        content = String.valueOf(readFile(p).get("content"));
                    }
                    // 附加到对话时再按更小上限截断，避免消息过大导致扣子超时
                    if (content.length() > ATTACH_MAX_FILE_CHARS) {
                        content = content.substring(0, ATTACH_MAX_FILE_CHARS) + TRUNC_SUFFIX;
                    }
                    String block = "\n----- 文件：" + p + " -----\n" + content + "\n";
                    if (block.length() > budget) {
                        if (budget > 500) {
                            sb.append(block, 0, budget).append("\n…（上下文预算已满，后续文件省略）\n");
                            attached.add(p);
                        }
                        break;
                    }
                    sb.append(block);
                    budget -= block.length();
                    attached.add(p);
                } catch (Exception e) {
                    sb.append("\n----- 文件：").append(p).append("（读取失败：").append(e.getMessage()).append("）-----\n");
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("root", root.toString());
        result.put("fileCount", all.size());
        result.put("attached", attached);
        result.put("autoFiles", autoFound);
        result.put("chars", sb.length());
        result.put("context", sb.toString());
        return result;
    }

    /**
     * 脱敏：配置类文件中的敏感行统一替换为 "***"，并兜底抹掉扣子令牌字面量。
     */
    private String sanitize(String content) {
        String out = SENSITIVE_LINE.matcher(content).replaceAll("$1\"***\"");
        out = PAT_PATTERN.matcher(out).replaceAll("pat_***");
        return out;
    }
}
