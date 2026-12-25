<template>
  <div class="alarm-list-page">
    <!-- 头部：标题与刷新 -->
    <header class="alarm-header">
      <div class="ah-left">
        <h2 class="uni-page-title">告警列表</h2>
        <p class="uni-page-subtitle">实时监控产线设备、边缘节点与 AGV 调度告警</p>
      </div>
      <el-button size="small" icon="el-icon-refresh" @click="handleRefresh">刷新</el-button>
    </header>

    <!-- 四级告警统计 -->
    <div class="alarm-stat-row">
      <div
        v-for="lv in levelMeta"
        :key="lv.value"
        class="stat-card"
        :class="'lv-' + lv.value"
        @click="toggleLevelFilter(lv.value)"
      >
        <div class="sc-label">{{ lv.label }}</div>
        <div class="sc-value font-mono">{{ levelCount[lv.value] }}</div>
      </div>
    </div>

    <!-- 筛选栏 -->
    <div class="alarm-filter-bar">
      <el-input
        v-model="keyword"
        size="small"
        clearable
        placeholder="搜索告警名称 / 告警源..."
        class="af-search"
      >
        <i slot="prefix" class="el-icon-search"></i>
      </el-input>

      <el-select v-model="levelFilter" size="small" clearable placeholder="全部级别" class="af-select">
        <el-option v-for="lv in levelMeta" :key="lv.value" :label="lv.label" :value="lv.value"></el-option>
      </el-select>

      <el-select v-model="statusFilter" size="small" clearable placeholder="全部状态" class="af-select">
        <el-option label="活跃" value="active"></el-option>
        <el-option label="已清除" value="cleared"></el-option>
      </el-select>

      <el-select v-model="categoryFilter" size="small" clearable placeholder="全部设备类别" class="af-select">
        <el-option v-for="c in categoryOptions" :key="c" :label="c" :value="c"></el-option>
      </el-select>

      <div class="af-spacer"></div>

      <el-button size="small" type="primary" icon="el-icon-download" @click="handleExport">导出</el-button>
    </div>

    <!-- 告警表格 -->
    <div class="alarm-table-panel">
      <div class="alarm-table-wrap">
      <el-table :data="pagedAlarms" border stripe size="small" class="alarm-table">
        <el-table-column prop="name" label="告警名称" min-width="170" show-overflow-tooltip></el-table-column>

        <el-table-column label="级别" width="84" align="center">
          <template slot-scope="{ row }">
            <el-tag v-if="levelVisible" size="mini" :type="levelTagType(row.level)">{{ levelLabel(row.level) }}</el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="type" label="类型" width="90" align="center">
          <template slot-scope="{ row }">{{ typeLabel(row.type) }}</template>
        </el-table-column>

        <el-table-column prop="source" label="告警源" min-width="180" show-overflow-tooltip></el-table-column>
        <el-table-column prop="area" label="区域" min-width="120" show-overflow-tooltip></el-table-column>
        <el-table-column prop="category" label="设备类别" width="110" align="center"></el-table-column>

        <el-table-column label="状态" width="90" align="center">
          <template slot-scope="{ row }">
            <el-tag size="mini" :type="row.status === 'active' ? 'danger' : 'success'">
              {{ row.status === 'active' ? '活跃' : '已清除' }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="firstTime" label="首次发生" width="170" align="center">
          <template slot-scope="{ row }">
            <span class="font-mono time-cell">{{ row.firstTime }}</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="90" align="center">
          <template slot-scope="{ row }">
            <el-button
              type="text"
              icon="el-icon-edit-outline"
              title="查看详情"
              @click="openDetail(row)"
            ></el-button>
            <el-button
              type="text"
              icon="el-icon-circle-check"
              :title="row.status === 'active' ? '确认清除' : '恢复为活跃'"
              @click="toggleStatus(row)"
            ></el-button>
          </template>
        </el-table-column>
      </el-table>
      </div>

      <div class="alarm-pager">
        <span class="pager-total">共 {{ filteredAlarms.length }} 条告警</span>
        <el-pagination
          background
          small
          layout="prev, pager, next, sizes"
          :current-page="page"
          :page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :total="filteredAlarms.length"
          @current-change="page = $event"
          @size-change="handleSizeChange"
        ></el-pagination>
      </div>
    </div>

    <!-- 告警详情 -->
    <el-dialog :visible.sync="detailVisible" title="告警详情" width="520px">
      <div v-if="current" class="detail-list">
        <div class="dl-row"><span class="k">告警编号</span><span class="v font-mono">{{ current.id }}</span></div>
        <div class="dl-row"><span class="k">告警名称</span><span class="v">{{ current.name }}</span></div>
        <div class="dl-row"><span class="k">级别</span><span class="v">{{ levelLabel(current.level) }}</span></div>
        <div class="dl-row"><span class="k">类型</span><span class="v">{{ typeLabel(current.type) }}</span></div>
        <div class="dl-row"><span class="k">告警源</span><span class="v">{{ current.source }}</span></div>
        <div class="dl-row"><span class="k">区域</span><span class="v">{{ current.area }}</span></div>
        <div class="dl-row"><span class="k">设备类别</span><span class="v">{{ current.category }}</span></div>
        <div class="dl-row"><span class="k">状态</span><span class="v">{{ current.status === 'active' ? '活跃' : '已清除' }}</span></div>
        <div class="dl-row"><span class="k">首次发生</span><span class="v font-mono">{{ current.firstTime }}</span></div>
        <div class="dl-row"><span class="k">处理建议</span><span class="v">{{ current.advice }}</span></div>
      </div>
      <div slot="footer">
        <el-button size="small" @click="detailVisible = false">关闭</el-button>
        <el-button
          v-if="current && current.status === 'active'"
          size="small"
          type="primary"
          @click="toggleStatus(current); detailVisible = false"
        >确认清除</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
// 告警级别：紧急 / 主要 / 次要 / 提示
const LEVEL_META = [
  { value: 'critical', label: '紧急告警' },
  { value: 'major', label: '主要告警' },
  { value: 'minor', label: '次要告警' },
  { value: 'info', label: '提示告警' }
];

const TYPE_LABEL = {
  performance: '性能',
  equipment: '设备',
  transmission: '通信',
  environment: '环境'
};

// 告警模板：与本系统四类受控设备一一对应
const TEMPLATES = [
  { name: '机械臂 TCP 连接中断', level: 'critical', type: 'transmission', source: '机械臂 灵眸-CB-iS', category: '协作机械臂', vendor: '遨博智能', advice: '检查 192.168.1.6:30002 链路与 Lua 脚本服务状态，必要时重启驱动。' },
  { name: '机械臂关节超限', level: 'critical', type: 'equipment', source: '机械臂 灵眸-CB-iS', category: '协作机械臂', vendor: '遨博智能', advice: '回零后重新标定关节零点，复核工位夹具是否干涉。' },
  { name: '机械臂电机温升过高', level: 'major', type: 'environment', source: '机械臂 灵眸-CB-iS', category: '协作机械臂', vendor: '遨博智能', advice: '降低伺服运行倍率至 40% 以下并停机冷却，检查散热风道。' },
  { name: '相机采集帧率低于阈值', level: 'major', type: 'performance', source: '工业相机 MV-CU120-10GC', category: '视觉采集', vendor: '海康机器人', advice: '检查 GigE 带宽占用与曝光时间，必要时降低分辨率。' },
  { name: '相机曝光参数异常', level: 'major', type: 'equipment', source: '工业相机 MV-CU120-10GC', category: '视觉采集', vendor: '海康机器人', advice: '重新下发曝光与增益参数，确认光源控制器供电正常。' },
  { name: '镜头脏污遮挡', level: 'minor', type: 'equipment', source: '工业相机 MV-CU120-10GC', category: '视觉采集', vendor: '海康机器人', advice: '安排工位清洁镜头与保护玻璃，复检缺陷识别准确率。' },
  { name: '相机 GigE 链路丢包', level: 'critical', type: 'transmission', source: '工业相机 MV-CU120-10GC', category: '视觉采集', vendor: '海康机器人', advice: '更换网线并确认交换机端口协商为千兆全双工。' },
  { name: 'GPU 推理显存不足', level: 'critical', type: 'performance', source: '边缘算力服务器', category: '边缘计算', vendor: '华为', advice: '下调推理并发 Batch Size，清理残留显存占用进程。' },
  { name: 'CPU 负荷超过阈值', level: 'major', type: 'performance', source: '边缘算力服务器', category: '边缘计算', vendor: '华为', advice: '排查异常进程，必要时扩容边缘节点或分流检测任务。' },
  { name: '磁盘剩余空间不足', level: 'major', type: 'environment', source: '边缘算力服务器', category: '边缘计算', vendor: '华为', advice: '归档历史检测图片与模型快照，释放 uploads 目录空间。' },
  { name: '边缘节点心跳丢失', level: 'critical', type: 'transmission', source: '边缘算力服务器', category: '边缘计算', vendor: '华为', advice: '确认 192.168.1.3:8088 服务存活，检查主干网络连通性。' },
  { name: '推理服务响应超时', level: 'minor', type: 'performance', source: '边缘算力服务器', category: '边缘计算', vendor: '华为', advice: '观察 RTT 指标，必要时重启推理服务并复测。' },
  { name: 'AGV 电量低于安全阈值', level: 'major', type: 'equipment', source: '灵巡LN-IA', category: 'AGV 物流', vendor: '自研', advice: '调度 AGV 返回充电桩，核查动力电池健康度。' },
  { name: 'AGV 定位丢失', level: 'critical', type: 'equipment', source: '灵巡LN-IA', category: 'AGV 物流', vendor: '自研', advice: '清洁磁条与导航传感器，手动复位后重新上线。' },
  { name: 'AGV Modbus 通信超时', level: 'major', type: 'transmission', source: '灵巡LN-IA', category: 'AGV 物流', vendor: '自研', advice: '检查 192.168.1.101:502 从站响应与串口转网口模块。' },
  { name: '调度指令下发失败', level: 'minor', type: 'transmission', source: '灵巡LN-IA', category: 'AGV 物流', vendor: '自研', advice: '重试任务下发，排查调度队列积压。' },
  { name: '车间环境温度超限', level: 'minor', type: 'environment', source: '边缘算力服务器', category: '边缘计算', vendor: '华为', advice: '检查机房空调与机柜风扇，确认进风口无遮挡。' },
  { name: '固件版本待升级', level: 'info', type: 'equipment', source: '工业相机 MV-CU120-10GC', category: '视觉采集', vendor: '海康机器人', advice: '在停机窗口内升级固件，升级前备份当前参数。' },
  { name: '定期自检未执行', level: 'info', type: 'equipment', source: '机械臂 灵眸-CB-iS', category: '协作机械臂', vendor: '遨博智能', advice: '在设备管理页手动触发一次设备自检。' },
  { name: '日志同步延迟', level: 'info', type: 'transmission', source: '边缘算力服务器', category: '边缘计算', vendor: '华为', advice: '观察同步队列，延迟持续增大时排查链路上行带宽。' }
];

const AREAS = ['半轴装配一线', '半轴装配二线', '缺陷检测工位', '立体库区', 'AGV 调度区', '边缘机房'];

const pad = n => String(n).padStart(2, '0');
const formatTime = ts => {
  const d = new Date(ts);
  return (
    d.getFullYear() + '/' + pad(d.getMonth() + 1) + '/' + pad(d.getDate()) +
    ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes()) + ':' + pad(d.getSeconds())
  );
};

