<template>
  <div class="vuln-page">
    <div class="page-head">
      <div class="head-left">
        <span class="head-bar"></span>
        <h2 class="head-title">漏洞分析</h2>
        <span class="head-divider"></span>
        <span class="head-count">记录总数 <em>{{ records.length }}</em></span>
      </div>
      <div class="head-right">
        <el-button
          size="mini"
          icon="el-icon-refresh"
          class="refresh-btn"
          :loading="loading"
          @click="load"
        >刷新</el-button>
      </div>
    </div>

    <div v-if="records.length" class="stats">
      <div class="stat-card sc-red">
        <div class="sc-title">高危</div>
        <div class="sc-num">{{ counts.red }}<span class="sc-unit">个合约</span></div>
      </div>

      <div class="stat-card sc-yellow">
        <div class="sc-title">警告</div>
        <div class="sc-num">{{ counts.yellow }}<span class="sc-unit">个合约</span></div>
      </div>

      <div class="stat-card sc-green">
        <div class="sc-title">安全</div>
        <div class="sc-num">{{ counts.green }}<span class="sc-unit">个合约</span></div>
      </div>

      <div class="stat-card sc-blue">
        <div class="sc-title">全部分析</div>
        <div class="sc-num">{{ records.length }}<span class="sc-unit">条记录</span></div>
      </div>
    </div>

    <div class="table-wrap">
      <el-table
        v-if="records.length"
        v-loading="loading"
        :data="records"
        class="vuln-table"
        :row-style="{ cursor: 'pointer' }"
        @row-click="openDetail"
      >
        <el-table-column label="合约" min-width="220">
          <template slot-scope="s">
            <div class="contract-cell">
              <div class="c-name">{{ s.row.name || '-' }}</div>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="at" label="分析时间" min-width="180">
          <template slot-scope="s">
            <span class="cell-num">{{ s.row.at || '-' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="结论" min-width="240">
          <template slot-scope="s">
            <div class="res-wrap">
              <span v-if="s.row.hitCount" class="res hit">
                <span
                  class="status-dot"
                  :class="s.row.maxLevel ? 'dot-' + s.row.maxLevel : 'dot-mid'"
                ></span>命中 {{ s.row.hitCount }} / {{ s.row.total }} 类
              </span>
              <span v-else class="res safe">
                <span class="status-dot dot-safe"></span>{{ s.row.total }} 类均未发现
              </span>
              <span
                v-if="s.row.maxLevel"
                class="lv"
                :class="'lv-' + s.row.maxLevel"
              >{{ s.row.maxLevelName }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="编译器" min-width="120">
          <template slot-scope="s">
            <span v-if="s.row.solc" class="solc-tag">{{ s.row.solc }}</span>
            <span v-else class="cell-muted">-</span>
          </template>
        </el-table-column>

        <el-table-column label="耗时" min-width="105">
          <template slot-scope="s">
            <span class="cell-num cell-dur">{{ s.row.seconds ? s.row.seconds + 's' : '-' }}</span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="125" align="right">
          <template slot-scope="s">
            <el-button
              type="text"
              size="mini"
              class="detail-btn"
              @click.stop="openDetail(s.row)"
            >查看详情<i class="el-icon-arrow-right detail-arrow"></i></el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-else class="empty">
        <div class="empty-box">
          <i class="el-icon-folder-opened"></i>
        </div>
        <p class="empty-title">暂无漏洞分析记录</p>
        <p class="empty-tip">请在「合约源码」页面执行「AI 漏洞分析」，检测完成后报告将自动归档至此</p>
        <el-button size="small" type="primary" class="empty-btn" @click="$router.push('/contract')">前往合约源码</el-button>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'VulnList',
  data() {
    return {
      loading: false,
      records: []
    };
  },
  computed: {
    counts() {
      const c = { red: 0, yellow: 0, green: 0 };
      this.records.forEach(r => {
        if (r.maxLevel === 'high') {
          c.red += 1;
        } else if (r.hitCount) {
          c.yellow += 1;
        } else {
          c.green += 1;
        }
      });
      return c;
    }
  },
  mounted() {
    this.load();
  },
  methods: {
    load() {
      this.loading = true;
      fetch('/ai/records')
        .then(r => r.json())
        .then(d => {
          this.records = (d && d.data) || [];
        })
        .catch(() => {
          this.records = [];
          this.$message.error('读取分析记录失败');
        })
        .finally(() => {
          this.loading = false;
        });
    },
    openDetail(row) {
      this.$router.push('/vuln/' + row.id);
    }
  }
};
</script>

<style scoped>
.vuln-page {
  min-height: calc(100vh - 128px);
  padding: 18px 24px 28px;
  box-sizing: border-box;
  background-color: #eef2f6;
  color: #0f172a;
  font-family: -apple-system, BlinkMacSystemFont, "PingFang SC", "Microsoft YaHei", "Segoe UI", sans-serif;
  -webkit-font-smoothing: antialiased;
}

/* ---------- 顶部标题区 ---------- */
.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
  padding: 2px 2px 4px;
}

.head-left {
  display: flex;
  align-items: center;
}

.head-bar {
  width: 4px;
  height: 23px;
  background: linear-gradient(180deg, #1b65a6 0%, #0f4c81 100%);
  border-radius: 2px;
  margin-right: 11px;
  flex-shrink: 0;
}

.head-title {
  margin: 0;
  font-size: 23px;
  font-weight: 600;
  color: #0f172a;
  letter-spacing: 0.01em;
  line-height: 1.2;
}

.head-divider {
  width: 1px;
  height: 16px;
  background-color: #cbd5e1;
  margin: 0 14px;
}

.head-count {
  font-size: 15px;
  color: #64748b;
  line-height: 1.4;
}

.head-count em {
  margin-left: 5px;
  font-style: normal;
  font-size: 15.5px;
  font-weight: 600;
  color: #0f4c81;
  font-variant-numeric: tabular-nums;
}

.page-head .refresh-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 32px;
  padding: 0 14px;
  background: #ffffff;
  border: 1px solid #d0d8e4;
  border-radius: 4px;
  color: #334155;
  font-size: 13px;
  font-weight: 500;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
  transition: all 0.15s ease;
}

.page-head .refresh-btn:hover,
.page-head .refresh-btn:focus {
  background: #f8fafc;
  border-color: #0f4c81;
  color: #0f4c81;
}

.page-head .refresh-btn:active {
  background: #edf3fa;
}

/* ---------- 一体式微圆角统计栏 ---------- */
.stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  margin-bottom: 12px;
  background: #ffffff;
  border: 1px solid #dce3ec;
  border-radius: 6px;
  overflow: hidden;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.035);
}

