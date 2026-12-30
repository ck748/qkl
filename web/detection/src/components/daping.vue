<template>
  <div class="blockchain-dashboard light-theme">
    <!-- 动态科技背景 - 浅色版本 -->
    <div class="tech-bg">
      <div class="grid-overlay"></div>
      <div class="radar-sweep"></div>
      <div class="particles-container" ref="particlesContainer"></div>
      <div class="data-flow"></div>
    </div>

    <!-- 顶部标题栏 -->
    <header class="dashboard-header">
      <div class="header-content">
        <div class="title-section">
          <h1 class="main-title">
            <span class="title-glow">产业联盟数据大屏</span>
            <span class="title-sub">区块链溯源监控中心</span>
          </h1>
          <div class="title-tag">
            <span class="tag-icon">◉</span>
            <span class="tag-text">LIVE DATA STREAMING</span>
          </div>
        </div>
        
        <div class="header-controls">
          <div class="time-display">
            <div class="time-label">链上时间</div>
            <div class="time-value">{{ currentTime }}</div>
          </div>
          
          <div class="control-group">
            <div class="control-btn holographic" @click="refreshData">
              <div class="btn-icon">↻</div>
              <div class="btn-label">数据同步</div>
            </div>
            
            <div class="control-btn holographic" @click="toggleDataStream">
              <div class="btn-icon">{{ dataStreaming ? '⏸' : '▶' }}</div>
              <div class="btn-label">{{ dataStreaming ? '暂停' : '实时' }}</div>
            </div>
            
            <div class="custom-select">
              <select v-model="dataMode" @change="changeDataMode">
                <option value="realtime">实时监控</option>
                <option value="history">历史追溯</option>
                <option value="analysis">智能分析</option>
              </select>
              <div class="select-arrow">▼</div>
            </div>
          </div>
        </div>
      </div>
    </header>

    <!-- 主内容区 -->
    <main class="dashboard-content">
      <!-- 左侧：上链总览 -->
      <div class="panel left-panel">
        <div class="panel-header">
          <h3 class="panel-title">
            <span class="title-line"></span>
            <span>上链总览</span>
          </h3>
          <div class="panel-subtitle">BLOCKCHAIN OVERVIEW</div>
        </div>
        
        <div class="chain-stats">
          <div class="stat-card neon-card" v-for="stat in stats" :key="stat.label">
            <div class="stat-icon">{{ stat.icon }}</div>
            <div class="stat-content">
              <div class="stat-value">{{ stat.value }}</div>
              <div class="stat-label">{{ stat.label }}</div>
              <div class="stat-trend" :class="stat.trendClass">
                {{ stat.trend }}
              </div>
            </div>
          </div>
        </div>

        <!-- 最近上链交易流水 -->
        <div class="tx-feed">
          <div class="feed-header">
            <h4>最近上链交易流水</h4>
            <div class="feed-filter">
              <span
                v-for="f in feedFilters"
                :key="f.value"
                :class="{active: feedChain === f.value}"
                @click="feedChain = f.value"
              >
                {{ f.label }}
              </span>
            </div>
          </div>
          <div class="feed-body">
            <div v-if="!filteredFeed.length" class="feed-empty">
              {{ txFeedLoading ? '正在从链上读取交易…' : '最近区块暂无交易' }}
            </div>
            <div v-else class="feed-list">
              <div
                class="feed-item"
                v-for="tx in filteredFeed"
                :key="tx.key"
                @click="selectFeedBlock(tx)"
              >
                <div class="feed-top">
                  <span class="feed-chain" :class="tx.chain">{{ tx.chainLabel }}</span>
                  <span class="feed-block">#{{ tx.blockNumber }}</span>
                  <span class="feed-time">{{ formatBlockTime(tx.timestamp) }}</span>
                  <span class="feed-status" :class="tx.statusClass">{{ tx.statusText }}</span>
                </div>
                <div class="feed-main">
                  <span class="feed-method">{{ tx.methodLabel }}</span>
                  <span class="feed-params" v-if="tx.paramPreview.length">
                    <span class="feed-param" v-for="p in tx.paramPreview" :key="p.name">{{ p.name }}={{ p.value }}</span>
                  </span>
                </div>
                <div class="feed-hash">{{ tx.hashShort }}</div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 中间：区块链可视化 -->
      <div class="panel center-panel">
        <div class="panel-header">
          <h3 class="panel-title">
            <span class="title-line"></span>
            <span>双链区块可视化</span>
          </h3>
          <div class="panel-subtitle">BLOCKCHAIN VISUALIZATION</div>
        </div>
        
        <!-- 双链区块链可视化 -->
        <div class="blockchain-visualization">
          <div class="visualization-container">
            <!-- 两条主链连接线 -->
            <div class="chain-line main-chain-line"></div>
            <div class="chain-line secondary-chain-line"></div>
            
            <!-- 链标签 - 只调整私有链位置 -->
            <div class="chain-label private-chain">
              <div class="chain-tag">私有链</div>
            </div>
            <div class="chain-label alliance-chain">
              <div class="chain-tag">联盟链</div>
            </div>
            
            <!-- 第一条链：私有链区块节点 - 显示5个 -->
            <div class="chain-nodes chain-1">
              <div 
                class="block-node" 
                v-for="(block, index) in chain1Blocks" 
                :key="'chain1-' + block.hash"
                :style="getNodeStyle(index, 'chain1')"
                @click="inspectBlock(block)"
              >
                <div class="node-core" :class="{active: selectedBlock?.hash === block.hash}">
                  <div class="node-pulse"></div>
                  <div class="node-content">
                    <div class="node-number">#{{ block.number }}</div>
                    <div class="node-time">{{ formatBlockTime(block.timestamp) }}</div>
                  </div>
                </div>
                <div class="node-connection" v-if="index < chain1Blocks.length - 1"></div>
              </div>
            </div>
            
            <!-- 第二条链：联盟链区块节点 - 显示5个 -->
            <div class="chain-nodes chain-2">
              <div 
                class="block-node" 
                v-for="(block, index) in chain2Blocks" 
                :key="'chain2-' + block.hash"
                :style="getNodeStyle(index, 'chain2')"
                @click="inspectBlock(block)"
              >
                <div class="node-core secondary" :class="{active: selectedBlock?.hash === block.hash}">
                  <div class="node-pulse"></div>
                  <div class="node-content">
                    <div class="node-number">#{{ block.number }}</div>
                    <div class="node-time">{{ formatBlockTime(block.timestamp) }}</div>
                  </div>
                </div>
                <div class="node-connection secondary" v-if="index < chain2Blocks.length - 1"></div>
              </div>
            </div>
            
            <!-- 链间连接线 -->
            <div class="inter-chain-connections">
              <div 
                class="inter-chain-line" 
                v-for="(_, index) in chain1Blocks" 
                :key="'connection-' + index"
                :style="getInterChainLineStyle(index)"
              ></div>
            </div>
          </div>
        </div>

        <!-- 区块详情 -->
        <div class="block-detail" v-if="selectedBlock">
          <div class="detail-header">
            <h4>区块详情 <span class="block-count">(总区块数: {{ formatNumber(blockchainStats.totalBlocks) }})</span></h4>
            <div class="block-status">
              <span class="status-dot valid"></span>
              <span>已验证</span>
            </div>
          </div>
          <div class="detail-content">
            <div class="detail-grid">
              <div class="detail-item">
                <label>区块高度</label>
                <span class="value-highlight">#{{ selectedBlock.number }}</span>
              </div>
              <div class="detail-item">
                <label>哈希值</label>
                <span class="value-code">{{ selectedBlock.hash.slice(0, 20) }}...</span>
              </div>
              <div class="detail-item">
                <label>时间戳</label>
                <span>{{ formatTime(selectedBlock.timestamp) }}</span>
              </div>
              <div class="detail-item">
                <label>交易数</label>
                <span class="product-value">{{ selectedBlock.txCount }}</span>
              </div>
            </div>
            
            <div class="block-data">
              <label>链上交易（ABI 解码）</label>
              <div class="data-content" v-if="selectedBlock.transactions && selectedBlock.transactions.length">
                <div class="data-item" v-for="(tx, ti) in selectedBlock.transactions" :key="tx.hash || ti">
                  <span class="data-key">#{{ ti + 1 }} {{ tx.contract ? tx.contract + '.' : '' }}{{ tx.method || '未知方法' }}</span>
                  <span class="data-value">
                    <span v-for="p in (tx.params || [])" :key="p.name" class="tx-param">{{ p.name }}={{ p.value }}</span>
                    <span v-if="!tx.params || !tx.params.length">{{ (tx.hash || '').slice(0, 18) }}...</span>
                  </span>
                </div>
              </div>
              <div class="data-content" v-else>
                <div class="data-item"><span class="data-value">{{ selectedBlock.transactions ? '该区块无交易' : '交易详情加载中...' }}</span></div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 右侧：产品溯源 -->
      <div class="panel right-panel">
        <div class="panel-header">
          <h3 class="panel-title">
            <span class="title-line"></span>
            <span>产品溯源</span>
          </h3>
          <div class="panel-subtitle">PRODUCT TRACEABILITY</div>
        </div>
        
        <!-- 溯源查询 -->
        <div class="trace-query">
          <div class="query-input-group">
            <div class="input-prefix">
              <span class="prefix-icon">🔍</span>
              <span class="prefix-text">产品溯源查询</span>
            </div>
            <div class="custom-input">
              <input 
                v-model="queryId" 
                placeholder="输入产品ID或批次号"
                @keyup.enter="searchTrace"
              />
              <button class="query-btn" @click="searchTrace">
                查询
              </button>
            </div>
          </div>
          
          <div class="query-examples">
            <span class="example-label">示例:</span>
            <span 
              v-for="example in examples" 
              :key="example"
              class="example-item"
              @click="queryId = example; searchTrace()"
            >
              {{ example }}
            </span>
          </div>
        </div>

        <!-- 溯源结果容器 -->
        <div class="trace-result-container" ref="traceResultContainer">
          <div class="trace-result" v-if="traceResult">
            <div class="result-header">
              <div class="result-title">
                <h4>溯源结果</h4>
                <div class="product-id-display">{{ traceResult.productId }}</div>
              </div>
              <div class="result-status">
                <span class="status-badge" :class="traceResult.statusClass">{{ traceResult.traceStatus }}</span>
                <span class="status-time">{{ traceResult.updateTime }}</span>
              </div>
            </div>
            
            <div class="product-quick-info">
              <div class="quick-info-item">
                <span class="info-label">产品批次</span>
                <span class="info-value">{{ traceResult.batch }}</span>
              </div>
              <div class="quick-info-item">
                <span class="info-label">生产状态</span>
                <span class="info-value" :class="traceResult.productionStatusClass">
                  {{ traceResult.productionStatus }}
                </span>
              </div>
              <div class="quick-info-item">
                <span class="info-label">质量评级</span>
                <span class="info-value" :class="traceResult.qualityClass">
                  {{ traceResult.quality }}
                </span>
              </div>
            </div>

            <!-- 可滚动的时间线 -->
            <div class="trace-timeline-wrapper">
              <div class="timeline-header">
                <div class="timeline-title">生产溯源流程</div>
                <div class="timeline-stats">
                  <span>共 {{ traceResult.steps.length }} 个工序</span>
                  <span class="scroll-hint">↕️ 可滚动查看更多</span>
                </div>
              </div>
              
              <div class="timeline-container" ref="timelineContainer">
                <div 
                  class="timeline-item" 
                  v-for="(step, index) in traceResult.steps" 
                  :key="index"
                >
                  <div class="timeline-marker">
                    <div class="marker-icon">{{ step.icon }}</div>
                    <div class="marker-line" v-if="index < traceResult.steps.length - 1"></div>
                  </div>
                  <div class="timeline-content">
                    <div class="timeline-header">
                      <span class="timeline-stage">{{ step.stage }}</span>
                      <span class="timeline-time">{{ step.time }}</span>
                    </div>
                    <div class="timeline-desc">{{ step.description }}</div>
                    <div class="timeline-meta">
                      <span class="meta-item" v-if="step.operator">
                        <span class="meta-icon">👤</span>
                        {{ step.operator }}
                      </span>
                      <span class="meta-item" v-if="step.equipment">
                        <span class="meta-icon">⚙️</span>
                        {{ step.equipment }}
                      </span>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <!-- 最近查询记录 -->
          <div class="recent-queries" v-if="recentQueries.length > 0">
            <div class="queries-header">
              <h4>最近查询记录</h4>
              <div class="queries-controls">
                <span class="queries-count">共 {{ recentQueries.length }} 条</span>
                <button class="clear-btn" @click="clearRecentQueries">清空</button>
              </div>
            </div>
            <div class="queries-list">
              <div 
                class="query-item" 
                v-for="(query, index) in recentQueries" 
                :key="index"
                @click="queryId = query.id; searchTrace()"
              >
                <div class="query-icon">📋</div>
                <div class="query-info">
                  <div class="query-id">{{ query.id }}</div>
                  <div class="query-meta">
                    <span class="query-time">{{ query.time }}</span>
                    <span class="query-status" :class="query.statusClass">{{ query.status }}</span>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </main>

    <!-- 底部状态栏 -->
    <footer class="dashboard-footer">
      <div class="footer-content">
        <div class="system-status">
          <div class="status-item">
            <span class="status-dot online"></span>
            <span>区块链网络: <strong>{{ networkStatus }}</strong></span>
          </div>
          <div class="status-item">
            <span class="status-dot sync"></span>
            <span>数据同步: <strong>{{ syncProgress }}%</strong></span>
          </div>
          <div class="status-item">
            <span class="status-dot nodes"></span>
            <span>活跃节点: <strong>{{ blockchainStats.activeNodes }}</strong></span>
          </div>
          <div class="status-item">
            <span class="status-dot transaction"></span>
            <span>今日上链: <strong>{{ formatNumber(blockchainStats.todayTransactions) }}</strong></span>
          </div>
        </div>
        
        <div class="data-info">
          <span class="info-item">区块高度: <strong>#{{ formatNumber(blockchainStats.totalBlocks) }}</strong></span>
          <span class="info-item">出块时间: <strong>{{ blockchainStats.blockTime }}</strong></span>
          <span class="info-item">交易成功率: <strong>{{ blockchainStats.dataIntegrity }}</strong></span>
        </div>
      </div>
    </footer>

    <!-- 消息提示 -->
    <div class="message-container">
      <div v-if="showMessage" class="message" :class="messageType">
        <div class="message-icon">
          <span v-if="messageType === 'success'">✓</span>
          <span v-if="messageType === 'info'">ℹ</span>
          <span v-if="messageType === 'warning'">⚠</span>
        </div>
        <div class="message-text">{{ messageText }}</div>
      </div>
    </div>
  </div>