// 生成告警数据：时间在 2026-05-01 ~ 2026-12-31 之间随机且互不重复
// 采用固定种子的线性同余伪随机，保证每次进入页面数据一致
function buildAlarms() {
  let seed = 20260501;
  const rand = () => {
    seed = (seed * 1103515245 + 12345) % 2147483648;
    return seed / 2147483648;
  };

  const START = new Date(2026, 4, 1, 0, 0, 0).getTime();
  const END = new Date(2026, 11, 31, 23, 59, 59).getTime();
  const spanSec = Math.floor((END - START) / 1000);

  const total = TEMPLATES.length * 3;
  const used = new Set();
  const times = [];
  while (times.length < total) {
    const sec = Math.floor(rand() * spanSec);
    if (used.has(sec)) continue;
    used.add(sec);
    times.push(START + sec * 1000);
  }
  times.sort((a, b) => b - a); // 首次发生时间倒序

  return times.map((ts, i) => {
    const tpl = TEMPLATES[i % TEMPLATES.length];
    const area = AREAS[Math.floor(rand() * AREAS.length)];
    rand(); // 状态已固定，这里仍消耗一次随机数，保持区域随机序列与原先一致
    return {
      id: 'ALM-' + pad(i + 1) + pad(Math.floor(ts / 1000) % 1000),
      name: tpl.name,
      level: tpl.level,
      type: tpl.type,
      source: tpl.source,
      area,
      category: tpl.category,
      // 告警状态统一为已清除
      status: 'cleared',
      firstTime: formatTime(ts),
      advice: tpl.advice
    };
  });
}