.stat-card {
  min-width: 0;
  padding: 15px 22px;
  border-right: 1px solid #edf1f6;
  transition: background-color 0.15s ease;
}

.stat-card:last-child {
  border-right: none;
}

.stat-card:hover {
  background-color: #fafbfd;
}

.sc-title {
  font-size: 15px;
  font-weight: 500;
  color: #475569;
  letter-spacing: 0.01em;
}

.sc-num {
  margin-top: 6px;
  font-size: 28px;
  font-weight: 600;
  line-height: 1.1;
  letter-spacing: -0.02em;
  color: #0f172a;
  font-variant-numeric: tabular-nums;
}

.sc-red .sc-num {
  color: #d93838;
}

.sc-yellow .sc-num {
  color: #d98218;
}

.sc-green .sc-num {
  color: #18a058;
}

.sc-blue .sc-num {
  color: #206bc4;
}

.sc-unit {
  margin-left: 6px;
  font-size: 12.5px;
  font-weight: 400;
  color: #94a3b8;
  letter-spacing: 0;
}

/* ---------- 数据表格 ---------- */
.table-wrap {
  background: #ffffff;
  border: 1px solid #dce3ec;
  border-radius: 6px;
  overflow: hidden;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.04);
}

.vuln-table {
  width: 100%;
  font-family: inherit;
}

.vuln-table >>> .el-table__header-wrapper th {
  background-color: #f4f7fb !important;
  color: #334155;
  font-size: 13.5px;
  font-weight: 600;
  letter-spacing: 0.025em;
  padding: 12px 0;
  border-bottom: 1px solid #dce3ec !important;
  border-right: none;
}

.vuln-table >>> .el-table__body td {
  padding: 15px 0;
  background-color: #ffffff;
  border-bottom: 1px solid #eef2f6 !important;
  transition: background-color 0.14s ease, box-shadow 0.14s ease;
}

.vuln-table >>> .cell {
  line-height: 1.5;
}

.vuln-table >>> .el-table__header-wrapper th:first-child .cell,
.vuln-table >>> .el-table__body td:first-child .cell {
  padding-left: 24px;
}

.vuln-table >>> .el-table__header-wrapper th:last-child .cell,
.vuln-table >>> .el-table__body td:last-child .cell {
  padding-right: 24px;
  white-space: nowrap;
  overflow: visible;
}

.vuln-table >>> .el-table__body tr:last-child td {
  border-bottom: none !important;
}

.vuln-table >>> .el-table__body tr:hover > td,
.vuln-table >>> .el-table__body tr.hover-row > td {
  background-color: #f6f9fd !important;
}

