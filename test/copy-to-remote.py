#!/usr/bin/env python3
"""
直接复制文件到远程PC共享文件夹
使用方法: python copy-to-remote.py 文件路径
"""

import os
import sys
import shutil
from pathlib import Path
from datetime import datetime

# 配置
config = {
    # 远程PC的共享文件夹路径（需要先在另一台PC上设置共享）
    # 格式: \\\\IP地址\\共享文件夹名
    'remote_path': r'\\192.168.1.106\C$\temp',  # 使用管理员共享C$
    
    # 或者使用映射的网络驱动器（如果已映射）
    # 'remote_path': r'Z:\files',
}

def copy_file(file_path, remote_path):
    """复制文件到远程PC"""
    
    if not os.path.exists(file_path):
        print(f"❌ 文件不存在: {file_path}")
        return False
    
    file_name = os.path.basename(file_path)
    file_size = os.path.getsize(file_path)
    
    # 生成唯一文件名
    timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
    name, ext = os.path.splitext(file_name)
    dest_name = f"{name}_{timestamp}{ext}"
    dest_path = os.path.join(remote_path, dest_name)
    
    print(f"\n📤 复制文件...")
    print(f"📁 文件: {file_name}")
    print(f"📊 大小: {file_size / (1024*1024):.2f} MB")
    print(f"🎯 目标: {dest_path}")
    
    try:
        # 检查远程路径是否可访问
        if not os.path.exists(remote_path):
            print(f"\n❌ 无法访问远程路径: {remote_path}")
            print("\n请确保:")
            print("1. 另一台PC已设置共享文件夹")
            print("2. 共享文件夹权限允许写入")
            print("3. 网络连接正常")
            return False
        
        # 复制文件
        print("\n⏳ 正在复制...")
        shutil.copy2(file_path, dest_path)
        
        print(f"✅ 复制成功!\n")
        return True
        
    except PermissionError:
        print(f"\n❌ 权限不足，无法写入远程文件夹")
        return False
    except Exception as e:
        print(f"\n❌ 复制失败: {e}")
        return False

def copy_directory(dir_path, remote_path):
    """复制目录中的所有图片和视频"""
    
    files = []
    for ext in ['*.jpg', '*.jpeg', '*.png', '*.mp4', '*.avi', '*.mov']:
        files.extend(Path(dir_path).glob(ext))
    
    if not files:
        print(f"❌ 目录中没有找到图片或视频文件")
        return
    
    print(f"\n找到 {len(files)} 个文件")
    
    success = 0
    for i, file_path in enumerate(files, 1):
        print(f"\n[{i}/{len(files)}]")
        if copy_file(str(file_path), remote_path):
            success += 1
    
    print(f"\n{'='*50}")
    print(f"✅ 成功: {success}/{len(files)}")

if __name__ == "__main__":
    print("=" * 50)
    print("📡 文件复制到远程PC工具")
    print("=" * 50)
    
    if len(sys.argv) < 2:
        print("\n使用方法:")
        print("  复制单个文件: python copy-to-remote.py 文件路径")
        print("  复制整个目录: python copy-to-remote.py 目录路径")
        print("\n示例:")
        print("  python copy-to-remote.py image.jpg")
        print("  python copy-to-remote.py C:\\images")
        print(f"\n当前远程路径: {config['remote_path']}")
        print("\n⚠️ 需要先在另一台PC上设置共享文件夹!")
        sys.exit(1)
    
    path = sys.argv[1]
    remote_path = config['remote_path']
    
    if os.path.isfile(path):
        copy_file(path, remote_path)
    elif os.path.isdir(path):
        copy_directory(path, remote_path)
    else:
        print(f"❌ 路径不存在: {path}")