</template>

<script>
import axios from 'axios';

export default {
  name: 'BlockchainDashboard',
  data() {
    return {
      // 系统状态
      dataMode: 'realtime',
      dataStreaming: true,
      currentTime: '',
      syncProgress: 100,
      
      // 消息提示
      showMessage: false,
      messageText: '',
      messageType: 'success',
      
      // 统计数据
      stats: [
        {
          icon: '⛓️',
          value: '--',
          label: '区块总数',
          trend: '加载中',
          trendClass: 'trend-up'
        },
        {
          icon: '📦',
          value: '--',
          label: '今日上链',
          trend: '加载中',
          trendClass: 'trend-up'
        },
        {
          icon: '⚡',
          value: '--',
          label: '平均出块',
          trend: '加载中',
          trendClass: 'trend-down'
        },
        {
          icon: '🔗',
          value: '--',
          label: '交易成功率',
          trend: '加载中',
          trendClass: 'trend-stable'
        }
      ],
      
      // 区块链统计数据
      blockchainStats: {
        totalBlocks: 0,
        todayTransactions: 0,
        activeNodes: 0,
        blockTime: '--',
        dataIntegrity: '--'
      },
      
      // 链连接状态与轮询计数（真实接口返回）
      networkStatus: '连接中',
      chainAvailable: { private: false, consortium: false },
      pollTick: 0,
      
      // 查询相关
      queryId: 'SN-89-67',
      selectedBlock: null,
      traceResult: null,
      recentQueries: [],
      
      // 最近上链交易流水（真实链上交易）
      txFeed: [],
      txFeedLoading: false,
      feedChain: 'all',
      feedFilters: [
        { label: '全部', value: 'all' },
        { label: '私有链', value: 'private' },
        { label: '联盟链', value: 'consortium' }
      ],
      txDetailCache: {},
      
      // 示例产品ID - 改为SN-数字数字-数字数字格式
      examples: ['SN-89-67', 'SN-45-23', 'SN-92-72', 'SN-67-34', 'SN-81-56'],
      
      // 两条链的区块数据
      chain1Blocks: [],
      chain2Blocks: [],
      
      // 定时器
      timeInterval: null,
      dataStreamInterval: null,
      messageTimer: null,
      
    };
  },
  created() {
    this.fetchOverview();
    this.fetchBlocks();
    this.fetchTxFeed();
    // 默认展示 SN-89-67 的产品溯源信息
    this.searchTrace();
  },
  mounted() {
    this.initTime();
    this.initParticles();
    this.startPolling();
    this.loadRecentQueries();
  },
  beforeUnmount() {
    this.clearIntervals();
  },
  computed: {
    // 按链筛选后的交易流水
    filteredFeed() {
      if (this.feedChain === 'all') return this.txFeed;
      return this.txFeed.filter(tx => tx.chain === this.feedChain);
    }
  },
  methods: {
    // 拉取大屏总览（真实链数据）
    fetchOverview() {
      axios.get('/api/chain/dashboard/overview').then(res => {
        if (res.data && res.data.code === 200 && res.data.data) {
          this.applyOverview(res.data.data);
        } else {
          this.networkStatus = '不可达';
        }
      }).catch(() => {
        this.networkStatus = '不可达';
      });
    },
    
    // 应用总览数据
    applyOverview(d) {
      const priv = d.private || {};
      const cons = d.consortium || {};
      this.chainAvailable = { private: !!priv.available, consortium: !!cons.available };
      this.networkStatus = (priv.available || cons.available) ? '运行中' : '不可达';
      this.blockchainStats = {
        totalBlocks: priv.height || 0,
        todayTransactions: (priv.todayTx || 0) + (cons.todayTx || 0),
        activeNodes: (priv.activeNodes || 0) + (cons.activeNodes || 0),
        blockTime: priv.avgBlockIntervalSec != null ? priv.avgBlockIntervalSec + 's' : '--',
        dataIntegrity: priv.txSuccessRate != null ? priv.txSuccessRate + '%' : '--'
      };
      if (this.stats && this.stats.length >= 4) {
        this.stats[0].value = priv.height || 0;
        this.stats[0].trend = `私有链 ${priv.height || 0} / 联盟链 ${cons.height || 0}`;
        this.stats[1].value = (priv.todayTx || 0) + (cons.todayTx || 0);
        this.stats[1].trend = `今日区块 ${(priv.todayBlocks || 0) + (cons.todayBlocks || 0)}`;
        this.stats[2].value = priv.avgBlockIntervalSec != null ? priv.avgBlockIntervalSec + 's' : '--';
        this.stats[2].trend = '最近100个区块均值';
        this.stats[3].value = priv.txSuccessRate != null ? priv.txSuccessRate + '%' : '--';
        this.stats[3].trend = `采样 ${priv.txSampleCount || 0} 笔回执`;
      }
      if (priv.recentProductIds && priv.recentProductIds.length) {
        this.examples = priv.recentProductIds;
      }
    },
    
    // 拉取双链最近区块
    fetchBlocks() {
      axios.get('/api/chain/dashboard/blocks', { params: { chain: 'private', limit: 5 } }).then(res => {
        if (res.data && res.data.code === 200 && res.data.data) {
          this.chain1Blocks = res.data.data;
          if (!this.selectedBlock && this.chain1Blocks.length > 0) {
            this.inspectBlock(this.chain1Blocks[0]);
          }
        }
      }).catch(() => {});
      axios.get('/api/chain/dashboard/blocks', { params: { chain: 'consortium', limit: 5 } }).then(res => {
        if (res.data && res.data.code === 200 && res.data.data) {
          this.chain2Blocks = res.data.data;
        }
      }).catch(() => {});
    },
    
    // 拉取最近上链交易流水（真实链上交易，按区块时间倒序）
    fetchTxFeed() {
      const chains = ['private', 'consortium'];
      this.txFeedLoading = true;
      Promise.all(chains.map(chain =>
        axios.get('/api/chain/dashboard/blocks', { params: { chain, limit: 10 } })
          .then(res => {
            if (!res.data || res.data.code !== 200 || !res.data.data) return [];
            return res.data.data.filter(b => b && b.txCount > 0);
          })
          .catch(() => [])
      )).then(groups => {
        const pending = [];
        groups.forEach((blocks, i) => {
          blocks.forEach(b => {
            const key = chains[i] + ':' + b.number;
            if (this.txDetailCache[key]) return;
            pending.push({ key, chain: chains[i], number: b.number, timestamp: b.timestamp });
          });
        });
        if (!pending.length) {
          this.txFeedLoading = false;
          this.rebuildTxFeed();
          return null;
        }
        return Promise.all(pending.map(item =>
          axios.get('/api/chain/dashboard/block', { params: { chain: item.chain, number: item.number } })
            .then(res => {
              if (res.data && res.data.code === 200 && res.data.data) {
                this.$set(this.txDetailCache, item.key, {
                  chain: item.chain,
                  number: item.number,
                  timestamp: item.timestamp,
                  transactions: res.data.data.transactions || []
                });
              }
            })
            .catch(() => {})
        )).then(() => {
          this.txFeedLoading = false;
          this.rebuildTxFeed();
        });
      }).catch(() => {
        this.txFeedLoading = false;
      });
    },
    
    // 由已缓存的区块交易重建流水列表
    rebuildTxFeed() {
      const rows = [];
      Object.keys(this.txDetailCache).forEach(key => {
        const blk = this.txDetailCache[key];
        (blk.transactions || []).forEach((tx, idx) => {
          rows.push(this.buildFeedRow(blk, tx, idx));
        });
      });
      rows.sort((a, b) => b.timestamp - a.timestamp);
      this.txFeed = rows.slice(0, 40);
    },
    
    // 组装单条流水
    buildFeedRow(blk, tx, idx) {
      const params = tx.params || [];
      const status = tx.status;
      const short = v => {
        const s = String(v == null ? '' : v);
        return s.length > 26 ? s.slice(0, 26) + '…' : s;
      };
      return {
        key: blk.chain + '-' + blk.number + '-' + (tx.hash || idx),
        chain: blk.chain,
        chainLabel: blk.chain === 'consortium' ? '联盟链' : '私有链',
        blockNumber: blk.number,
        timestamp: blk.timestamp,
        methodLabel: (tx.contract ? tx.contract + '.' : '') + (tx.method || '未知方法'),
        paramPreview: params.slice(0, 3).map(p => ({ name: p.name, value: short(p.value) })),
        hashShort: (tx.hash || '').slice(0, 20),
        statusClass: status === 0 ? 'ok' : (status == null || status < 0 ? 'unknown' : 'fail'),
        statusText: status === 0 ? '成功' : (status == null || status < 0 ? '未知' : '失败')
      };
    },
    
    // 点击流水定位到对应区块
    selectFeedBlock(tx) {
      const list = tx.chain === 'consortium' ? this.chain2Blocks : this.chain1Blocks;
      const hit = (list || []).find(b => b.number === tx.blockNumber);
      this.inspectBlock(hit || { number: tx.blockNumber, chain: tx.chain, timestamp: tx.timestamp, txCount: 0 });
    },
    
    // 显示消息
    showMessageFn(text, type = 'success') {
      this.showMessage = true;
      this.messageText = text;
      this.messageType = type;
      
      if (this.messageTimer) {
        clearTimeout(this.messageTimer);
      }
      
      this.messageTimer = setTimeout(() => {
        this.showMessage = false;
      }, 3000);
    },
    
    // 初始化时间
    initTime() {
      const updateTime = () => {
        const now = new Date();
        this.currentTime = now.toLocaleTimeString('zh-CN', { 
          hour12: false,
          hour: '2-digit',
          minute: '2-digit',
          second: '2-digit'
        });
      };
      updateTime();
      this.timeInterval = setInterval(updateTime, 1000);
    },
    

    // 初始化粒子效果
    initParticles() {
      const container = this.$refs.particlesContainer;
      if (!container) return;
      
      for (let i = 0; i < 50; i++) {
        const particle = document.createElement('div');
        particle.className = 'particle';
        particle.style.cssText = `
          left: ${Math.random() * 100}%;
          top: ${Math.random() * 100}%;
          width: ${Math.random() * 2 + 1}px;
          height: ${Math.random() * 2 + 1}px;
          opacity: ${Math.random() * 0.3 + 0.1};
          animation-delay: ${Math.random() * 5}s;
          animation-duration: ${Math.random() * 10 + 15}s;
        `;
        container.appendChild(particle);
      }
    },
    
    // 启动实时轮询
    startPolling() {
      if (this.dataStreamInterval) {
        clearInterval(this.dataStreamInterval);
        this.dataStreamInterval = null;
      }
      if (!this.dataStreaming) return;
      this.dataStreamInterval = setInterval(() => {
        this.fetchOverview();
        this.fetchBlocks();
        this.pollTick++;
        if (this.pollTick % 6 === 0) {
          this.fetchTxFeed();
        }
      }, 10000);
    },
    
    // 清理定时器
    clearIntervals() {
      if (this.timeInterval) clearInterval(this.timeInterval);
      if (this.dataStreamInterval) clearInterval(this.dataStreamInterval);
      if (this.messageTimer) clearTimeout(this.messageTimer);
    },
    

    // 刷新数据
    refreshData() {
      this.syncProgress = 0;
      this.showMessageFn('开始同步数据...', 'info');
      
      // 触发一次真实数据拉取
      this.fetchOverview();
      this.fetchBlocks();
      this.fetchTxFeed();
      const syncInterval = setInterval(() => {
        this.syncProgress += 20;
        if (this.syncProgress >= 100) {
          clearInterval(syncInterval);
          this.syncProgress = 100;
          this.showMessageFn('数据已同步更新', 'success');
        }
      }, 200);
    },
    
    // 切换数据流
    toggleDataStream() {
      this.dataStreaming = !this.dataStreaming;
      if (this.dataStreaming) {
        this.startPolling();
        this.showMessageFn('已开启实时数据流', 'success');
      } else {
        if (this.dataStreamInterval) {
          clearInterval(this.dataStreamInterval);
          this.dataStreamInterval = null;
        }
        this.showMessageFn('已暂停实时数据流', 'info');
      }
    },
    
    // 切换数据模式
    changeDataMode() {
      const modeNames = {
        realtime: '实时监控',
        history: '历史追溯',
        analysis: '智能分析'
      };
      this.showMessageFn(`切换到${modeNames[this.dataMode]}模式`, 'info');
    },
    
    // 获取节点样式 - 调整节点间距以适应5个节点
    getNodeStyle(index, chain) {
      const baseDelay = index * 0.1;
      const translateX = index * 60; // 减小间距以适应5个节点
      const translateY = chain === 'chain1' ? -50 : 30;
      const scale = 1 + (index * 0.05);
      
      return {
        transform: `translate(${translateX}px, ${translateY}px) scale(${scale})`,
        animationDelay: `${baseDelay}s`,
        zIndex: 10 - index
      };
    },
    
    // 获取链间连接线样式 - 调整位置以适应5个节点
    getInterChainLineStyle(index) {
      const translateX = index * 60 + 25; // 调整位置
      const height = 80;
      
      return {
        left: `${translateX}px`,
        height: `${height}px`,
        animationDelay: `${index * 0.1}s`
      };
    },
    

    // 检查区块 - 拉取真实交易详情（ABI 解码）
    inspectBlock(block) {
      this.selectedBlock = { ...block, transactions: null };
      this.showMessageFn(`已选中区块 #${block.number}`, 'info');
      axios.get('/api/chain/dashboard/block', {
        params: { chain: block.chain || 'private', number: block.number }
      }).then(res => {
        if (res.data && res.data.code === 200 && res.data.data) {
          this.selectedBlock = { ...this.selectedBlock, ...res.data.data };
        } else {
          this.showMessageFn((res.data && res.data.message) || '区块详情获取失败', 'warning');
        }
      }).catch(e => {
        this.showMessageFn('区块详情获取失败: ' + e.message, 'warning');
      });
    },
    
    // 搜索溯源 - 随机选择模板
    searchTrace() {
      if (!this.queryId.trim()) {
        this.showMessageFn('请输入产品ID或批次号', 'warning');
        return;
      }
      
      // 保存到最近查询
      this.addRecentQuery(this.queryId);
      
      // 调用真实溯源接口
      axios.get(`/api/trace/query/${encodeURIComponent(this.queryId)}`).then(res => {
        if (res.data && res.data.code === 200 && res.data.data) {
          this.traceResult = this.buildTraceResult(res.data.data);
          this.showMessageFn(`已找到产品 ${this.queryId} 的链上溯源记录`, 'success');
        } else {
          this.traceResult = null;
          this.showMessageFn((res.data && res.data.message) || '链上未查到该产品', 'warning');
        }
        this.$nextTick(() => {
          const container = this.$refs.traceResultContainer;
          if (container) { container.scrollTop = 0; }
        });
      }).catch(e => {
        this.traceResult = null;
        this.showMessageFn('溯源查询失败: ' + e.message, 'warning');
      });
    },
    
    // 将溯源接口返回数据组装为时间线步骤
    buildTraceResult(d) {
      const steps = [];
      const push = (stage, icon, map) => {
        if (!map) return;
        const parts = [];
        Object.keys(map).forEach(k => {
          const v = map[k];
          if (v !== null && typeof v !== 'object') {
            parts.push(`${k}: ${v}`);
          }
        });
        steps.push({
          stage,
          icon,
          time: map.time || map.packTime || map.cutTime || '',
          description: parts.join(', '),
          operator: map.operator || '',
          equipment: map.equipmentNo || map.equipment || ''
        });
      };
      push('原材料', '📦', d.rawMaterial);
      if (d.workshop1) {
        push('车间一·下料', '🔧', d.workshop1.cutting);
        push('车间一·压制', '🔧', d.workshop1.pressing);
        push('车间一·锻造', '🔧', d.workshop1.forging);
      }
      if (d.workshop2) {
        push('车间二·钻孔', '🔧', d.workshop2.drilling);
        push('车间二·热处理', '🔥', d.workshop2.heatTreatment);
        push('车间二·车削', '🔧', d.workshop2.turning);
        push('车间二·齿轮', '⚙️', d.workshop2.gear);
      }
      if (d.workshop3) {
        push('车间三·淬火', '🔥', d.workshop3.quenching);
        push('车间三·校直', '🔧', d.workshop3.straightening);
        push('车间三·检测', '🔍', d.workshop3.inspection);
        push('车间三·精车', '🔧', d.workshop3.fineTurning);
      }
      if (d.workshop4) {
        push('车间四·喷漆', '🎨', d.workshop4.painting);
        push('车间四·包装', '📦', d.workshop4.packing);
        push('车间四·质检', '✅', d.workshop4.quality);
      }
      const packed = !!(d.workshop4 && d.workshop4.packing);
      return {
        productId: d.productId,
        batch: d.materialBatch || '--',
        productionStatus: packed ? '已完成' : '生产中',
        productionStatusClass: packed ? 'success' : '',
        quality: d.qualityStatus || '--',
        qualityClass: d.qualityStatus === '合格' ? 'excellent' : '',
        traceStatus: d.isOnChain ? '链上存证' : '未上链',
        statusClass: d.isOnChain ? 'complete' : '',
        updateTime: this.formatTime(Date.now()),
        steps
      };
    },
    
    // 添加最近查询
    addRecentQuery(queryId) {
      // 检查是否已存在相同查询
      const existingIndex = this.recentQueries.findIndex(q => q.id === queryId);
      if (existingIndex > -1) {
        this.recentQueries.splice(existingIndex, 1);
      }
      
      const query = {
        id: queryId,
        time: new Date().toLocaleTimeString('zh-CN', {
          hour: '2-digit',
          minute: '2-digit'
        }),
        status: '成功',
        statusClass: 'success'
      };
      
      this.recentQueries.unshift(query);
      if (this.recentQueries.length > 5) {
        this.recentQueries.pop();
      }
      
      // 保存到本地存储
      localStorage.setItem('recentQueries', JSON.stringify(this.recentQueries));
    },
    
    // 清空最近查询
    clearRecentQueries() {
      if (confirm('确定要清空最近查询记录吗？')) {
        this.recentQueries = [];
        localStorage.removeItem('recentQueries');
        this.showMessageFn('已清空最近查询记录', 'info');
      }
    },
    
    // 加载最近查询
    loadRecentQueries() {
      try {
        const saved = localStorage.getItem('recentQueries');
        if (saved) {
          this.recentQueries = JSON.parse(saved);
        }
      } catch (e) {
        console.log('加载最近查询记录失败', e);
      }
    },
    
    // 格式化数字
    formatNumber(num) {
      if (typeof num === 'string') {
        num = parseInt(num.replace(/,/g, '')) || 0;
      }
      if (typeof num !== 'number') return '0';
      return num.toLocaleString('en-US');
    },
    
    // 格式化时间
    formatTime(timestamp) {
      const date = new Date(timestamp);
      return date.toLocaleString('zh-CN', {
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit'
      });
    },
    
    // 格式化区块时间
    formatBlockTime(timestamp) {
      const now = Date.now();
      const diff = now - timestamp;
      const minutes = Math.floor(diff / 60000);
      
      if (minutes < 1) return '刚刚';
      if (minutes < 60) return `${minutes}分钟前`;
      
      const hours = Math.floor(minutes / 60);
      if (hours < 24) return `${hours}小时前`;
      
      const days = Math.floor(hours / 24);
      return `${days}天前`;
    }
  }
};
</script>

