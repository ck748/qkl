#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""把本地项目代码脱敏打包后上传到扣子（Coze）知识库，并绑定到智能体广场的 12 个智能体。

用法：
  python sync-coze-kb.py --dry-run                             # 只看打包结果，不联网
  python sync-coze-kb.py --space-id 731121948439879****        # 首次：建库 + 上传 + 绑定全部 bot
  python sync-coze-kb.py --dataset-id 744668935865830****      # 已有知识库：上传 + 绑定
  python sync-coze-kb.py --dataset-id xxx --no-bind            # 只上传不绑定

说明：
  - 令牌与 bot_id 从 defectDetection/src/main/resources/application.yaml 的 coze.* 读取
  - 与后端 AgentCodeService 相同过滤与脱敏规则（token/password 替换为 "***"，pat_ 抹掉）
  - 按模块打包为 Markdown 文档（单文档 <= 150000 字符），避免文档数量超限
  - 跳过 qkl/（旧 Gradle 工程副本，避免与 defectDetection 同名代码重复入库）
"""
import argparse
import base64
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request

ROOT = os.path.dirname(os.path.abspath(__file__))
YAML_PATH = os.path.join(ROOT, "defectDetection", "src", "main", "resources", "application.yaml")

SKIP_DIRS = {".git", ".idea", ".gradle", ".qoder", ".hbuilderx", "node_modules", "target", "dist",
             "build", "uploads", "detectpicture", "logs", "log", "uni_modules", "src copy", "qkl"}
SKIP_FILES = {"ssh-exec.py", "ssh-upload.py", "package-lock.json", "pnpm-lock.yaml", "sync-coze-kb.py"}
ALLOWED_EXT = {"java", "vue", "js", "ts", "json", "xml", "yaml", "yml", "properties", "md", "sql",
               "py", "sh", "ps1", "conf", "html", "css", "scss", "txt", "gradle", "bat", "cmd", "ini", "env"}
MAX_DOC_CHARS = 150000
MAX_SINGLE_FILE_BYTES = 500000

SENSITIVE_LINE = re.compile(
    r'(?im)^(\s*["\']?(?:token|password|passwd|pwd|secret|private-?key|api-?key|access-?key|sdk-?key)["\']?\s*[:=]\s*).*$')
PAT_PATTERN = re.compile(r'pat_[A-Za-z0-9]{16,}')


def sanitize(text):
    text = SENSITIVE_LINE.sub(r'\1"***"', text)
    text = PAT_PATTERN.sub("pat_***", text)
    return text


def load_coze_config():
    with open(YAML_PATH, "r", encoding="utf-8") as f:
        y = f.read()
    # 只取顶层 coze: 段，避免误读其它段里的 token / bots
    block = []
    in_coze = False
    for line in y.splitlines():
        if re.match(r'^coze:\s*$', line):
            in_coze = True
            continue
        if in_coze:
            if line.strip() and not line.startswith(" ") and not line.startswith("#"):
                break
            block.append(line)
    y = "\n".join(block)
    m = re.search(r'(?m)^\s*base-url:\s*"?([^"\s#]+)"?', y)
    base = (m.group(1).strip() if m else "https://api.coze.cn").rstrip("/")
    m = re.search(r'(?m)^\s*token:\s*"?([^"\s#]+)"?', y)
    token = m.group(1).strip() if m else ""
    bots = {}
    in_bots = False
    for line in y.splitlines():
        if re.match(r'^\s*bots:\s*$', line):
            in_bots = True
            continue
        if in_bots:
            if not line.strip() or line.lstrip().startswith("#"):
                continue
            if not line.startswith(" "):
                break
            mm = re.match(r'^\s+([A-Za-z0-9_]+):\s*"([0-9]+)"', line)
            if mm:
                bots[mm.group(1)] = mm.group(2)
    return base, token, bots


def collect_files():
    docs = []
    for dirpath, dirnames, filenames in os.walk(ROOT):
        dirnames[:] = [d for d in dirnames if d.lower() not in SKIP_DIRS]
        for fn in sorted(filenames):
            if fn.lower() in SKIP_FILES:
                continue
            ext = fn.rsplit(".", 1)[-1].lower() if "." in fn else ""
            if ext not in ALLOWED_EXT:
                continue
            full = os.path.join(dirpath, fn)
            rel = os.path.relpath(full, ROOT).replace("\\", "/")
            low = rel.lower()
            if "/chain/" in low and ("/conf/" in low or low.endswith(".key") or low.endswith(".crt")):
                continue
            try:
                if os.path.getsize(full) > MAX_SINGLE_FILE_BYTES:
                    continue
                with open(full, "r", encoding="utf-8", errors="replace") as f:
                    content = f.read()
            except OSError:
                continue
            docs.append((rel, sanitize(content)))
    docs.sort(key=lambda x: x[0])
    return docs


BLANK_LINE = re.compile(r'\n[ \t]*\n')
LANG_OF = {"java": "java", "vue": "vue", "js": "javascript", "ts": "typescript", "json": "json",
           "xml": "xml", "yaml": "yaml", "yml": "yaml", "py": "python", "sql": "sql",
           "md": "markdown", "html": "html", "css": "css", "scss": "scss", "sh": "bash",
           "properties": "properties", "txt": "text"}


def compact_code(content):
    """压缩代码中的空行：扣子知识库按 chunk_strategy.separator(\n\n) 切片，
    代码空行会让切片碎成几十字符的小段（甚至只剩文件标题行），必须消除块内 \n\n。"""
    content = content.replace("\r\n", "\n").replace("\r", "\n")
    prev = None
    while prev != content:
        prev = content
        content = BLANK_LINE.sub("\n", content)
    return content


def lang_of(rel):
    ext = rel.rsplit(".", 1)[-1].lower() if "." in rel else ""
    return LANG_OF.get(ext, "text")


def build_api_index(files):
    """扫描后端 Controller 生成接口总览，专门应对“项目有哪些接口”这类泛问。"""
    mapping = re.compile(r'@(Get|Post|Put|Delete|Patch|Request)Mapping\s*(?:\(([^)]*)\))?')
    pathlit = re.compile(r'["\']([^"\']*)["\']')
    method_sig = re.compile(r'^\s*(?:public|protected)\s+[^=;{]*?\b([A-Za-z_][A-Za-z0-9_]*)\s*\(')
    rows = []
    for rel, content in files:
        if not rel.startswith("defectDetection/src/main/java/") or not rel.endswith(".java"):
            continue
        if "Controller" not in os.path.basename(rel) or rel.endswith("ControllerAdvice.java"):
            continue
        lines = content.replace("\r\n", "\n").split("\n")
        class_paths = [""]
        pending = None
        for i, line in enumerate(lines):
            s = line.strip()
            m = mapping.search(s)
            if m and s.startswith("@"):
                verb, args = m.group(1), m.group(2) or ""
                paths = pathlit.findall(args) or [""]
                nm = re.search(r'method\s*=\s*RequestMethod\.(\w+)', args)
                http = nm.group(1) if nm else ("ANY" if verb == "Request" else verb.upper())
                # 向下找第一条非空非注解行：含 class 则是类级映射，否则是方法级映射
                nxt = ""
                for l2 in lines[i + 1:i + 8]:
                    t = l2.strip()
                    if t and not t.startswith("@") and not t.startswith("//") and not t.startswith("*"):
                        nxt = t
                        break
                if "class " in nxt:
                    class_paths = paths
                else:
                    pending = (http, paths)
                continue
            sm = method_sig.match(line)
            if sm and pending is not None:
                http, paths = pending
                for cp in class_paths:
                    for p in paths:
                        full = (cp.rstrip("/") + "/" + p.lstrip("/")) if cp or p else "/"
                        rows.append((os.path.basename(rel)[:-5], http, full, sm.group(1)))
                pending = None
    # 扣子知识库按段落切片（约 700 字符/片）且默认只召回少量高分片：
    # 首段必须自包含、能独立回答“项目有哪些接口”（一个片内装下全部 Controller 名单），
    # 后续每个 Controller 独立成段（自带中文引导语 + 接口表），互不粘连。
    by_cls = {}
    for cls, http, full, method in rows:
        by_cls.setdefault(cls, []).append(full)
    names = "、".join(by_cls.keys())
    head = ("# DefectDetection 项目接口总览（项目有哪些接口/接口清单）\n"
            "本项目后端共 %d 个 Controller、%d 个 REST 接口，全部 Controller：%s。各 Controller 的接口路径见本文后续各段，只依据本清单回答，不要引用 Dify 等第三方接口。"
            % (len(by_cls), len(rows), names))
    paras = [head]
    last_cls = None
    for cls, http, full, method in rows:
        if cls != last_cls:
            prefixes = []
            for p in by_cls.get(cls, []):
                pref = "/" + "/".join(p.strip("/").split("/")[:2])
                if pref not in prefixes:
                    prefixes.append(pref)
            paras.append("## %s（DefectDetection 项目接口：%s，共 %d 个接口）\n| HTTP 方法 | 接口路径 | Java 方法 |\n|---|---|---|\n| %s | %s | %s |"
                         % (cls, "、".join(prefixes[:3]), len(by_cls.get(cls, [])), http, full, method))
            last_cls = cls
        else:
            paras[-1] += "\n| %s | %s | %s |" % (http, full, method)
    return "\n\n".join(paras)


def build_documents(files):
    groups = {}
    for rel, content in files:
        parts = rel.split("/")
        key = "/".join(parts[:2]) if len(parts) >= 3 else (parts[0] if len(parts) >= 2 else "root")
        groups.setdefault(key, []).append((rel, content))
    out = []
    api_index = build_api_index(files)
    if api_index:
        out.append(("00-项目接口总览.md", api_index))
    for key, items in groups.items():
        chunk = []
        size = 0
        idx = 1

        def flush():
            nonlocal chunk, size, idx
            if chunk:
                name = key.replace("/", "-") + ("" if idx == 1 else "-%d" % idx) + ".md"
                out.append((name, "\n\n".join(chunk)))
                chunk = []
                size = 0
                idx += 1

        for rel, content in items:
            body = compact_code(content)
            # 超大单文件按字符切块，避免单文档过大
            step = MAX_DOC_CHARS - 400
            pieces = [body[i:i + step] for i in range(0, len(body), step)] or [""]
            for pi, piece in enumerate(pieces):
                suffix = "" if len(pieces) == 1 else " (片段 %d/%d)" % (pi + 1, len(pieces))
                # 块内不使用空行，保证按 \n\n 切片时“标题 + 代码”落在同一片
                block = "## 文件 %s%s\n```%s\n%s\n```" % (rel, suffix, lang_of(rel), piece)
                if size + len(block) > MAX_DOC_CHARS and chunk:
                    flush()
                chunk.append(block)
                size += len(block)
        flush()
    return out


def api(base, token, method, path, body=None, timeout=60):
    url = base + path
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method, headers={
        "Authorization": "Bearer " + token,
        "Content-Type": "application/json",
        # 扣子知识库接口必需：避免大整数精度丢失，缺了会返回 400 空响应
        "Agw-Js-Conv": "str",
    })
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        raise RuntimeError("HTTP %s %s: %s" % (e.code, path, raw[:600]))


def is_ok(resp):
    return resp.get("code") in (0, "0")


def fail_msg(resp, what):
    return "%s 失败: %s" % (what, json.dumps(resp, ensure_ascii=False)[:500])


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--space-id", default="")
    ap.add_argument("--dataset-id", default="")
    ap.add_argument("--dataset-name", default="DefectDetection 项目代码知识库")
    ap.add_argument("--no-bind", action="store_true")
    ap.add_argument("--bind-only", action="store_true", help="跳过上传，只把已有知识库绑定到智能体并发布")
    ap.add_argument("--replace", action="store_true", help="上传前删除知识库中已有的文档（重建用，避免新旧切片混杂）")
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()

    base, token, bots = load_coze_config()
    if not args.dry_run and not token:
        sys.exit("application.yaml 中未找到 coze.token")

    files = collect_files()
    docs = build_documents(files)
    print("扫描到 %d 个文件，打包为 %d 个文档，总字符 %d" % (len(files), len(docs), sum(len(d[1]) for d in docs)))
    if args.dry_run:
        for n, c in docs:
            print("  %s  (%d chars)" % (n, len(c)))
        return

    dataset_id = args.dataset_id
    if not dataset_id:
        space_id = args.space_id
        if not space_id:
            ws = api(base, token, "GET", "/v1/workspaces?page_num=1&page_size=20")
            if not is_ok(ws):
                raise RuntimeError("获取空间列表失败（令牌可能缺少工作空间权限，可改用 --space-id 直接指定）: "
                                   + json.dumps(ws, ensure_ascii=False)[:400])
            data = ws.get("data") or {}
            items = data.get("workspace_list") or data.get("items") or []
            if not items:
                raise RuntimeError("未找到工作空间，请用 --space-id 指定: " + json.dumps(data, ensure_ascii=False)[:300])
            space_id = str(items[0].get("id"))
            print("使用空间 %s" % space_id)
        created = api(base, token, "POST", "/v1/datasets", {
            "name": args.dataset_name,
            "description": "DefectDetection 项目源码（脱敏打包）",
            "space_id": str(space_id),
            "format_type": 0,
        })
        if not is_ok(created):
            raise RuntimeError(fail_msg(created, "创建知识库"))
        dataset_id = str((created.get("data") or {}).get("dataset_id"))
        print("已创建知识库 dataset_id=%s" % dataset_id)

    ok = 0
    if args.bind_only:
        print("跳过上传，仅绑定并发布智能体")
    else:
        if args.replace:
            existing = []
            page = 1
            while True:
                r = api(base, token, "POST", "/open_api/knowledge/document/list",
                        {"dataset_id": dataset_id, "page": page, "size": 100})
                infos = r.get("document_infos") or []
                existing += [str(it.get("document_id")) for it in infos if it.get("document_id")]
                if len(infos) < 100:
                    break
                page += 1
            print("准备删除旧文档 %d 个" % len(existing))
            for i in range(0, len(existing), 20):
                d = api(base, token, "POST", "/open_api/knowledge/document/delete",
                        {"dataset_id": dataset_id, "document_ids": existing[i:i + 20]})
                print("  删除批次 %d: %s" % (i // 20 + 1, "OK" if is_ok(d) else json.dumps(d, ensure_ascii=False)[:200]))
        for i, (name, content) in enumerate(docs, 1):
            b64 = base64.b64encode(content.encode("utf-8")).decode("ascii")
            # 扣子文档接口仅支持 pdf/txt/doc/docx，统一按 txt 上传；format_type=0 文本知识库
            doc_name = name[:-3] + ".txt" if name.endswith(".md") else name + ".txt"
            body = {
                "dataset_id": dataset_id,
                "format_type": 0,
                "document_bases": [{"name": doc_name, "source_info": {"file_base64": b64, "file_type": "txt"}}],
                "chunk_strategy": {"separator": "\n\n", "max_tokens": 800, "remove_extra_spaces": False,
                                   "remove_urls_emails": False, "chunk_type": 1},
            }
            try:
                r = api(base, token, "POST", "/open_api/knowledge/document/create", body, timeout=120)
                if is_ok(r):
                    ok += 1
                    print("  [%d/%d] %s OK (%d chars)" % (i, len(docs), name, len(content)))
                else:
                    print("  [%d/%d] %s 失败: %s" % (i, len(docs), name, json.dumps(r, ensure_ascii=False)[:300]))
            except Exception as e:
                print("  [%d/%d] %s 异常: %s" % (i, len(docs), name, str(e)[:300]))
            time.sleep(1)
        print("文档上传完成：成功 %d/%d" % (ok, len(docs)))

    if args.no_bind:
        return
    for code, bot_id in bots.items():
        try:
            # 先读取 bot 现有知识库，避免覆盖已绑定的旧知识库
            ids = [dataset_id]
            try:
                cur = api(base, token, "GET", "/v1/bots/%s" % bot_id, timeout=30)
                if is_ok(cur):
                    infos = ((cur.get("data") or {}).get("knowledge") or {}).get("knowledge_infos") or []
                    for info in infos:
                        i = str(info.get("id") or "")
                        if i and i not in ids:
                            ids.append(i)
            except Exception as e:
                print("  %s 读取现有知识库失败，仅绑定新库: %s" % (code, str(e)[:120]))
            r = api(base, token, "POST", "/v1/bot/update", {
                "bot_id": bot_id,
                "knowledge": {"dataset_ids": ids, "auto_call": True},
            })
            if is_ok(r):
                # 绑定知识库只改草稿，必须发布到 API 渠道（1024）才对 /v3/chat 生效
                pub = api(base, token, "POST", "/v1/bot/publish", {
                    "bot_id": bot_id, "connector_ids": ["1024"],
                })
                if is_ok(pub):
                    status = "OK (%d 个库，已发布 v%s)" % (len(ids), (pub.get("data") or {}).get("version"))
                else:
                    status = "已绑定但发布失败: " + json.dumps(pub, ensure_ascii=False)[:200]
            else:
                status = "失败: " + json.dumps(r, ensure_ascii=False)[:200]
        except Exception as e:
            status = "异常: " + str(e)[:200]
        print("  绑定 %s (%s) -> %s" % (code, bot_id, status))

    print("\n完成。知识库 dataset_id=%s" % dataset_id)


if __name__ == "__main__":
    main()
