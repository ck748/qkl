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
                <div class="line-dot" :class="chainAvailable('private') ? 'blue-dot' : 'red-dot'"></div>
                <div class="line-bar blue-bar"></div>
              </div>
              <div class="chain-content">
                <span class="chain-name">私有链</span>
                <span class="chain-desc">{{ chainSummary('private') }}</span>
              </div>
            </div>
            <div class="chain-item">
              <div class="chain-line">
                <div class="line-dot" :class="chainAvailable('consortium') ? 'blue-dot' : 'red-dot'"></div>
                <div class="line-bar blue-bar"></div>
              </div>
              <div class="chain-content">
                <span class="chain-name">联盟链</span>
                <span class="chain-desc">{{ chainSummary('consortium') }}</span>
              </div>
            </div>
          </div>
        </div>
        <el-button type="primary" :loading="syncing" @click="handleSync" icon="el-icon-refresh" class="sync-btn">
          {{ syncing ? '同步中...' : '跨链同步' }}
        </el-button>
      </div>

      <div class="info-block card">
        <div class="block-icon success">
          <i class="el-icon-position"></i>
        </div>
        <div class="block-content">
          <div class="block-title">路由</div>
          <div class="block-subtitle">已接入路由</div>
          <div class="block-value">{{ loaded ? syncData.routerInfo.routeCount + '条' : '--' }}</div>
        </div>
      </div>

      <div class="info-block card">
        <div class="block-icon warning">
          <i class="el-icon-box"></i>
        </div>
        <div class="block-content">
          <div class="block-title">资源</div>
          <div class="block-subtitle">已有资源</div>
          <div class="block-value">{{ loaded ? syncData.routerInfo.resourceCount + '个' : '--' }}</div>
        </div>
      </div>

      <div class="info-block card">
        <div class="block-icon danger">
          <i class="el-icon-refresh"></i>
        </div>
        <div class="block-content">
          <div class="block-title">事务支持</div>
          <div class="block-subtitle">支持事务形式</div>
          <div class="block-value">{{ loaded ? syncData.routerInfo.transactionTypes.length + '个' : '--' }}</div>
          <div class="transaction-list" v-if="loaded">
            <div class="transaction-item" v-for="t in syncData.routerInfo.transactionTypes" :key="t">{{ t }}</div>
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
            <td class="value">{{ loaded ? (sys.osName || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">操作系统架构:</td>
            <td class="value">{{ loaded ? (sys.osArch || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">操作系统版本:</td>
            <td class="value">{{ loaded ? (sys.osVersion || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">JVM名称:</td>
            <td class="value">{{ loaded ? (sys.jvmName || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">JVM成员:</td>
            <td class="value">{{ loaded ? (sys.jvmVendor || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">JVM版本:</td>
            <td class="value">{{ loaded ? (sys.jvmVersion || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">密码学组件名:</td>
            <td class="value">{{ loaded ? (sys.cryptoProviders || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">密码学组件版本:</td>
            <td class="value">{{ loaded ? (sys.cryptoVersions || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">已配置的隔离路径:</td>
            <td class="value path-value">{{ loaded ? (sys.isolationPaths || '-') : '' }}</td>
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
        <el-table :data="chainRows" style="width: 100%" stripe :empty-text="loaded ? '无数据' : '请先点击跨链同步'">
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
            <td class="value">{{ loaded ? (router.version || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">已加载的插件:</td>
            <td class="value hardware-value">{{ loaded ? (router.loadedStubs || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">RPC接入配置:</td>
            <td class="value">{{ loaded ? (router.rpcAddress || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">P2P接入配置:</td>
            <td class="value">{{ loaded ? (router.p2pAddress || '-') : '' }}</td>
          </tr>
          <tr>
            <td class="label">管理员账号:</td>
            <td class="value">{{ loaded ? (router.adminAccount || '-') : '' }}</td>
          </tr>
        </table>
      </div>
    </div>

    <!-- 链详情弹窗 -->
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

    <!-- 跨链同步进度弹窗 -->
    <el-dialog :visible.sync="syncModal" width="50%" :show-close="false"
      :close-on-click-modal="false" :close-on-press-escape="false" custom-class="sync-dialog" center>
      <div class="sync-modal">
        <div class="sync-anim">
          <span class="orbit"><i></i></span>
          <div class="chain-node src">私</div>
          <div class="chain-node dst">联</div>
        </div>
        <div class="sync-title">正在跨链同步数据</div>
        <div class="sync-step" :class="{ active: syncStep >= 0, done: syncStep > 0 }">
          <i :class="syncStep > 0 ? 'el-icon-circle-check' : 'el-icon-loading'"></i>
          连接链节点与 WeCross 路由器
        </div>
        <div class="sync-step" :class="{ active: syncStep >= 1, done: syncStep > 1 }">
          <i :class="syncStep > 1 ? 'el-icon-circle-check' : (syncStep === 1 ? 'el-icon-loading' : 'el-icon-time')"></i>
          读取私有链 / 联盟链区块数据
        </div>
        <div class="sync-step" :class="{ active: syncStep >= 2 }">
          <i :class="syncStep > 2 || loaded ? 'el-icon-circle-check' : (syncStep === 2 ? 'el-icon-loading' : 'el-icon-time')"></i>
          汇总系统信息与路由状态
        </div>
        <div class="sync-progress"><div class="sync-progress-bar" :style="{ width: syncPercent + '%' }"></div></div>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import axios from 'axios';

export default {
  name: 'BlockchainDashboard',
  data() {
    return {
      loaded: false,
      syncing: false,
      syncData: {},
      syncModal: false,
      syncStep: 0,
      syncPercent: 0,
      detailVisible: false,
      detailRow: null,
    }
  },
  computed: {
    sys() {
      return this.syncData.systemInfo || {};
    },
    router() {
      return this.syncData.routerInfo || {};
    },
    chainRows() {
      const rows = [];
      const chains = this.syncData.chains || {};
      ['private', 'consortium'].forEach(key => {
        const chain = chains[key];
        if (!chain) return;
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
  methods: {
    handleSync() {
      if (this.syncing) return;
      this.syncing = true;
      this.syncModal = true;
      this.syncStep = 0;
      this.syncPercent = 8;

      // 步骤动画：每 ~600ms 推进一步，进度条平滑增长
      this._stepTimer = setInterval(() => {
        if (this.syncStep < 2) this.syncStep++;
      }, 600);
      this._pctTimer = setInterval(() => {
        if (this.syncPercent < 92) this.syncPercent += 4;
      }, 80);

      // 后端同步（保证至少 2 秒展示）
      const start = Date.now();
      axios.post('/api/wecross/sync')
        .then(res => {
          const ok = res.data && res.data.code === 200;
          const finish = () => {
            if (ok) {
              this.syncData = res.data.data || {};
              this.loaded = true;
              this.syncStep = 3;
              this.syncPercent = 100;
            }
            clearInterval(this._stepTimer);
            clearInterval(this._pctTimer);
            setTimeout(() => {
              this.syncModal = false;
              this.syncing = false;
              if (ok) {
                this.$message.success('跨链同步完成');
              } else {
                this.$message.error((res.data && res.data.message) || '同步失败');
              }
            }, 350);
          };
          const remain = 2000 - (Date.now() - start);
          remain > 0 ? setTimeout(finish, remain) : finish();
        })
        .catch(() => {
          const finish = () => {
            clearInterval(this._stepTimer);
            clearInterval(this._pctTimer);
            this.syncModal = false;
            this.syncing = false;
            this.$message.error('同步请求失败：后端接口不可达');
          };
          const remain = 2000 - (Date.now() - start);
          remain > 0 ? setTimeout(finish, remain) : finish();
        });
    },
    chainAvailable(key) {
      const chain = (this.syncData.chains || {})[key];
      return chain && chain.available;
    },
    chainSummary(key) {
      const chain = (this.syncData.chains || {})[key];
      if (!chain || !chain.available) return '节点不可达';
      const groupCount = (chain.groups || []).length;
      return groupCount + ' 个群组 · ' + (chain.nodeCount || 0) + ' 个节点';
    },
    viewDetails(row) {
      this.detailRow = row;
      this.detailVisible = true;
    }
  },
  beforeDestroy() {
    if (this._stepTimer) clearInterval(this._stepTimer);
    if (this._pctTimer) clearInterval(this._pctTimer);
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

/* 同步按钮 */
.sync-btn {
  flex-shrink: 0;
  margin-left: 14px;
  align-self: center;
  min-width: 118px;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
  border-radius: 8px;
  box-shadow: 0 4px 12px rgba(64, 158, 255, 0.35);
}

/* 跨链同步弹窗 */
.sync-modal {
  text-align: center;
  padding: 10px 16px 6px;
}

.sync-anim {
  position: relative;
  height: 150px;
  margin: 0 auto 14px;
  width: 400px;
  max-width: 100%;
}

.sync-anim .chain-node {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 76px;
  height: 76px;
  border-radius: 50%;
  color: #fff;
  font-size: 30px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 16px rgba(0, 0, 0, 0.18);
}

.sync-anim .chain-node.src {
  left: 0;
  background: linear-gradient(135deg, #409eff, #2d8cf0);
}

.sync-anim .chain-node.dst {
  right: 0;
  background: linear-gradient(135deg, #67c23a, #5daf34);
}

.sync-anim .orbit {
  position: absolute;
  left: 50%;
  top: 50%;
  transform: translate(-50%, -50%);
  width: 190px;
  height: 190px;
}

.sync-anim .orbit i {
  position: absolute;
  top: 50%;
  left: 50%;
  width: 165px;
  height: 165px;
  margin: -82px 0 0 -82px;
  border: 2px dashed rgba(64, 158, 255, 0.35);
  border-radius: 50%;
  animation: sync-spin 3s linear infinite;
}

.sync-anim .orbit::before {
  content: '';
  position: absolute;
  top: 50%;
  left: 10px;
  width: 15px;
  height: 15px;
  margin-top: -7px;
  border-radius: 50%;
  background: #409eff;
  box-shadow: 0 0 12px rgba(64, 158, 255, 0.8);
  animation: sync-dash 1.4s ease-in-out infinite;
}

@keyframes sync-spin {
  to { transform: rotate(360deg); }
}

@keyframes sync-dash {
  0% { left: 12px; opacity: 0.3; }
  50% { opacity: 1; }
  100% { left: 168px; opacity: 0.3; }
}

.sync-title {
  font-size: 23px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 22px;
}

.sync-step {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 17px;
  color: #c0c4cc;
  text-align: left;
  padding: 12px 22px;
  margin: 0 auto 8px;
  max-width: 480px;
  border-radius: 10px;
  transition: all 0.3s;
}

.sync-step i {
  font-size: 20px;
}

.sync-step.active {
  color: #409eff;
  background: #ecf5ff;
}

.sync-step.done {
  color: #67c23a;
  background: transparent;
}

.sync-step.done i {
  color: #67c23a;
}

.sync-progress {
  margin: 22px auto 0;
  max-width: 480px;
  height: 10px;
  background: #ebeef5;
  border-radius: 5px;
  overflow: hidden;
}

.sync-progress-bar {
  height: 100%;
  background: linear-gradient(90deg, #409eff, #67c23a);
  border-radius: 5px;
  transition: width 0.2s ease;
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

/* 区块链容器样式 */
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

.red-dot {
  background-color: #f56c6c;
  box-shadow: 0 0 0 2px rgba(245, 108, 108, 0.3);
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

/* 事务支持项 */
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

/* 路由信息样式 */
.routing-info .info-table td {
  padding: 12px 20px;
}

.chain-error {
  color: #f56c6c;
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
</style>

<style>
/* 跨链同步弹窗垂直居中（el-dialog 渲染在组件外，需非 scoped） */
.sync-dialog {
  margin: 0 auto !important;
  top: 50% !important;
  transform: translateY(-50%);
}
</style>