<style scoped>
/* 白色主题样式 */
.blockchain-dashboard.light-theme {
  width: 100%;
  height: 100vh;
  background: linear-gradient(135deg, #f8fafc 0%, #eef2f7 30%, #ffffff 100%);
  color: #333;
  font-family: 'Segoe UI', 'Microsoft YaHei', sans-serif;
  overflow: hidden;
  position: relative;
}

/* 科技背景效果 - 浅色版本 */
.light-theme .tech-bg {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  pointer-events: none;
  z-index: 0;
  overflow: hidden;
}

.light-theme .grid-overlay {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-image: 
    linear-gradient(rgba(10, 102, 204, 0.08) 1px, transparent 1px),
    linear-gradient(90deg, rgba(10, 102, 204, 0.08) 1px, transparent 1px);
  background-size: 60px 60px;
  opacity: 0.3;
}

.light-theme .radar-sweep {
  position: absolute;
  top: 50%;
  left: 50%;
  width: 1000px;
  height: 1000px;
  transform: translate(-50%, -50%);
  background: conic-gradient(
    transparent 0deg,
    rgba(10, 102, 204, 0.08) 10deg,
    transparent 20deg
  );
  animation: radar 8s infinite linear;
  border-radius: 50%;
  opacity: 0.1;
}

@keyframes radar {
  from {
    transform: translate(-50%, -50%) rotate(0deg);
  }
  to {
    transform: translate(-50%, -50%) rotate(360deg);
  }
}

.light-theme .data-flow {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 2px;
  background: linear-gradient(90deg, 
    transparent,
    rgba(10, 102, 204, 0.5),
    transparent
  );
  animation: flowMove 4s linear infinite;
  z-index: 1;
}

@keyframes flowMove {
  0% {
    transform: translateX(-100%);
  }
  100% {
    transform: translateX(100%);
  }
}

.light-theme .particles-container {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  overflow: hidden;
}

.light-theme .particle {
  position: absolute;
  background: rgba(10, 102, 204, 0.15);
  border-radius: 50%;
  animation: float 20s infinite linear;
}

@keyframes float {
  0% {
    transform: translateY(100vh) translateX(0);
  }
  100% {
    transform: translateY(-100px) translateX(100px);
  }
}

/* 顶部标题栏 */
.light-theme .dashboard-header {
  position: relative;
  z-index: 10;
  padding: 20px 30px 10px;
}

.light-theme .header-content {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.light-theme .title-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.light-theme .main-title {
  display: flex;
  align-items: baseline;
  gap: 15px;
  margin: 0;
}

.light-theme .title-glow {
  font-size: 32px;
  font-weight: 700;
  background: linear-gradient(135deg, #0a66cc 0%, #0066ff 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
  text-shadow: 0 0 15px rgba(10, 102, 204, 0.2);
}

.light-theme .title-sub {
  font-size: 18px;
  font-weight: 300;
  color: rgba(0, 0, 0, 0.7);
}

.light-theme .title-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  background: rgba(10, 102, 204, 0.08);
  border: 1px solid rgba(10, 102, 204, 0.2);
  border-radius: 4px;
  font-size: 12px;
}

.light-theme .tag-icon {
  color: #00a86b;
  animation: pulse 1.5s infinite;
}

@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.5; }
}