.vuln-table >>> .el-table__body tr:hover > td:first-child,
.vuln-table >>> .el-table__body tr.hover-row > td:first-child {
  box-shadow: inset 3px 0 0 #0f4c81;
}

.vuln-table >>> .el-table::before,
.vuln-table::before {
  display: none;
}

/* ---------- 单元格排版 ---------- */
.contract-cell {
  min-width: 0;
}

.c-name {
  font-size: 14.5px;
  color: #0f172a;
  font-weight: 600;
  line-height: 1.45;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.cell-num {
  font-size: 13.5px;
  color: #334155;
  font-variant-numeric: tabular-nums;
}

.cell-dur {
  color: #475569;
  font-variant-numeric: tabular-nums;
}

.cell-muted {
  color: #94a3b8;
}

.solc-tag {
  font-size: 13.5px;
  font-weight: 400;
  color: #475569;
  font-variant-numeric: tabular-nums;
}

/* ---------- 结论与钢蓝冷灰层级标签 ---------- */
.res-wrap {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.res {
  display: inline-flex;
  align-items: center;
  font-size: 13.5px;
  font-variant-numeric: tabular-nums;
}

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  margin-right: 9px;
  flex-shrink: 0;
}

.dot-high {
  background-color: #0f4c81;
}

.dot-mid {
  background-color: #64748b;
}

.dot-low {
  background-color: #94a3b8;
}

.dot-safe {
  background-color: #cbd5e1;
}

.res.hit {
  color: #0f172a;
  font-weight: 500;
}

.res.safe {
  color: #64748b;
  font-weight: 400;
}

.lv {
  display: inline-flex;
  align-items: center;
  padding: 2px 9px;
  border-radius: 4px;
  font-size: 12px;
  line-height: 18px;
  font-weight: 500;
  letter-spacing: 0.02em;
}

.lv-high {
  background: #eef4fb;
  color: #0f4c81;
  border: 1px solid #c6d9ee;
  font-weight: 600;
}

.lv-mid {
  background: #f4f6fa;
  color: #334155;
  border: 1px solid #dce3ec;
}

.lv-low {
  background: #ffffff;
  color: #64748b;
  border: 1px solid #e2e8f0;
}

/* ---------- 操作列 ---------- */
.detail-btn {
  display: inline-flex;
  align-items: center;
  padding: 5px 10px;
  border-radius: 4px;
  border: 1px solid transparent;
  color: #0f4c81;
  font-size: 13.5px;
  font-weight: 500;
  background: transparent;
  transition: all 0.14s ease;
}

.detail-arrow {
  margin-left: 3px;
  font-size: 12px;
  color: #64748b;
  transition: transform 0.14s ease, color 0.14s ease;
}

.vuln-table >>> .el-table__body tr:hover .detail-btn,
.vuln-table >>> .el-table__body tr.hover-row .detail-btn,
.detail-btn:hover {
  color: #0f4c81;
  background: #eaf1fa;
  border-color: #c5d7ec;
}

.vuln-table >>> .el-table__body tr:hover .detail-arrow,
.vuln-table >>> .el-table__body tr.hover-row .detail-arrow,
.detail-btn:hover .detail-arrow {
  color: #0f4c81;
  transform: translateX(2px);
}

/* ---------- 空状态 ---------- */
.empty {
  text-align: center;
  padding: 84px 20px;
}

.empty-box {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 50px;
  height: 50px;
  border-radius: 6px;
  background: #f8fafc;
  border: 1px solid #dce3ec;
}

.empty-box i {
  font-size: 22px;
  color: #64748b;
}

.empty-title {
  margin: 16px 0 6px;
  font-size: 14.5px;
  font-weight: 600;
  color: #0f172a;
}

.empty-tip {
  font-size: 12.5px;
  color: #64748b;
  margin: 0 auto 20px;
  max-width: 420px;
  line-height: 1.6;
}

.empty .empty-btn {
  background: #0f4c81;
  border-color: #0f4c81;
  border-radius: 4px;
  padding: 8px 18px;
  font-weight: 500;
}

.empty .empty-btn:hover,
.empty .empty-btn:focus {
  background: #0c3d68;
  border-color: #0c3d68;
}

/* ---------- 响应式适配 ---------- */
@media (max-width: 900px) {
  .vuln-page {
    padding: 14px 14px 24px;
  }

  .stats {
    grid-template-columns: repeat(2, 1fr);
  }

  .stat-card:nth-child(2) {
    border-right: none;
  }

  .stat-card:nth-child(1),
  .stat-card:nth-child(2) {
    border-bottom: 1px solid #edf1f6;
  }
}
</style>