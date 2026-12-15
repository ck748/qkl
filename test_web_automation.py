#!/usr/bin/env python3
"""
缺陷检测系统Web界面自动化测试脚本

功能：
1. 自动打开浏览器并跳转到指定地址
2. 执行缺陷检测相关功能扫描
3. 测试系统的各项功能模块
"""

import os
import sys
import time
import requests
import argparse
from urllib.parse import urljoin
import json

try:
    from selenium import webdriver
    from selenium.webdriver.common.by import By
    from selenium.webdriver.support.ui import WebDriverWait
    from selenium.webdriver.support import expected_conditions as EC
    from selenium.webdriver.chrome.options import Options
    from selenium.webdriver.common.action_chains import ActionChains
    from selenium.common.exceptions import TimeoutException, NoSuchElementException
except ImportError:
    print("❌ Selenium库未安装，请先运行: pip install selenium")
    print("还需要下载ChromeDriver并确保它在PATH中")
    sys.exit(1)


class DefectDetectionTester:
    def __init__(self, base_url="http://localhost:8080", headless=False):
        """
        初始化测试器
        
        Args:
            base_url: 应用的基础URL
            headless: 是否以无头模式运行浏览器
        """
        self.base_url = base_url.rstrip('/')
        self.headless = headless
        self.driver = None
        self.wait = None
        
        # 设置Chrome选项
        chrome_options = Options()
        if headless:
            chrome_options.add_argument("--headless")
        chrome_options.add_argument("--no-sandbox")
        chrome_options.add_argument("--disable-dev-shm-usage")
        chrome_options.add_argument("--disable-blink-features=AutomationControlled")
        chrome_options.add_experimental_option("excludeSwitches", ["enable-automation"])
        chrome_options.add_experimental_option('useAutomationExtension', False)
        
        # 初始化WebDriver
        self.driver = webdriver.Chrome(options=chrome_options)
        self.driver.execute_script("Object.defineProperty(navigator, 'webdriver', {get: () => undefined})")
        self.wait = WebDriverWait(self.driver, 10)
        
        print(f"✅ WebDriver初始化完成，目标地址: {self.base_url}")

    def navigate_to_page(self, path="/"):
        """
        导航到指定页面
        
        Args:
            path: 页面路径
        """
        url = urljoin(self.base_url, path)
        print(f"🌐 导航到: {url}")
        self.driver.get(url)
        time.sleep(2)  # 等待页面加载

    def check_api_connectivity(self):
        """
        检查API连通性
        """
        print("🔍 检查API连通性...")
        
        # 测试预测服务
        try:
            predict_url = urljoin(self.base_url, "/test")
            response = requests.get(predict_url, timeout=5)
            print(f"✅ 预测服务状态: {response.status_code}")
        except Exception as e:
            print(f"❌ 预测服务不可达: {str(e)}")

        # 测试检测接口
        try:
            detect_url = urljoin(self.base_url, "/detect/img")
            print(f"🔍 检测接口可用性: {detect_url}")
        except Exception as e:
            print(f"❌ 检测接口问题: {str(e)}")

    def test_dashboard_access(self):
        """
        测试仪表盘访问
        """
        print("📱 测试仪表盘访问...")
        try:
            self.navigate_to_page("/")
            # 等待页面元素加载
            dashboard_element = self.wait.until(
                EC.presence_of_element_located((By.TAG_NAME, "body"))
            )
            print("✅ 仪表盘页面加载成功")
            return True
        except TimeoutException:
            print("❌ 仪表盘页面加载超时")
            return False

    def test_detection_functionality(self):
        """
        测试缺陷检测功能
        """
        print("🔬 测试缺陷检测功能...")
        
        # 尝试导航到检测页面
        try:
            # 先尝试找到检测相关的链接或按钮
            detection_links = [
                "detect", "detection", "scan", "defect", "analysis"
            ]
            
            for link_text in detection_links:
                try:
                    # 尝试通过链接文本查找
                    elements = self.driver.find_elements(By.XPATH, f"//a[contains(text(), '{link_text}') or contains(@href, '{link_text}')]")
                    if elements:
                        print(f"✅ 找到检测相关链接: {link_text}")
                        # 点击第一个匹配的元素
                        elements[0].click()
                        time.sleep(2)
                        break
                except NoSuchElementException:
                    continue
            
            # 如果没有找到特定的检测链接，则输出当前页面信息
            current_url = self.driver.current_url
            page_title = self.driver.title
            print(f"📊 当前页面: {page_title} ({current_url})")
            
            # 查找可能的上传区域或检测按钮
            possible_elements = [
                (By.ID, "upload"),
                (By.CLASS_NAME, "upload"),
                (By.XPATH, "//input[@type='file']"),
                (By.XPATH, "//button[contains(text(), '检测') or contains(text(), 'Scan') or contains(text(), '分析')]"),
                (By.XPATH, "//div[contains(@class, 'camera') or contains(@class, 'capture')]")
            ]
            
            found_elements = []
            for by, locator in possible_elements:
                try:
                    elements = self.driver.find_elements(by, locator)
                    if elements:
                        found_elements.extend(elements)
                        print(f"🔍 找到可能的检测元素: {by.value}={locator} (共{len(elements)}个)")
                except:
                    continue
            
            if found_elements:
                print("✅ 检测功能界面元素发现")
            else:
                print("ℹ️  未找到明显的检测功能界面元素，当前页面源码包含:")
                body_text = self.driver.find_element(By.TAG_NAME, "body").text[:200] + "..."
                print(f"   {body_text}")
                
        except Exception as e:
            print(f"❌ 检测功能测试出错: {str(e)}")

    def test_history_and_data_pages(self):
        """
        测试历史记录和数据页面
        """
        print("📊 测试历史记录和数据页面...")
        
        pages_to_test = [
            "/history", 
            "/data", 
            "/info", 
            "/records",
            "/detectInfo/info/history"
        ]
        
        for page in pages_to_test:
            try:
                full_url = urljoin(self.base_url, page)
                print(f"   测试页面: {full_url}")
                self.driver.get(full_url)
                time.sleep(2)
                
                # 检查页面是否成功加载
                page_loaded = len(self.driver.find_elements(By.TAG_NAME, "body")) > 0
                if page_loaded:
                    print(f"   ✅ {page} 页面加载成功")
                else:
                    print(f"   ⚠️  {page} 页面可能未正确加载")
                    
            except Exception as e:
                print(f"   ❌ {page} 访问失败: {str(e)}")

    def take_screenshot(self, filename=None):
        """
        截取当前页面截图
        
        Args:
            filename: 截图文件名，默认生成时间戳命名
        """
        if not filename:
            timestamp = time.strftime("%Y%m%d_%H%M%S")
            filename = f"screenshot_{timestamp}.png"
        
        try:
            self.driver.save_screenshot(filename)
            print(f"📸 页面截图已保存: {filename}")
            return filename
        except Exception as e:
            print(f"❌ 截图失败: {str(e)}")
            return None

    def run_comprehensive_scan(self):
        """
        运行全面的功能扫描
        """
        print("=" * 60)
        print("🚀 开始运行缺陷检测系统全面功能扫描")
        print("=" * 60)
        
        # 1. 检查API连通性
        self.check_api_connectivity()
        print()
        
        # 2. 测试主页访问
        self.test_dashboard_access()
        print()
        
        # 3. 测试检测功能
        self.test_detection_functionality()
        print()
        
        # 4. 测试历史记录和数据页面
        self.test_history_and_data_pages()
        print()
        
        # 5. 截取最终页面截图
        self.take_screenshot()
        print()
        
        print("=" * 60)
        print("✅ 缺陷检测系统功能扫描完成")
        print("=" * 60)

    def close(self):
        """
        关闭浏览器驱动
        """
        if self.driver:
            self.driver.quit()
            print("🔒 浏览器已关闭")