.light-theme .tag-text {
  color: rgba(0, 0, 0, 0.8);
}

.light-theme .header-controls {
  display: flex;
  align-items: center;
  gap: 20px;
}

.light-theme .time-display {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
}

.light-theme .time-label {
  font-size: 12px;
  color: rgba(0, 0, 0, 0.5);
  margin-bottom: 2px;
}

.light-theme .time-value {
  font-size: 20px;
  font-family: 'Courier New', monospace;
  color: #0a66cc;
  text-shadow: 0 0 8px rgba(10, 102, 204, 0.3);
}

.light-theme .control-group {
  display: flex;
  align-items: center;
  gap: 12px;
}

.light-theme .control-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 8px 12px;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(10, 102, 204, 0.2);
  border-radius: 6px;
  cursor: pointer;
  transition: all 0.3s ease;
  min-width: 60px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.05);
}

.light-theme .control-btn.holographic {
  position: relative;
  overflow: hidden;
}

.light-theme .control-btn.holographic::before {
  content: '';
  position: absolute;
  top: -2px;
  left: -2px;
  right: -2px;
  bottom: -2px;
  background: linear-gradient(45deg, 
    transparent,
    rgba(10, 102, 204, 0.1),
    transparent
  );
  z-index: -1;
  animation: hologram 2s infinite linear;
}

