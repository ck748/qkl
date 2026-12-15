#!/usr/bin/env python3
"""
局域网文件传输工具 - 发送端
使用方法: python send-files.py 目标IP 文件路径
"""

import socket
import os
import sys
from pathlib import Path

def send_file(target_ip, file_path, port=5001):
    """发送文件到目标PC"""
    
    if not os.path.exists(file_path):
        print(f"❌ 文件不存在: {file_path}")
        return False
    
    file_size = os.path.getsize(file_path)
    file_name = os.path.basename(file_path)
    
    print(f"\n📤 准备发送文件...")
    print(f"📁 文件名: {file_name}")
    print(f"📊 文件大小: {file_size / (1024*1024):.2f} MB")
    print(f"🎯 目标: {target_ip}:{port}")
    
    try:
        # 创建socket连接
        sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        sock.connect((target_ip, port))
        
        # 发送文件信息
        file_info = f"{file_name}|{file_size}".encode('utf-8')
        sock.send(file_info)
        
        # 等待确认
        sock.recv(1024)
        
        # 发送文件内容
        sent = 0
        with open(file_path, 'rb') as f:
            print("\n⏳ 正在传输...")
            while True:
                data = f.read(4096)
                if not data:
                    break
                sock.send(data)
                sent += len(data)
                
                # 显示进度
                progress = (sent / file_size) * 100
                print(f"\r进度: {progress:.1f}% ({sent}/{file_size})", end='')
        
        print(f"\n\n✅ 文件发送成功!")
        sock.close()
        return True
        
    except ConnectionRefusedError:
        print(f"\n❌ 连接被拒绝，请确保目标PC已启动接收服务")
        return False
    except Exception as e:
        print(f"\n❌ 发送失败: {e}")
        return False

def send_directory(target_ip, dir_path, port=5001):
    """发送目录中的所有文件"""
    
    files = []
    for ext in ['*.jpg', '*.jpeg', '*.png', '*.mp4', '*.avi', '*.mov']:
        files.extend(Path(dir_path).glob(ext))
    
    if not files:
        print(f"❌ 目录中没有找到图片或视频文件")
        return
    
    print(f"\n找到 {len(files)} 个文件")
    
    for i, file_path in enumerate(files, 1):
        print(f"\n[{i}/{len(files)}]")
        send_file(target_ip, str(file_path), port)

if __name__ == "__main__":
    print("=" * 50)
    print("📡 局域网文件传输工具 - 发送端")
    print("=" * 50)
    
    if len(sys.argv) < 3:
        print("\n使用方法:")
        print("  发送单个文件: python send-files.py 目标IP 文件路径")
        print("  发送整个目录: python send-files.py 目标IP 目录路径")
        print("\n示例:")
        print("  python send-files.py 192.168.1.105 image.jpg")
        print("  python send-files.py 192.168.1.105 C:\\images")
        sys.exit(1)
    
    target_ip = sys.argv[1]
    path = sys.argv[2]
    
    if os.path.isfile(path):
        send_file(target_ip, path)
    elif os.path.isdir(path):
        send_directory(target_ip, path)
    else:
        print(f"❌ 路径不存在: {path}")
