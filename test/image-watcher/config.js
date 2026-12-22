/**
 * Image Watcher 配置文件
 */

module.exports = {
  // 监听目录：海康威视相机软件的图片保存目录
  // 相对路径以 image-watcher 目录为基准，也可以写绝对路径，如 'D:/Hikvision/Image'
  watchDir: './watchDir',
  
  // 服务器上传接口：图片上传后自动落盘并触发 AI 检测
  // 部署时把 127.0.0.1 换成服务器 IP
  uploadUrl: 'http://100.127.101.7:8081/cameraWatch/upload',
  
  // 支持的图片格式（扩展名，小写）
  imageExtensions: ['.jpg', '.jpeg', '.png', '.bmp', '.gif', '.webp'],
  
  // 处理后文件的目标目录
  processedDir: './watchDir/processed',
  failedDir: './watchDir/failed',
  
  // 上传超时时间（毫秒）
  uploadTimeout: 30000,
  
  // 文件稳定等待时间（毫秒）- 避免文件正在写入时就开始上传
  fileStableDelay: 500
};