@keyframes hologram {
  0% { background-position: -200% 0; }
  100% { background-position: 200% 0; }
}

.light-theme .control-btn:hover {
  background: rgba(10, 102, 204, 0.08);
  border-color: #0a66cc;
  transform: translateY(-1px);
  box-shadow: 0 5px 15px rgba(10, 102, 204, 0.15);
}

.light-theme .btn-icon {
  font-size: 18px;
  color: #0a66cc;
  margin-bottom: 4px;
}

.light-theme .btn-label {
  font-size: 11px;
  color: rgba(0, 0, 0, 0.7);
}

.light-theme .custom-select {
  position: relative;
  width: 120px;
}

.light-theme .custom-select select {
  width: 100%;
  padding: 8px 12px;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(10, 102, 204, 0.2);
  border-radius: 6px;
  color: #333;
  font-size: 14px;
  cursor: pointer;
  appearance: none;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.05);
}

.light-theme .custom-select .select-arrow {
  position: absolute;
  right: 12px;
  top: 50%;
  transform: translateY(-50%);
  color: #0a66cc;
  pointer-events: none;
}

/* 主内容区 */
.light-theme .dashboard-content {
  position: relative;
  z-index: 5;
  display: grid;
  grid-template-columns: 1.2fr 1.6fr 1.2fr;
  gap: 20px;
  padding: 0 30px 20px;
  height: calc(100vh - 150px);
  overflow: hidden;
}

.light-theme .panel {
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(10, 102, 204, 0.1);
  border-radius: 12px;
  backdrop-filter: blur(10px);
  padding: 20px;
  display: flex;
  flex-direction: column;
  position: relative;
  overflow: hidden;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.05);
}

.light-theme .panel::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 1px;
  background: linear-gradient(90deg, 
    transparent,
    rgba(10, 102, 204, 0.4),
    transparent
  );
}

.light-theme .panel-header {
  margin-bottom: 20px;
}

.light-theme .panel-title {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0 0 5px 0;
  font-size: 18px;
  color: #333;
}

.light-theme .title-line {
  width: 4px;
  height: 20px;
  background: linear-gradient(180deg, #0a66cc, #0066ff);
  border-radius: 2px;
}

.light-theme .panel-subtitle {
  font-size: 12px;
  color: rgba(0, 0, 0, 0.5);
  letter-spacing: 1px;
}

/* 左侧面板样式 */
.light-theme .chain-stats {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
  margin-bottom: 20px;
}

.light-theme .stat-card {
  padding: 15px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  gap: 12px;
  transition: all 0.3s ease;
}

.light-theme .stat-card.neon-card {
  background: rgba(10, 102, 204, 0.05);
  border: 1px solid rgba(10, 102, 204, 0.15);
}

.light-theme .stat-card.neon-card:hover {
  background: rgba(10, 102, 204, 0.1);
  transform: translateY(-2px);
  box-shadow: 0 5px 15px rgba(10, 102, 204, 0.1);
}

.light-theme .stat-icon {
  font-size: 24px;
  opacity: 0.8;
}

.light-theme .stat-content {
  flex: 1;
}

.light-theme .stat-value {
  font-size: 24px;
  font-weight: 700;
  color: #0a66cc;
  margin-bottom: 4px;
}

.light-theme .stat-label {
  font-size: 12px;
  color: rgba(0, 0, 0, 0.6);
  margin-bottom: 4px;
}

.light-theme .stat-trend {
  font-size: 11px;
}

.light-theme .trend-up {
  color: #00a86b;
}

.light-theme .trend-down {
  color: #ff4d4d;
}

.light-theme .trend-stable {
  color: #ff9900;
}

.light-theme .tx-feed {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.light-theme .feed-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
  flex-shrink: 0;
}

.light-theme .feed-header h4 {
  margin: 0;
  font-size: 14px;
  color: #333;
}

.light-theme .feed-filter {
  display: flex;
  gap: 8px;
}

.light-theme .feed-filter span {
  padding: 4px 8px;
  font-size: 11px;
  color: rgba(0, 0, 0, 0.5);
  cursor: pointer;
  border-radius: 4px;
  transition: all 0.3s ease;
}

.light-theme .feed-filter span.active {
  background: rgba(10, 102, 204, 0.15);
  color: #0a66cc;
}

.light-theme .feed-filter span:hover {
  color: #0a66cc;
}

.light-theme .feed-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 4px;
}

.light-theme .feed-empty {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12.5px;
  color: rgba(0, 0, 0, 0.45);
}

.light-theme .feed-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.light-theme .feed-item {
  padding: 9px 10px;
  border-radius: 8px;
  background: rgba(10, 102, 204, 0.05);
  border: 1px solid rgba(10, 102, 204, 0.12);
  cursor: pointer;
  transition: all 0.25s ease;
}

.light-theme .feed-item:hover {
  background: rgba(10, 102, 204, 0.1);
  border-color: rgba(10, 102, 204, 0.35);
  transform: translateX(2px);
}

.light-theme .feed-top {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 5px;
  font-size: 11.5px;
}

.light-theme .feed-chain {
  padding: 1px 7px;
  border-radius: 4px;
  font-size: 11px;
  color: #0a66cc;
  background: rgba(10, 102, 204, 0.12);
}

.light-theme .feed-chain.consortium {
  color: #009a66;
  background: rgba(0, 154, 102, 0.12);
}

.light-theme .feed-block {
  font-weight: 600;
  color: #0a66cc;
  font-family: ui-monospace, Menlo, Consolas, monospace;
}

.light-theme .feed-time {
  color: rgba(0, 0, 0, 0.5);
}

.light-theme .feed-status {
  margin-left: auto;
  padding: 1px 7px;
  border-radius: 999px;
  font-size: 11px;
}

.light-theme .feed-status.ok {
  color: #009a66;
  background: rgba(0, 154, 102, 0.12);
}

.light-theme .feed-status.fail {
  color: #ff4d4d;
  background: rgba(255, 77, 77, 0.12);
}

.light-theme .feed-status.unknown {
  color: #ff9900;
  background: rgba(255, 153, 0, 0.12);
}

.light-theme .feed-main {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 6px;
  font-size: 12px;
}

.light-theme .feed-method {
  font-weight: 600;
  color: #333;
  word-break: break-all;
}