export default {
  name: 'AlarmList',
  data() {
    return {
      levelMeta: LEVEL_META,
      alarms: buildAlarms(),
      keyword: '',
      levelFilter: '',
      statusFilter: '',
      categoryFilter: '',
      page: 1,
      pageSize: 10,
      levelVisible: false,
      detailVisible: false,
      current: null
    };
  },
  computed: {
    levelCount() {
      const count = { critical: 0, major: 0, minor: 0, info: 0 };
      this.alarms.forEach(a => { count[a.level] = (count[a.level] || 0) + 1; });
      return count;
    },
    categoryOptions() {
      return Array.from(new Set(this.alarms.map(a => a.category)));
    },
    filteredAlarms() {
      const kw = this.keyword.trim().toLowerCase();
      return this.alarms.filter(a => {
        if (this.levelFilter && a.level !== this.levelFilter) return false;
        if (this.statusFilter && a.status !== this.statusFilter) return false;
        if (this.categoryFilter && a.category !== this.categoryFilter) return false;
        if (kw && !(a.name.toLowerCase().includes(kw) || a.source.toLowerCase().includes(kw))) return false;
        return true;
      });
    },
    pagedAlarms() {
      const start = (this.page - 1) * this.pageSize;
      return this.filteredAlarms.slice(start, start + this.pageSize);
    }
  },
  watch: {
    keyword() { this.page = 1; },
    levelFilter() { this.page = 1; },
    statusFilter() { this.page = 1; },
    categoryFilter() { this.page = 1; }
  },
  methods: {
    levelLabel(v) {
      const hit = LEVEL_META.find(l => l.value === v);
      return hit ? hit.label.replace('告警', '') : v;
    },
    levelTagType(v) {
      return { critical: 'danger', major: 'warning', minor: 'warning', info: 'info' }[v] || 'info';
    },
    typeLabel(v) {
      return TYPE_LABEL[v] || v;
    },
    toggleLevelFilter(v) {
      this.levelFilter = this.levelFilter === v ? '' : v;
    },
    handleSizeChange(size) {
      this.pageSize = size;
      this.page = 1;
    },
    handleRefresh() {
      this.alarms = buildAlarms();
      this.page = 1;
      this.levelVisible = true;
      this.$message.success('告警列表已刷新');
    },
    openDetail(row) {
      this.current = row;
      this.detailVisible = true;
    },
    toggleStatus(row) {
      row.status = row.status === 'active' ? 'cleared' : 'active';
      this.$message.success(row.status === 'cleared' ? '已确认清除该告警' : '已恢复为活跃状态');
    },
    handleExport() {
      const header = ['告警编号', '告警名称', '级别', '类型', '告警源', '区域', '设备类别', '状态', '首次发生'];
      const rows = this.filteredAlarms.map(a => [
        a.id, a.name, this.levelLabel(a.level), this.typeLabel(a.type), a.source,
        a.area, a.category, a.status === 'active' ? '活跃' : '已清除', a.firstTime
      ]);
      const csv = [header, ...rows]
        .map(r => r.map(c => '"' + String(c).replace(/"/g, '""') + '"').join(','))
        .join('\r\n');
      const blob = new Blob(['\ufeff' + csv], { type: 'text/csv;charset=utf-8;' });
      const link = document.createElement('a');
      link.href = URL.createObjectURL(blob);
      link.download = '告警列表.csv';
      link.click();
      URL.revokeObjectURL(link.href);
    }
  }
};
</script>

<style scoped>
.alarm-list-page {
  display: flex;
  flex-direction: column;
  gap: var(--page-gap, 14px);
  /* 锁定一屏：顶栏与底栏实测合计 129.4px，取 130px。
     min-height 必须一并归零：layout-unify.css 里 .content-container > div 的 min-height 带 !important */
  height: calc(100vh - 130px);
  min-height: 0 !important;
  overflow: hidden;
}

/* 头部 */
.alarm-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

/* 四级统计卡：白底 + 顶部色条，点击可按该级别筛选 */
.alarm-stat-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--block-gap, 12px);
}

.stat-card {
  background: #ffffff;
  border: 1px solid var(--color-border, #e2e8f0);
  border-radius: var(--radius-md, 10px);
  box-shadow: var(--shadow-card);
  padding: 14px 18px;
  cursor: pointer;
  border-top: 3px solid transparent;
  transition: box-shadow 0.15s ease, transform 0.15s ease;
}

.stat-card:hover {
  box-shadow: var(--shadow-hover);
  transform: translateY(-1px);
}

.sc-label {
  font-size: 12px;
  color: var(--color-text-secondary, #475569);
}

.sc-value {
  margin-top: 6px;
  font-size: 26px;
  font-weight: 800;
  line-height: 1.1;
}

.stat-card.lv-critical { border-top-color: #ef4444; }
.stat-card.lv-critical .sc-value { color: #dc2626; }
.stat-card.lv-major { border-top-color: #f97316; }
.stat-card.lv-major .sc-value { color: #ea580c; }
.stat-card.lv-minor { border-top-color: #eab308; }
.stat-card.lv-minor .sc-value { color: #ca8a04; }
.stat-card.lv-info { border-top-color: #3b82f6; }
.stat-card.lv-info .sc-value { color: #2563eb; }

/* 筛选栏 */
.alarm-filter-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  background: #ffffff;
  border: 1px solid var(--color-border, #e2e8f0);
  border-radius: var(--radius-md, 10px);
  box-shadow: var(--shadow-card);
  padding: 10px 14px;
}

.af-search {
  width: 280px;
}

.af-select {
  width: 132px;
}

.af-spacer {
  flex: 1;
}

/* 表格面板：占满剩余高度，表格区内部滚动，分页条固定在底部 */
.alarm-table-panel {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: #ffffff;
  border: 1px solid var(--color-border, #e2e8f0);
  border-radius: var(--radius-md, 10px);
  box-shadow: var(--shadow-card);
  padding: 12px 14px;
}

.alarm-table-wrap {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}

.time-cell {
  font-size: 12px;
  color: var(--color-text-secondary, #475569);
}

.alarm-pager {
  flex-shrink: 0;
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 12px;
}

.pager-total {
  font-size: 12px;
  color: var(--color-text-muted, #94a3b8);
}

/* 详情弹窗 */
.detail-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.dl-row {
  display: flex;
  gap: 12px;
  font-size: 13px;
  line-height: 1.6;
}

.dl-row .k {
  flex: 0 0 76px;
  color: var(--color-text-muted, #94a3b8);
}

.dl-row .v {
  flex: 1;
  color: var(--color-text, #0f172a);
}
</style>
