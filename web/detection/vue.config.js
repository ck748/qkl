module.exports={
  devServer:{
    port:"8082", // 设置端口 默认8080
    open:true, // 项目运行自动打开浏览器
    client: {
      overlay: {
        warnings: false, // 隐藏警告信息
        runtimeErrors: false, // 运行时错误不再弹全屏浮层（避免 ResizeObserver 等良性报错遮盖页面）
      }
    },
    // 在与port open 设置服务代理
    proxy:{
      // /api 自定义服务代理名字
      "/ai":{
        target:"http://127.0.0.1:7077", // AI 漏洞分析服务（smart_llama ai_service.py）
        changeOrigin:true,
        pathRewrite:{
          "^/ai":""
        },
        onProxyReq: (proxyReq, req, res) => {
          if (req.headers.accept && req.headers.accept.includes('text/event-stream')) {
            proxyReq.setHeader('Accept', 'text/event-stream');
            proxyReq.setHeader('Cache-Control', 'no-cache');
            proxyReq.setHeader('Connection', 'keep-alive');
          }
        },
        onProxyRes: (proxyRes, req, res) => {
          if (proxyRes.headers['content-type'] && proxyRes.headers['content-type'].includes('text/event-stream')) {
            proxyRes.headers['Cache-Control'] = 'no-cache';
            proxyRes.headers['Connection'] = 'keep-alive';
            proxyRes.headers['X-Accel-Buffering'] = 'no';
          }
        }
      },
      "/ws":{
        target:"http://localhost:8081", // 协同对话 WebSocket（后端 /ws/chat）
        changeOrigin:true,
        ws:true // 必须开，否则浏览器 ws://host:8082/ws/chat 握手会被 dev-server 404
      },
      "/api":{
        target:"http://localhost:8081", //代理到统一后的 defectDetection 后端
        changeOrigin:true, // 开启代理
        ws: true, // 启用WebSocket代理（SSE需要）
        pathRewrite:{  // 格式化path
          "^/api":""
        },
        onProxyReq: (proxyReq, req, res) => {
          // 设置正确的请求头，确保SSE能正常工作
          if (req.headers.accept && req.headers.accept.includes('text/event-stream')) {
            proxyReq.setHeader('Accept', 'text/event-stream');
            proxyReq.setHeader('Cache-Control', 'no-cache');
            proxyReq.setHeader('Connection', 'keep-alive');
          }
        },
        onProxyRes: (proxyRes, req, res) => {
          // 确保响应头正确
          if (proxyRes.headers['content-type'] && proxyRes.headers['content-type'].includes('text/event-stream')) {
            proxyRes.headers['Cache-Control'] = 'no-cache';
            proxyRes.headers['Connection'] = 'keep-alive';
            proxyRes.headers['X-Accel-Buffering'] = 'no';
          }
        }
      }
    }
  }
}