.light-theme .feed-params {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.light-theme .feed-param {
  padding: 0 5px;
  border-radius: 3px;
  background: rgba(0, 0, 0, 0.05);
  color: rgba(0, 0, 0, 0.65);
  font-size: 11px;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.light-theme .feed-hash {
  margin-top: 4px;
  font-size: 10.5px;
  color: rgba(0, 0, 0, 0.4);
  font-family: ui-monospace, Menlo, Consolas, monospace;
  word-break: break-all;
}

/* 中间面板 - 区块链可视化 */
.light-theme .center-panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.light-theme .blockchain-visualization {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.light-theme .visualization-container {
  flex: 1;
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 0;
  overflow: visible;
}

/* 链标签 - 只调整私有链位置 */
.light-theme .chain-label {
  position: absolute;
  z-index: 10;
  font-size: 12px;
  font-weight: bold;
  pointer-events: none;
}

/* 私有链标签 - 向下移动 */
.light-theme .private-chain {
  top: 42%;
  left: 2%;
  transform: translateY(-50%);
}

/* 联盟链标签 - 保持位置不变 */
.light-theme .alliance-chain {
  top: 68%;
  left: 2%;
  transform: translateY(-50%);
}

.light-theme .chain-tag {
  padding: 5px 12px;
  border-radius: 14px;
  border: 1.5px solid;
  background: rgba(255, 255, 255, 0.95);
  box-shadow: 0 3px 8px rgba(0, 0, 0, 0.15);
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  backdrop-filter: blur(5px);
}

.light-theme .private-chain .chain-tag {
  border-color: #0a66cc;
  color: #0a66cc;
  background: rgba(10, 102, 204, 0.05);
}

.light-theme .alliance-chain .chain-tag {
  border-color: #00a86b;
  color: #00a86b;
  background: rgba(0, 168, 107, 0.05);
}

/* 两条主链连接线 - 调整以适应5个节点 */
.light-theme .chain-line {
  position: absolute;
  left: 15%; /* 增加左边距 */
  right: 15%; /* 增加右边距 */
  height: 2px;
  z-index: 1;
}

.light-theme .main-chain-line {
  top: 35%;
  transform: translateY(-50%);
  background: linear-gradient(90deg, 
    transparent,
    rgba(10, 102, 204, 0.4),
    rgba(10, 102, 204, 0.4),
    transparent
  );
}

.light-theme .secondary-chain-line {
  top: 65%;
  transform: translateY(-50%);
  background: linear-gradient(90deg, 
    transparent,
    rgba(0, 168, 107, 0.4),
    rgba(0, 168, 107, 0.4),
    transparent
  );
}

/* 链容器 - 调整以适应5个节点 */
.light-theme .chain-nodes {
  position: absolute;
  top: 0;
  left: 15%; /* 增加左边距 */
  width: 70%; /* 减少宽度以适应5个节点 */
  height: 100%;
  z-index: 2;
}

.light-theme .chain-1 {
  top: 35%;
  transform: translateY(-50%);
}

.light-theme .chain-2 {
  top: 65%;
  transform: translateY(-50%);
}

/* 调整节点样式以适应5个节点 */
.light-theme .block-node {
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  transition: all 0.5s ease;
  z-index: 2;
}

/* 调整节点大小以适应5个节点 */
.light-theme .node-core {
  width: 58px;
  height: 58px;
  background: radial-gradient(
    circle at 30% 30%,
    rgba(10, 102, 204, 0.2),
    rgba(255, 255, 255, 0.9)
  );
  border: 2px solid rgba(10, 102, 204, 0.4);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.3s ease;
  animation: nodeFloat 3s ease-in-out infinite;
  position: relative;
  box-shadow: 0 4px 12px rgba(10, 102, 204, 0.15);
}

.light-theme .node-core.secondary {
  border-color: rgba(0, 168, 107, 0.4);
  background: radial-gradient(
    circle at 30% 30%,
    rgba(0, 168, 107, 0.2),
    rgba(255, 255, 255, 0.9)
  );
  box-shadow: 0 4px 12px rgba(0, 168, 107, 0.15);
}

@keyframes nodeFloat {
  0%, 100% {
    transform: translateY(0) scale(1);
  }
  50% {
    transform: translateY(-8px) scale(1.04);
  }
}

.light-theme .node-core.active {
  border-color: #00a86b;
  box-shadow: 0 0 25px rgba(0, 168, 107, 0.3);
  transform: scale(1.08);
}

.light-theme .node-core:hover {
  border-color: #0a66cc;
  box-shadow: 0 0 30px rgba(10, 102, 204, 0.4);
  transform: scale(1.12);
}

.light-theme .node-core.secondary:hover {
  border-color: #00a86b;
  box-shadow: 0 0 30px rgba(0, 168, 107, 0.4);
  transform: scale(1.12);
}

.light-theme .node-pulse {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  border-radius: 50%;
  animation: pulse 2s ease-out infinite;
  z-index: -1;
}

.light-theme .node-core .node-pulse {
  background: rgba(10, 102, 204, 0.2);
}

.light-theme .node-core.secondary .node-pulse {
  background: rgba(0, 168, 107, 0.2);
}

.light-theme .node-content {
  text-align: center;
  z-index: 1;
}

/* 调整节点文字大小 */
.light-theme .node-number {
  font-size: 14px;
  font-weight: bold;
  color: #0a66cc;
  text-shadow: 0 0 5px rgba(10, 102, 204, 0.2);
}

.light-theme .node-core.secondary .node-number {
  color: #00a86b;
  text-shadow: 0 0 5px rgba(0, 168, 107, 0.2);
}

.light-theme .node-time {
  font-size: 9px;
  color: rgba(0, 0, 0, 0.6);
  margin-top: 2px;
}

/* 调整连接线长度以适应5个节点 */
.light-theme .node-connection {
  position: absolute;
  top: 50%;
  left: 100%;
  width: 55px; /* 减少连接线长度 */
  height: 2px;
  background: linear-gradient(90deg, 
    rgba(10, 102, 204, 0.4),
    rgba(10, 102, 204, 0.2)
  );
  transform: translateY(-50%);
}

.light-theme .node-connection.secondary {
  background: linear-gradient(90deg, 
    rgba(0, 168, 107, 0.4),
    rgba(0, 168, 107, 0.2)
  );
}

/* 链间连接线 - 调整以适应5个节点 */
.light-theme .inter-chain-connections {
  position: absolute;
  top: 35%;
  left: 15%;
  width: 70%;
  height: 30%;
  z-index: 1;
}

.light-theme .inter-chain-line {
  position: absolute;
  top: 0;
  width: 1px;
  background: linear-gradient(
    to bottom,
    rgba(10, 102, 204, 0.3),
    rgba(0, 168, 107, 0.3),
    rgba(10, 102, 204, 0.3)
  );
  animation: interChainPulse 3s infinite;
  opacity: 0.5;
}

@keyframes interChainPulse {
  0%, 100% {
    opacity: 0.3;
  }
  50% {
    opacity: 0.7;
  }
}

/* 区块详情 */
.light-theme .block-detail {
  background: rgba(255, 255, 255, 0.95);
  border: 1px solid rgba(10, 102, 204, 0.15);
  border-radius: 8px;
  padding: 15px;
  margin-top: 10px;
  flex-shrink: 0;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
}

.light-theme .detail-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 15px;
}

.light-theme .detail-header h4 {
  margin: 0;
  font-size: 14px;
  color: #333;
  display: flex;
  align-items: center;
  gap: 8px;
}

.light-theme .block-count {
  font-size: 12px;
  color: rgba(0, 0, 0, 0.5);
  font-weight: normal;
}

.light-theme .block-status {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: rgba(0, 0, 0, 0.7);
}

.light-theme .status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}

.light-theme .status-dot.valid {
  background-color: #00a86b;
  box-shadow: 0 0 8px rgba(0, 168, 107, 0.3);
}

.light-theme .detail-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10px;
  margin-bottom: 15px;
}

.light-theme .detail-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 8px;
  background: rgba(0, 0, 0, 0.03);
  border-radius: 6px;
  border: 1px solid rgba(0, 0, 0, 0.05);
}

.light-theme .detail-item label {
  font-size: 11px;
  color: rgba(0, 0, 0, 0.5);
}

.light-theme .detail-item span {
  font-size: 12px;
  color: rgba(0, 0, 0, 0.9);
  word-break: break-all;
}

.light-theme .value-highlight {
  color: #0a66cc !important;
  font-weight: 500;
}

.light-theme .value-code {
  font-family: 'Courier New', monospace;
  font-size: 11px !important;
  color: #ff9900 !important;
}

.light-theme .product-value {
  color: #0a66cc !important;
  font-weight: 500;
}

.light-theme .block-data {
  margin-top: 15px;
}

.light-theme .block-data label {
  display: block;
  font-size: 11px;
  color: rgba(0, 0, 0, 0.5);
  margin-bottom: 8px;
}

.light-theme .data-content {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
  max-height: 200px;
  overflow-y: auto;
  padding-right: 5px;
}

.light-theme .data-content::-webkit-scrollbar {
  width: 4px;
}

.light-theme .data-content::-webkit-scrollbar-track {
  background: rgba(10, 102, 204, 0.08);
  border-radius: 2px;
}

.light-theme .data-content::-webkit-scrollbar-thumb {
  background: rgba(10, 102, 204, 0.2);
  border-radius: 2px;
}

.light-theme .data-item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 6px;
  background: rgba(0, 0, 0, 0.02);
  border-radius: 4px;
  border: 1px solid rgba(0, 0, 0, 0.05);
}

.light-theme .data-key {
  font-size: 10px;
  color: rgba(0, 0, 0, 0.6);
  font-weight: 500;
}

.light-theme .data-value {
  font-size: 11px;
  color: rgba(0, 0, 0, 0.9);
  font-weight: 500;
}

/* 右侧面板样式 - 优化高度和滚动 */
.light-theme .right-panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.light-theme .trace-query {
  background: linear-gradient(135deg, 
    rgba(255, 255, 255, 0.95),
    rgba(240, 245, 255, 0.8)
  );
  border: 1px solid rgba(10, 102, 204, 0.15);
  border-radius: 12px;
  padding: 15px;
  margin-bottom: 15px;
  flex-shrink: 0;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
}

