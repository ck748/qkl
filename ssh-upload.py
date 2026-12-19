#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""上传本地文件到服务器（SSH SFTP）。
用法:
    python ssh-upload.py <本地路径> <远程路径>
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

if len(sys.argv) < 3:
    sys.stderr.write("用法: python ssh-upload.py <本地路径> <远程路径>\n")
    sys.exit(2)

local_path, remote_path = sys.argv[1], sys.argv[2]

client = paramiko.SSHClient()
client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
client.connect(HOST, port=PORT, username=USER, password=PASSWORD, timeout=20,
               look_for_keys=False, allow_agent=False)

sftp = client.open_sftp()
sftp.put(local_path, remote_path)
sftp.close()
client.close()
print("uploaded %s -> %s" % (local_path, remote_path))
