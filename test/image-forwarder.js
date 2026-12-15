/**
 * 图片转发服务
 * 监听本地uploads目录，自动转发到另一台PC
 */

const chokidar = require('chokidar');
const axios = require('axios');
const FormData = require('form-data');
const fs = require('fs');
const path = require('path');

// 配置
const config = {
  // 监听目录（树莓派上传到你PC的目录）
  watchDir: path.join(__dirname, '../defectDetection/uploads/camera'),
  
  // 目标PC的后端地址
  targetUrl: 'http://192.168.1.105:8081/annotation/upload/camera/auto',
  
  // 设备ID
  deviceId: 1,
  
  // 已处理文件记录（避免重复转发）
  processedFiles: new Set()
};

console.log('🚀 图片转发服务启动...');
console.log('📂 监听目录:', config.watchDir);
console.log('🎯 转发目标:', config.targetUrl);

// 监听文件
const watcher = chokidar.watch(config.watchDir, {
  ignored: /(^|[\/\\])\../, // 忽略隐藏文件
  persistent: true,
  ignoreInitial: false, // 启动时处理已存在的文件
  awaitWriteFinish: {
    stabilityThreshold: 2000,
    pollInterval: 100
  }
});

// 转发图片
async function forwardImage(filePath) {
  const fileName = path.basename(filePath);
  
  // 检查是否已处理
  if (config.processedFiles.has(fileName)) {
    return;
  }
  
  // 只处理jpg文件
  if (!fileName.toLowerCase().endsWith('.jpg')) {
    return;
  }
  
  console.log(`\n📤 转发图片: ${fileName}`);
  
  try {
    const fileStream = fs.createReadStream(filePath);
    const formData = new FormData();
    formData.append('image', fileStream, fileName);
    
    const url = `${config.targetUrl}?deviceId=${config.deviceId}`;
    
    const response = await axios.post(url, formData, {
      headers: formData.getHeaders(),
      timeout: 30000
    });
    
    if (response.data.code === 1 || response.data.code === 200) {
      console.log(`✅ 转发成功: ${fileName}`);
      config.processedFiles.add(fileName);
    } else {
      console.log(`❌ 转发失败: ${fileName}`, response.data.msg);
    }
    
  } catch (error) {
    console.error(`❌ 转发出错: ${fileName}`, error.message);
  }
}

// 监听新增文件
watcher.on('add', (filePath) => {
  forwardImage(filePath);
});

// 监听文件变化
watcher.on('change', (filePath) => {
  forwardImage(filePath);
});

// 错误处理
watcher.on('error', (error) => {
  console.error('❌ 监听出错:', error);
});

console.log('\n✅ 转发服务已就绪，等待图片...\n');

// 优雅退出
process.on('SIGINT', () => {
  console.log('\n\n⏹️  停止转发服务...');
  watcher.close();
  process.exit(0);
});
