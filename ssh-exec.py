#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""远程执行命令（服务器 SSH）。
用法:
    python ssh-exec.py "命令"
    python ssh-exec.py "命令" --timeout 600
依赖环境变量 SSH_PW（SSH 密码），可选 SSH_HOST / SSH_PORT / SSH_USER。
本脚本为常驻工具，请勿删除。
"""
import os
import sys
import paramiko

HOST = os.environ.get("SSH_HOST", "100.127.101.7")
PORT = int(os.environ.get("SSH_PORT", "22"))
USER = os.environ.get("SSH_USER", "root")
PASSWORD = os.environ["SSH_PW"]

args = sys.argv[1:]
timeout = 300
if "--timeout" in args:
    i = args.index("--timeout")
    timeout = int(args[i + 1])
    del args[i:i + 2]

cmd = args[0] if args else "echo hello"

client = paramiko.SSHClient()
client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
client.connect(HOST, port=PORT, username=USER, password=PASSWORD, timeout=20,
               look_for_keys=False, allow_agent=False)

stdin, stdout, stderr = client.exec_command(cmd, timeout=timeout)
out = stdout.read().decode("utf-8", errors="replace")
err = stderr.read().decode("utf-8", errors="replace")
code = stdout.channel.recv_exit_status()
client.close()

sys.stdout.write(out)
if err.strip():
    sys.stdout.write("\n[STDERR]\n" + err)
sys.stdout.write("\n[exit=%d]\n" % code)
