<template>
  <div class="blockchain-panel">
    <!-- 第一行：四个信息块 -->
    <div class="info-blocks">
      <div class="info-block card">
        <div class="block-icon primary">
          <i class="el-icon-link"></i>
        </div>
        <div class="block-content">
          <div class="block-title">区块链</div>
          <div class="chain-container">
            <div class="chain-item">
              <div class="chain-line">
                <div class="line-dot blue-dot"></div>
                <div class="line-bar blue-bar"></div>
              </div>
              <div class="chain-content">
                <span class="chain-name">私有链</span>
                <span class="chain-desc">{{ chainSummary('private') }}</span>
              </div>
            </div>
            <div class="chain-item">
              <div class="chain-line">
                <div class="line-dot blue-dot"></div>
                <div class="line-bar blue-bar"></div>
              </div>
              <div class="chain-content">
                <span class="chain-name">联盟链</span>
                <span class="chain-desc">{{ chainSummary('consortium') }}</span>
              </div>
            </div>
          </div>
        </div>
      </div>
      
      <div class="info-block card">
        <div class="block-icon success">
          <i class="el-icon-position"></i>
        </div>
        <div class="block-content">
          <div class="block-title">路由</div>
          <div class="block-subtitle">已接入路由</div>
          <div class="block-value">2条</div>
        </div>
      </div>
      
      <div class="info-block card">
        <div class="block-icon warning">
          <i class="el-icon-box"></i>
        </div>
        <div class="block-content">
          <div class="block-title">资源</div>
          <div class="block-subtitle">已有资源</div>
          <div class="block-value">8个</div>
        </div>
      </div>
      
      <div class="info-block card">
        <div class="block-icon danger">
          <i class="el-icon-refresh"></i>
        </div>
        <div class="block-content">
          <div class="block-title">事务支持</div>
          <div class="block-subtitle">支持事务形式</div>
          <div class="block-value">12个</div>
          <div class="transaction-list">
            <div class="transaction-item">两阶段事务</div>
            <div class="transaction-item">HPLC</div>
          </div>
        </div>
      </div>
    </div>

    <!-- 本地系统信息 -->
    <div class="system-info card">
      <div class="section-header">
        <div class="header-content">
          <i class="el-icon-monitor icon-title"></i>
          <span class="section-title">本地系统信息</span>
        </div>
      </div>
      <div class="info-content">
        <table class="info-table">
          <tr>
            <td class="label">操作系统名称:</td>
            <td class="value">Ubuntu 64位</td>
          </tr>
          <tr>
            <td class="label">操作系统架构:</td>
            <td class="value">x86_64</td>
          </tr>
          <tr>
            <td class="label">操作系统版本:</td>
            <td class="value">10.16</td>
          </tr>
          <tr>
            <td class="label">JVM名称:</td>
            <td class="value">OpenJDK 64-Bit Server VM</td>
          </tr>
          <tr>
            <td class="label">JVM成员:</td>
            <td class="value">AdoptOpenJDK</td>
          </tr>
          <tr>
            <td class="label">JVM版本:</td>
            <td class="value">11.0.8+10</td>
          </tr>
          <tr>
            <td class="label">密码学组件名:</td>
            <td class="value">SUN</td>
          </tr>
          <tr>
            <td class="label">密码学组件版本:</td>
            <td class="value">11.0</td>
          </tr>
          <tr>
            <td class="label">已配置的隔离路径:</td>
            <td class="value path-value">secp256k1,x25519,secp256r1,secp384r1,secp521r1,x448,fifnk2048,fifnk3072,ifdnk4096,fifnk6144,fifnk6182</td>
          </tr>
          <tr>
            <td class="label">密码学组件详细信息:</td>
            <td class="value">
              SUN (DSA keyParameter generation; DSA signing; SHA-1, MD5 digits);<br>
              SecureRandom X.509 certificates; PKCS12_UKS & KOS keystores; PKIX<br>
              CertPathValidator; PKIX CertPathBuilder; LDAP Collection CertStores;<br>
              JavaPolicy Policy; JavaLoginConfig Configuration)
            </td>
          </tr>
        </table>
      </div>
    </div>

    <!-- 区块链信息 -->
    <div class="blockchain-info card">
      <div class="section-header">
        <div class="header-content">
          <i class="el-icon-data-line icon-title"></i>
          <span class="section-title">区块链信息</span>
        </div>
      </div>
      <div class="info-content">
        <el-table :data="chainRows" style="width: 100%" stripe empty-text="正在读取链节点数据...">
          <el-table-column prop="chainLabel" label="链名称" width="120" />
          <el-table-column label="群组" width="100">
            <template #default="scope">
              <span>group{{ scope.row.groupId }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="chainType" label="链类型" width="170" />
          <el-table-column prop="peers" label="节点地址" width="180" />
          <el-table-column label="区块高度" width="130">
            <template #default="scope">
              <span v-if="scope.row.blockNumber !== null">{{ scope.row.blockNumber }}</span>
              <span v-else class="chain-error">读取失败</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="scope">
              <el-tag size="mini" :type="scope.row.available ? 'success' : 'danger'">
                {{ scope.row.available ? '正常' : '不可达' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="详情">
            <template #default="scope">
              <el-button type="text" @click="viewDetails(scope.row)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="loadError" class="chain-load-error">{{ loadError }}</div>
      </div>
    </div>

    <!-- 本地路由信息 -->
    <div class="routing-info card">
      <div class="section-header">
        <div class="header-content">
          <i class="el-icon-guide icon-title"></i>
          <span class="section-title">本地路由信息</span>
        </div>
      </div>
      <div class="info-content">
        <table class="info-table">
          <tr>
            <td class="label">跨链路由版本:</td>
            <td class="value">v1.1.0</td>
          </tr>
          <tr>
            <td class="label">已加载的硬件:</td>
            <td class="value hardware-value">BOOS2.0,GAL_BOOS2.0,Fabric1.4</td>
          </tr>
          <tr>
            <td class="label">RPC接入配置:</td>
            <td class="value">127.0.0.1:8250</td>
          </tr>
          <tr>
            <td class="label">P2P接入配置:</td>
            <td class="value">0.0.0.0:25500</td>
          </tr>
          <tr>
            <td class="label">管理员账号:</td>
            <td class="value">org1-admin</td>
          </tr>
        </table>
      </div>
    </div>
    <!-- 链详情 -->
    <el-dialog :visible.sync="detailVisible" title="链详情" width="520px">
      <table class="info-table" v-if="detailRow">
        <tr>
          <td class="label">链名称:</td>
          <td class="value">{{ detailRow.chainLabel }}</td>
        </tr>
        <tr>
          <td class="label">群组:</td>
          <td class="value">group{{ detailRow.groupId }}</td>
        </tr>
        <tr>
          <td class="label">链类型:</td>
          <td class="value">{{ detailRow.chainType }}</td>
        </tr>
        <tr>
          <td class="label">节点地址:</td>
          <td class="value">{{ detailRow.peers }}</td>
        </tr>
        <tr>
          <td class="label">区块高度:</td>
          <td class="value">{{ detailRow.blockNumber === null ? '读取失败' : detailRow.blockNumber }}</td>
        </tr>
        <tr>
          <td class="label">链节点数:</td>
          <td class="value">{{ detailRow.nodeCount }}</td>
        </tr>
        <tr>
          <td class="label">数据来源:</td>
          <td class="value">链节点实时查询（{{ detailRow.peers }}）</td>
        </tr>
      </table>
    </el-dialog>
  </div>
</template>

<script>
import axios from 'axios';

export default {
  name: 'BlockchainDashboard',
  data() {
    return {
      chainData: {
        private: null,
        consortium: null
      },
      loadError: '',
      detailVisible: false,
      detailRow: null,
      pollTimer: null
    }
  },
  computed: {
    // 表格行：每条链的每个群组一行，数值全部来自 /api/chain/groups
    chainRows() {
      const rows = [];
      ['private', 'consortium'].forEach(key => {
        const chain = this.chainData[key];
        if (!chain) {
          return;
        }
        (chain.groups || []).forEach(group => {
          rows.push({
            chainKey: key,
            chainLabel: chain.label,
            groupId: group.groupId,
            chainType: chain.version || '-',
            peers: chain.peers,
            nodeCount: chain.nodeCount,
            blockNumber: group.blockNumber,
            available: chain.available && group.blockNumber !== null,
            error: group.error || chain.error || ''
          });
        });
      });
      return rows;
    }
  },
  mounted() {
    this.loadChains();
    this.pollTimer = setInterval(() => {
      this.loadChains();
    }, 5000);
  },
  beforeDestroy() {
    if (this.pollTimer) {
      clearInterval(this.pollTimer);
    }
  },
  methods: {
    loadChains() {
      axios.get('/api/chain/groups')
        .then(response => {
          if (response.data && response.data.code === 200) {
            const data = response.data.data || {};
            this.chainData = {
              private: data.private || null,
              consortium: data.consortium || null
            };
            this.loadError = '';
          } else {
            this.loadError = (response.data && response.data.message) || '读取链信息失败';
          }
        })
        .catch(() => {
          this.loadError = '读取链信息失败：后端接口不可达';
        });
    },
    // 顶部卡片：真实群组数与节点数
    chainSummary(key) {
      const chain = this.chainData[key];
      if (!chain || !chain.available) {
        return '节点不可达';
      }
      const groupCount = (chain.groups || []).length;
      return groupCount + ' 个群组 · ' + chain.nodeCount + ' 个节点';
    },
    viewDetails(row) {
      this.detailRow = row;
      this.detailVisible = true;
    }
  }
}
</script>

<style scoped>
.blockchain-panel {
  padding: 20px;
  background-color: #f5f7fa;
  min-height: 100vh;
  font-family: 'Helvetica Neue', Arial, sans-serif;
}

/* 卡片样式 */
.card {
  background: white;
  border-radius: 8px;
  box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.1);
  transition: box-shadow 0.3s ease;
}

.card:hover {
  box-shadow: 0 4px 20px 0 rgba(0, 0, 0, 0.15);
}

/* 第一行：四个信息块 */
.info-blocks {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: 20px;
  margin-bottom: 20px;
}

.info-block {
  display: flex;
  padding: 20px;
  align-items: center;
}

.block-icon {
  width: 60px;
  height: 60px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 16px;
  flex-shrink: 0;
  box-shadow: 0 4px 8px rgba(0, 0, 0, 0.1);
  transition: transform 0.3s ease;
}

.block-icon:hover {
  transform: translateY(-3px);
}

.block-icon.primary {
  background: linear-gradient(135deg, #409eff, #2d8cf0);
}

.block-icon.success {
  background: linear-gradient(135deg, #67c23a, #5daf34);
}

.block-icon.warning {
  background: linear-gradient(135deg, #e6a23c, #d6942c);
}

.block-icon.danger {
  background: linear-gradient(135deg, #f56c6c, #e45757);
}

.block-icon i {
  font-size: 28px;
  color: white;
}

.block-content {
  flex: 1;
}

.block-title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 6px;
}

.block-subtitle {
  font-size: 13px;
  color: #909399;
  margin-bottom: 10px;
}

.block-value {
  font-size: 26px;
  font-weight: 700;
  color: #303133;
  margin-bottom: 6px;
}

/* 区块链容器样式 - 蓝色线条效果 */
.chain-container {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.chain-item {
  display: flex;
  position: relative;
  padding-left: 16px;
}

.chain-line {
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 16px;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.line-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
  position: absolute;
  top: 8px;
}

.blue-dot {
  background-color: #409eff;
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.3);
}

.line-bar {
  width: 2px;
  position: absolute;
  top: 20px;
  bottom: 0;
}

.blue-bar {
  background: linear-gradient(to bottom, #409eff, #66b1ff);
}

.chain-content {
  flex: 1;
  padding-left: 8px;
  display: flex;
  flex-direction: column;
}

.chain-name {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
  line-height: 1.4;
  margin-bottom: 4px;
}

.chain-desc {
  font-size: 13px;
  color: #606266;
  line-height: 1.4;
}

/* 事务支持项 - 保持原有样式 */
.transaction-list {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid #f0f0f0;
}

.transaction-item {
  font-size: 13px;
  color: #606266;
  line-height: 1.6;
  position: relative;
  padding-left: 16px;
}

.transaction-item::before {
  content: "•";
  position: absolute;
  left: 0;
  color: #409eff;
  font-size: 18px;
}

/* 通用信息区块样式 */
.system-info,
.blockchain-info,
.routing-info {
  margin-bottom: 20px;
}

.section-header {
  background: linear-gradient(to right, #ecf5ff, #f2f6fc);
  padding: 16px 20px;
  border-radius: 8px 8px 0 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid #ebeef5;
}

.header-content {
  display: flex;
  align-items: center;
}

.icon-title {
  font-size: 20px;
  margin-right: 10px;
  color: #409eff;
}

.section-title {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
}

.section-badge {
  background: linear-gradient(135deg, #409eff, #66b1ff);
  color: white;
  font-size: 14px;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: bold;
}

.info-content {
  padding: 0;
}

/* 信息表格样式 */
.info-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.info-table tr {
  border-bottom: 1px solid #f0f0f0;
}

.info-table tr:last-child {
  border-bottom: none;
}

.info-table td {
  padding: 14px 20px;
  vertical-align: top;
}

.info-table .label {
  width: 200px;
  background-color: #fafafa;
  color: #606266;
  font-weight: 500;
  border-right: 1px solid #f0f0f0;
}

.info-table .value {
  color: #303133;
  word-break: break-word;
  line-height: 1.6;
  padding-left: 20px;
}

.path-value, .hardware-value {
  font-family: 'Monaco', 'Consolas', monospace;
  font-size: 12px;
  background-color: #f5f7fa;
  padding: 8px 12px;
  border-radius: 4px;
  margin: 4px 0;
}

/* 区块链表格样式 */
.blockchain-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.blockchain-table thead {
  background-color: #fafafa;
}

.blockchain-table th {
  padding: 14px 20px;
  text-align: left;
  font-weight: 600;
  color: #303133;
  border-bottom: 1px solid #e8e8e8;
}

.blockchain-table td {
  padding: 14px 20px;
  border-bottom: 1px solid #f0f0f0;
  color: #303133;
}

.blockchain-table tbody tr:last-child td {
  border-bottom: none;
}

.blockchain-table tbody tr:hover {
  background-color: #f5f7fa;
}

.detail-link {
  color: #409eff;
  text-decoration: none;
  font-size: 13px;
  padding: 6px 12px;
  border-radius: 4px;
  transition: all 0.3s;
}

.detail-link:hover {
  background-color: #ecf5ff;
  text-decoration: none;
}

/* 路由信息样式调整 */
.routing-info .info-table td {
  padding: 12px 20px;
}

/* 响应式设计 */
@media (max-width: 1200px) {
  .info-blocks {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 768px) {
  .blockchain-panel {
    padding: 15px;
  }
  
  .info-blocks {
    grid-template-columns: 1fr;
  }
  
  .info-block {
    padding: 16px;
  }
  
  .block-icon {
    width: 50px;
    height: 50px;
  }
  
  .block-icon i {
    font-size: 24px;
  }
  
  .block-title {
    font-size: 16px;
  }
  
  .block-value {
    font-size: 22px;
  }
  
  /* 在移动端调整chain-name字体大小 */
  .chain-name {
    font-size: 15px;
  }
  
  .chain-desc {
    font-size: 12px;
  }
  
  .info-table .label {
    width: 150px;
  }
  
  .section-header {
    padding: 14px 16px;
  }
  
  .info-table td {
    padding: 12px 16px;
  }
}

@media (max-width: 480px) {
  .blockchain-panel {
    padding: 10px;
  }
  
  .info-table tr {
    display: block;
    padding: 10px 0;
  }
  
  .info-table .label {
    width: 100%;
    display: block;
    padding: 0 0 8px 16px;
    border-right: none;
    border-bottom: 1px solid #f0f0f0;
  }
  
  .info-table .value {
    display: block;
    padding: 8px 16px 0 16px;
  }
  
  .path-value, .hardware-value {
    padding: 6px 10px;
    font-size: 11px;
  }
  
  .section-header {
    flex-direction: column;
    align-items: flex-start;
    gap: 10px;
  }
  
  /* 在更小的屏幕上进一步调整chain-name字体大小 */
  .chain-name {
    font-size: 14px;
  }
  
  .chain-desc {
    font-size: 11px;
  }
}
.chain-error {
  color: #f56c6c;
}

.chain-load-error {
  margin-top: 10px;
  color: #f56c6c;
  font-size: 13px;
}

</style>