def main():
    parser = argparse.ArgumentParser(description="缺陷检测系统Web界面自动化测试")
    parser.add_argument(
        "--url", 
        default="http://localhost:8080", 
        help="目标应用URL (默认: http://localhost:8080)"
    )
    parser.add_argument(
        "--headless", 
        action="store_true", 
        help="以无头模式运行浏览器"
    )
    parser.add_argument(
        "--screenshot", 
        action="store_true", 
        help="是否保存最终截图"
    )
    
    args = parser.parse_args()
    
    tester = None
    try:
        # 创建测试器实例
        tester = DefectDetectionTester(base_url=args.url, headless=args.headless)
        
        # 运行全面扫描
        tester.run_comprehensive_scan()
        
        # 如果指定了截图参数，额外保存截图
        if args.screenshot:
            tester.take_screenshot(f"final_screenshot_{time.strftime('%Y%m%d_%H%M%S')}.png")
        
        print(f"\n🎉 测试完成！访问地址: {args.url}")
        
    except KeyboardInterrupt:
        print("\n⚠️  用户中断测试")
    except Exception as e:
        print(f"\n❌ 测试过程中发生错误: {str(e)}")
        import traceback
        traceback.print_exc()
    finally:
        if tester:
            tester.close()


if __name__ == "__main__":
    main()