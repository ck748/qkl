#!/usr/bin/env python3
"""
局域网文件传输工具 - 接收端
使用方法: python receive-files.py [保存目录]
"""

import socket
import os
import sys
from datetime import datetime

def receive_files(save_dir='received_files', port=5001):
    """接收文件"""
    
    # 创建保存目录
    if not os.path.exists(save_dir):
        os.makedirs(save_dir)
    
    print(f"\n📡 局域网文件接收服务启动...")
    print(f"📂 保存目录: {os.path.abspath(save_dir)}")
    print(f"🔌 监听端口: {port}")
    print(f"⏳ 等待接收文件...\n")
    
    # 创建socket服务
    server = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    server.bind(('0.0.0.0', port))
    server.listen(5)
    
    try:
        while True:
            client, address = server.accept()
            print(f"\n🔗 连接来自: {address[0]}")
            
            try:
                # 接收文件信息
                file_info = client.recv(1024).decode('utf-8')
                file_name, file_size = file_info.split('|')
                file_size = int(file_size)
                
                # 生成唯一文件名（避免覆盖）
                timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
                name, ext = os.path.splitext(file_name)
                save_path = os.path.join(save_dir, f"{name}_{timestamp}{ext}")
                
                print(f"📁 文件名: {file_name}")
                print(f"📊 大小: {file_size / (1024*1024):.2f} MB")
                print(f"💾 保存为: {save_path}")
                
                # 发送确认
                client.send(b'OK')
                
                # 接收文件内容
                received = 0
                print("\n⏳ 正在接收...")
                with open(save_path, 'wb') as f:
                    while received < file_size:
                        data = client.recv(4096)
                        if not data:
                            break
                        f.write(data)
                        received += len(data)
                        
                        # 显示进度
                        progress = (received / file_size) * 100
                        print(f"\r进度: {progress:.1f}% ({received}/{file_size})", end='')
                
                if received == file_size:
                    print(f"\n✅ 文件接收成功!\n")
                else:
                    print(f"\n⚠️ 文件接收不完整\n")
                    
            except Exception as e:
                print(f"❌ 接收出错: {e}\n")
            finally:
                client.close()
                
    except KeyboardInterrupt:
        print("\n\n⏹️  停止接收服务")
    finally:
        server.close()

if __name__ == "__main__":
    print("=" * 50)
    print("📡 局域网文件传输工具 - 接收端")
    print("=" * 50)
    
    save_dir = sys.argv[1] if len(sys.argv) > 1 else 'received_files'
    receive_files(save_dir)
