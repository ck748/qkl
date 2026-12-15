#!/usr/bin/env python3
"""
HTTP文件上传客户端
使用方法: python upload-client.py 文件路径
"""

import sys
import os
import requests

# 配置
TARGET_IP = '192.168.1.106'
TARGET_PORT = 8888

def upload_file(filepath):
    """上传文件"""
    if not os.path.exists(filepath):
        print(f"❌ 文件不存在: {filepath}")
        return False
    
    filename = os.path.basename(filepath)
    filesize = os.path.getsize(filepath)
    
    print(f"\n📤 上传文件...")
    print(f"📁 文件: {filename}")
    print(f"📊 大小: {filesize/1024:.2f} KB")
    print(f"🎯 目标: {TARGET_IP}:{TARGET_PORT}")
    
    url = f"http://{TARGET_IP}:{TARGET_PORT}/{filename}"
    
    try:
        with open(filepath, 'rb') as f:
            response = requests.post(url, data=f, timeout=30)
        
        if response.status_code == 200:
            print(f"\n✅ 上传成功!\n")
            return True
        else:
            print(f"\n❌ 上传失败: {response.status_code}\n")
            return False
            
    except requests.exceptions.ConnectionError:
        print(f"\n❌ 连接失败，请确保目标PC已启动接收服务")
        print(f"在106的PC上运行: python upload-server.py\n")
        return False
    except Exception as e:
        print(f"\n❌ 上传失败: {e}\n")
        return False

if __name__ == '__main__':
    if len(sys.argv) < 2:
        print("\n使用方法: python upload-client.py 文件路径")
        print("示例: python upload-client.py image.jpg\n")
        sys.exit(1)
    
    upload_file(sys.argv[1])