.light-theme .query-input-group {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.light-theme .input-prefix {
  display: flex;
  align-items: center;
  gap: 8px;
}

.light-theme .prefix-icon {
  font-size: 16px;
  color: #0a66cc;
  animation: searchPulse 2s infinite;
}

@keyframes searchPulse {
  0%, 100% {
    transform: scale(1);
  }
  50% {
    transform: scale(1.1);
  }
}

.light-theme .prefix-text {
  font-size: 13px;
  color: rgba(0, 0, 0, 0.7);
}

.light-theme .custom-input {
  display: flex;
  gap: 8px;
}

.light-theme .custom-input input {
  flex: 1;
  padding: 10px 12px;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(10, 102, 204, 0.2);
  border-radius: 8px;
  color: #333;
  font-size: 14px;
  transition: all 0.3s ease;
  box-shadow: 0 2px 5px rgba(0, 0, 0, 0.03);
}

.light-theme .custom-input input:focus {
  outline: none;
  border-color: #0a66cc;
  box-shadow: 0 0 10px rgba(10, 102, 204, 0.15);
}

.light-theme .custom-input input::placeholder {
  color: rgba(0, 0, 0, 0.5);
}

.light-theme .query-btn {
  padding: 10px 20px;
  background: linear-gradient(135deg, #0066ff, #0a66cc);
  border: none;
  border-radius: 6px;
  color: #fff;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.3s ease;
  white-space: nowrap;
  font-weight: 500;
  box-shadow: 0 2px 8px rgba(10, 102, 204, 0.2);
}

.light-theme .query-btn:hover {
  transform: translateY(-1px);
  box-shadow: 0 5px 15px rgba(10, 102, 204, 0.3);
}

.light-theme .query-examples {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  margin-top: 10px;
  flex-wrap: wrap;
}

.light-theme .example-label {
  color: rgba(0, 0, 0, 0.5);
  flex-shrink: 0;
}

.light-theme .example-item {
  color: #0a66cc;
  cursor: pointer;
  padding: 3px 8px;
  border-radius: 4px;
  background: rgba(10, 102, 204, 0.08);
  border: 1px solid transparent;
  transition: all 0.3s ease;
  flex-shrink: 0;
}

.light-theme .example-item:hover {
  background: rgba(10, 102, 204, 0.15);
  border-color: rgba(10, 102, 204, 0.2);
  transform: translateY(-1px);
}

/* 溯源结果容器 - 优化滚动 */
.light-theme .trace-result-container {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow-y: auto;
  padding-right: 5px;
}

.light-theme .trace-result-container::-webkit-scrollbar {
  width: 4px;
}

.light-theme .trace-result-container::-webkit-scrollbar-track {
  background: rgba(10, 102, 204, 0.08);
  border-radius: 2px;
}

.light-theme .trace-result-container::-webkit-scrollbar-thumb {
  background: rgba(10, 102, 204, 0.2);
  border-radius: 2px;
}

.light-theme .trace-result {
  background: rgba(255, 255, 255, 0.95);
  border: 1px solid rgba(10, 102, 204, 0.15);
  border-radius: 8px;
  padding: 15px;
  margin-bottom: 15px;
  flex-shrink: 0;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
}

.light-theme .result-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 15px;
  padding-bottom: 12px;
  border-bottom: 1px solid rgba(10, 102, 204, 0.1);
}

.light-theme .result-title h4 {
  margin: 0 0 6px 0;
  font-size: 14px;
  color: #333;
}

.light-theme .product-id-display {
  font-size: 16px;
  font-weight: 500;
  color: #0a66cc;
  text-shadow: 0 0 5px rgba(10, 102, 204, 0.1);
}

.light-theme .result-status {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 5px;
}

.light-theme .status-badge {
  padding: 4px 8px;
  font-size: 11px;
  border-radius: 12px;
  border: 1px solid;
}

.light-theme .status-badge.complete {
  background: rgba(0, 168, 107, 0.1);
  color: #00a86b;
  border-color: rgba(0, 168, 107, 0.2);
}

.light-theme .status-badge.warning {
  background: rgba(255, 153, 0, 0.1);
  color: #ff9900;
  border-color: rgba(255, 153, 0, 0.2);
}

.light-theme .status-badge.partial {
  background: rgba(10, 102, 204, 0.1);
  color: #0a66cc;
  border-color: rgba(10, 102, 204, 0.2);
}

.light-theme .status-badge.processing {
  background: rgba(102, 153, 255, 0.1);
  color: #6699ff;
  border-color: rgba(102, 153, 255, 0.2);
}

.light-theme .status-time {
  font-size: 11px;
  color: rgba(0, 0, 0, 0.5);
}

.light-theme .product-quick-info {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
  margin-bottom: 15px;
  padding: 10px;
  background: rgba(0, 0, 0, 0.02);
  border-radius: 6px;
  border: 1px solid rgba(0, 0, 0, 0.05);
}

.light-theme .quick-info-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 6px;
}

.light-theme .info-label {
  font-size: 11px;
  color: rgba(0, 0, 0, 0.5);
}

.light-theme .info-value {
  font-size: 13px;
  font-weight: 500;
}

.light-theme .info-value.success {
  color: #00a86b;
}

.light-theme .info-value.warning {
  color: #ff9900;
}

.light-theme .info-value.processing {
  color: #6699ff;
}

.light-theme .info-value.pending {
  color: #666666;
}

.light-theme .info-value.shipped {
  color: #9966ff;
}

.light-theme .info-value.excellent {
  color: #00a86b;
}

.light-theme .info-value.good {
  color: #6699ff;
}

.light-theme .info-value.poor {
  color: #ff4d4d;
}

.light-theme .info-value.pending {
  color: #666666;
}

/* 时间线容器 */
.light-theme .trace-timeline-wrapper {
  margin-top: 15px;
}

.light-theme .timeline-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
  padding: 8px 12px;
  background: rgba(0, 0, 0, 0.02);
  border-radius: 6px;
  border: 1px solid rgba(10, 102, 204, 0.1);
}

.light-theme .timeline-title {
  font-size: 13px;
  font-weight: 500;
  color: #333;
}

.light-theme .timeline-stats {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 3px;
  font-size: 11px;
  color: rgba(0, 0, 0, 0.6);
}

.light-theme .scroll-hint {
  font-size: 10px;
  color: rgba(10, 102, 204, 0.6);
}

/* 可滚动的时间线容器 */
.light-theme .timeline-container {
  position: relative;
  padding-left: 30px;
  max-height: 300px;
  overflow-y: auto;
  padding-right: 5px;
}

.light-theme .timeline-container::-webkit-scrollbar {
  width: 4px;
}

.light-theme .timeline-container::-webkit-scrollbar-track {
  background: rgba(10, 102, 204, 0.08);
  border-radius: 2px;
}

.light-theme .timeline-container::-webkit-scrollbar-thumb {
  background: rgba(10, 102, 204, 0.2);
  border-radius: 2px;
}

.light-theme .timeline-item {
  position: relative;
  margin-bottom: 18px;
}

.light-theme .timeline-marker {
  position: absolute;
  left: -30px;
  top: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 30px;
}

.light-theme .marker-icon {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: rgba(10, 102, 204, 0.1);
  border: 1px solid rgba(10, 102, 204, 0.2);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  z-index: 2;
}

.light-theme .marker-line {
  flex: 1;
  width: 2px;
  background: linear-gradient(
    to bottom,
    rgba(10, 102, 204, 0.3),
    rgba(10, 102, 204, 0.1)
  );
  margin-top: 4px;
}

.light-theme .timeline-content {
  background: rgba(0, 0, 0, 0.02);
  border: 1px solid rgba(10, 102, 204, 0.1);
  border-radius: 8px;
  padding: 10px 12px;
  transition: all 0.3s ease;
}

.light-theme .timeline-item:hover .timeline-content {
  border-color: rgba(10, 102, 204, 0.2);
  transform: translateX(3px);
  background: rgba(255, 255, 255, 0.8);
}

.light-theme .timeline-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 6px;
  padding: 0;
  background: transparent;
  border: none;
}

.light-theme .timeline-stage {
  font-size: 12px;
  font-weight: 500;
  color: #333;
}

.light-theme .timeline-time {
  font-size: 10px;
  color: rgba(0, 0, 0, 0.5);
}

.light-theme .timeline-desc {
  font-size: 11px;
  color: rgba(0, 0, 0, 0.7);
  line-height: 1.4;
  margin-bottom: 6px;
}

.light-theme .timeline-meta {
  display: flex;
  gap: 10px;
  font-size: 10px;
  color: rgba(0, 0, 0, 0.6);
}

.light-theme .meta-item {
  display: flex;
  align-items: center;
  gap: 3px;
}

.light-theme .meta-icon {
  font-size: 9px;
}

/* 最近查询 */
.light-theme .recent-queries {
  background: rgba(255, 255, 255, 0.95);
  border: 1px solid rgba(10, 102, 204, 0.15);
  border-radius: 8px;
  padding: 15px;
  margin-top: 10px;
  flex-shrink: 0;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
}

.light-theme .queries-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.light-theme .queries-header h4 {
  margin: 0;
  font-size: 13px;
  color: #333;
}

.light-theme .queries-controls {
  display: flex;
  align-items: center;
  gap: 10px;
}

.light-theme .queries-count {
  font-size: 11px;
  color: rgba(0, 0, 0, 0.6);
}

.light-theme .clear-btn {
  padding: 3px 8px;
  background: rgba(255, 77, 77, 0.1);
  border: 1px solid rgba(255, 77, 77, 0.2);
  border-radius: 4px;
  color: #ff4d4d;
  font-size: 10px;
  cursor: pointer;
  transition: all 0.3s ease;
}

.light-theme .clear-btn:hover {
  background: rgba(255, 77, 77, 0.15);
  transform: translateY(-1px);
}

.light-theme .queries-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 180px;
  overflow-y: auto;
  padding-right: 5px;
}

.light-theme .queries-list::-webkit-scrollbar {
  width: 3px;
}

.light-theme .queries-list::-webkit-scrollbar-track {
  background: rgba(10, 102, 204, 0.08);
  border-radius: 2px;
}

.light-theme .queries-list::-webkit-scrollbar-thumb {
  background: rgba(10, 102, 204, 0.2);
  border-radius: 2px;
}

.light-theme .query-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  background: rgba(0, 0, 0, 0.02);
  border-radius: 6px;
  border: 1px solid rgba(10, 102, 204, 0.1);
  cursor: pointer;
  transition: all 0.3s ease;
}

.light-theme .query-item:hover {
  background: rgba(10, 102, 204, 0.08);
  border-color: rgba(10, 102, 204, 0.2);
  transform: translateX(3px);
}

.light-theme .query-icon {
  font-size: 12px;
  color: #0a66cc;
  flex-shrink: 0;
}

.light-theme .query-info {
  flex: 1;
  min-width: 0;
}

.light-theme .query-id {
  font-size: 12px;
  color: #0a66cc;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-bottom: 2px;
}

.light-theme .query-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.light-theme .query-time {
  font-size: 10px;
  color: rgba(0, 0, 0, 0.6);
}

.light-theme .query-status {
  font-size: 9px;
  padding: 1px 5px;
  border-radius: 10px;
  background: rgba(0, 168, 107, 0.1);
  color: #00a86b;
  border: 1px solid rgba(0, 168, 107, 0.2);
}

/* 底部状态栏 */
.light-theme .dashboard-footer {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  background: rgba(255, 255, 255, 0.95);
  border-top: 1px solid rgba(10, 102, 204, 0.15);
  backdrop-filter: blur(10px);
  z-index: 20;
  padding: 8px 30px;
  box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.05);
}

.light-theme .footer-content {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.light-theme .system-status {
  display: flex;
  gap: 20px;
  flex-wrap: wrap;
}

.light-theme .status-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: rgba(0, 0, 0, 0.7);
}

.light-theme .status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}

.light-theme .status-dot.online {
  background-color: #00a86b;
  box-shadow: 0 0 8px rgba(0, 168, 107, 0.3);
}

.light-theme .status-dot.sync {
  background-color: #0a66cc;
  box-shadow: 0 0 8px rgba(10, 102, 204, 0.3);
  animation: pulse 1.5s infinite;
}

.light-theme .status-dot.nodes {
  background-color: #ff9900;
  box-shadow: 0 0 8px rgba(255, 153, 0, 0.3);
}

.light-theme .status-dot.transaction {
  background-color: #ff66cc;
  box-shadow: 0 0 8px rgba(255, 102, 204, 0.3);
}

.light-theme .status-item strong {
  color: #333;
  font-weight: 500;
}

.light-theme .data-info {
  display: flex;
  gap: 20px;
  flex-wrap: wrap;
}

.light-theme .info-item {
  font-size: 12px;
  color: rgba(0, 0, 0, 0.7);
}

.light-theme .info-item strong {
  color: #0a66cc;
  font-weight: 500;
  margin-left: 2px;
}

/* 消息提示 */
.light-theme .message-container {
  position: fixed;
  top: 100px;
  right: 30px;
  z-index: 1000;
}

.light-theme .message {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 20px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.98);
  border: 1px solid;
  backdrop-filter: blur(10px);
  animation: slideIn 0.3s ease;
  margin-bottom: 10px;
  min-width: 200px;
  max-width: 300px;
  box-shadow: 0 5px 15px rgba(0, 0, 0, 0.1);
}

.light-theme .message-icon {
  font-size: 14px;
  font-weight: bold;
  flex-shrink: 0;
}

.light-theme .message-text {
  flex: 1;
  font-size: 13px;
}

.light-theme .message.success {
  border-color: rgba(0, 168, 107, 0.4);
  color: #00a86b;
  box-shadow: 0 0 20px rgba(0, 168, 107, 0.15);
}

.light-theme .message.info {
  border-color: rgba(10, 102, 204, 0.4);
  color: #0a66cc;
  box-shadow: 0 0 20px rgba(10, 102, 204, 0.15);
}

.light-theme .message.warning {
  border-color: rgba(255, 153, 0, 0.4);
  color: #ff9900;
  box-shadow: 0 0 20px rgba(255, 153, 0, 0.15);
}

@keyframes slideIn {
  from {
    opacity: 0;
    transform: translateX(100%);
  }
  to {
    opacity: 1;
    transform: translateX(0);
  }
}

/* 响应式调整 */
@media (max-width: 1600px) {
  .light-theme .dashboard-content {
    grid-template-columns: 1fr 1.5fr 1fr;
    gap: 15px;
    padding: 0 20px 20px;
  }
  
  .light-theme .node-core {
    width: 52px;
    height: 52px;
  }
  
  .light-theme .node-number {
    font-size: 12px;
  }
  
  .light-theme .node-connection {
    width: 50px;
  }
  
  /* 响应式下调整链标签位置 */
  .light-theme .private-chain {
    left: 1%;
  }
  
  .light-theme .alliance-chain {
    left: 1%;
  }
}

@media (max-width: 1400px) {
  .light-theme .dashboard-content {
    grid-template-columns: 1fr 1fr;
    height: auto;
    min-height: calc(100vh - 150px);
  }
  
  .light-theme .center-panel {
    grid-column: span 2;
    order: 1;
    height: 500px;
  }
  
  .light-theme .left-panel, .light-theme .right-panel {
    order: 2;
  }
  
  /* 在小屏幕下进一步调整链标签位置 */
  .light-theme .private-chain {
    left: 3%;
    top: 40%;
  }
  
  .light-theme .alliance-chain {
    left: 3%;
    top: 66%;
  }
}

@media (max-width: 992px) {
  .light-theme .dashboard-content {
    grid-template-columns: 1fr;
    height: auto;
    overflow-y: auto;
  }
  
  .light-theme .center-panel, .light-theme .left-panel, .light-theme .right-panel {
    grid-column: span 1;
  }
  
  .light-theme .header-content {
    flex-direction: column;
    gap: 15px;
  }
  
  .light-theme .header-controls {
    width: 100%;
    justify-content: space-between;
  }
  
  .light-theme .footer-content {
    flex-direction: column;
    gap: 10px;
    align-items: flex-start;
  }
  
  .light-theme .system-status, .light-theme .data-info {
    justify-content: flex-start;
  }
  
  /* 在移动设备上调整链标签位置 */
  .light-theme .chain-label {
    font-size: 11px;
  }
  
  .light-theme .private-chain {
    left: 5%;
    top: 38%;
  }
  
  .light-theme .alliance-chain {
    left: 5%;
    top: 64%;
  }
}

/* 区块详情交易参数 */
.light-theme .tx-param {
  display: inline-block;
  margin-right: 10px;
}

/* ===== 链上产数大屏：整体可读字体放大覆盖（相同选择器、位置靠后生效） ===== */
.light-theme .panel-title { font-size: 22px; }
.light-theme .panel-subtitle { font-size: 14px; }
.light-theme .stat-icon { font-size: 30px; }
.light-theme .stat-value { font-size: 32px; }
.light-theme .stat-label { font-size: 15px; }
.light-theme .stat-trend { font-size: 13px; }
.light-theme .feed-header h4 { font-size: 17px; }
.light-theme .feed-filter span { font-size: 13px; }
.light-theme .feed-empty { font-size: 15px; }
.light-theme .feed-top { font-size: 14px; }
.light-theme .feed-chain { font-size: 13px; }
.light-theme .feed-status { font-size: 13px; }
.light-theme .feed-main { font-size: 14px; }
.light-theme .feed-method { font-size: 14px; }
.light-theme .feed-param { font-size: 13px; }
.light-theme .feed-hash { font-size: 12.5px; }
.light-theme .chain-label { font-size: 14px; }
.light-theme .chain-tag { font-size: 15px; }
.light-theme .node-number { font-size: 16px; }
.light-theme .node-time { font-size: 11px; }
.light-theme .detail-header h4 { font-size: 17px; }
.light-theme .block-count { font-size: 14px; }
.light-theme .block-status { font-size: 14px; }
.light-theme .detail-item label { font-size: 13px; }
.light-theme .detail-item span { font-size: 14px; }
.light-theme .value-code { font-size: 13px !important; }
.light-theme .block-data label { font-size: 13px; }
.light-theme .data-key { font-size: 12px; }
.light-theme .data-value { font-size: 13px; }
.light-theme .prefix-text { font-size: 15px; }
.light-theme .custom-input input { font-size: 15px; }
.light-theme .query-btn { font-size: 15px; }
.light-theme .query-examples { font-size: 13px; }
.light-theme .result-title h4 { font-size: 16px; }
.light-theme .product-id-display { font-size: 18px; }
.light-theme .status-badge { font-size: 13px; }
.light-theme .status-time { font-size: 12px; }
.light-theme .info-label { font-size: 13px; }
.light-theme .info-value { font-size: 15px; }
.light-theme .timeline-title { font-size: 15px; }
.light-theme .timeline-stats { font-size: 13px; }
.light-theme .scroll-hint { font-size: 12px; }
.light-theme .marker-icon { font-size: 13px; }
.light-theme .timeline-stage { font-size: 14px; }
.light-theme .timeline-time { font-size: 12px; }
.light-theme .timeline-desc { font-size: 13px; }
.light-theme .timeline-meta { font-size: 12px; }
.light-theme .queries-header h4 { font-size: 15px; }
.light-theme .queries-count { font-size: 13px; }
.light-theme .query-id { font-size: 14px; }
.light-theme .query-time { font-size: 12px; }
.light-theme .query-status { font-size: 11px; }
.light-theme .status-item { font-size: 13px; }
.light-theme .info-item { font-size: 13px; }
.light-theme .btn-label { font-size: 13px; }
.light-theme .time-label { font-size: 13px; }
</style>