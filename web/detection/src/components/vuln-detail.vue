<template>
  <div class="detail-page">
    <div class="detail-head">
      <div class="back" @click="goBack">
        <i class="el-icon-back"></i>
        <span>返回</span>
      </div>
      <div class="title-wrap">
        <div class="title">{{ rec.name || '漏洞分析详情' }}</div>
        <div class="sub">
          <span v-if="rec.address" class="mono">{{ rec.address }}</span>
          <span v-if="rec.at"> · {{ rec.at }}</span>
          <span v-if="rec.solc"> · solc {{ rec.solc }}</span>
          <span v-if="rec.seconds"> · 耗时 {{ rec.seconds }}s</span>
        </div>
      </div>
      <div class="head-right">
        <div v-if="rec.meta" class="meta-line">
          solc {{ rec.meta.solc }} · {{ rec.meta.detectors }} 个检测器
        </div>
        <div>
          <span v-if="hitCount" class="res hit">命中 {{ hitCount }} / {{ (rec.vulns || []).length }} 类</span>
          <span v-else class="res safe">{{ (rec.vulns || []).length }} 类均未发现</span>
        </div>
      </div>
    </div>

    <div v-if="loading" class="state"><i class="el-icon-loading"></i> 加载中…</div>
    <div v-else-if="err" class="state">{{ err }}</div>

    <div v-else class="detail-body">
      <div class="cards">
        <div
          v-for="v in rec.vulns"
          :key="v.key"
          class="card"
          :class="v.vulnerable ? 'card-hit' : 'card-safe'"
        >
          <div class="card-head">
            <span class="card-name">{{ v.name }}</span>
            <span v-if="v.vulnerable" class="tag hit">存在风险</span>
            <span v-else class="tag safe">未发现</span>
            <span v-if="v.vulnerable && v.levelName" class="lv" :class="'lv-' + v.level">{{ v.levelName }}</span>
            <span v-if="v.source" class="tag src">{{ v.source === 'rule' ? '静态分析判定' : '模型判定' }}</span>
          </div>

          <div v-if="v.hits && v.hits.length" class="hits">
            <div class="hits-sum" @click="toggleHits(v.key)">
              <i :class="hitsOpen[v.key] ? 'el-icon-arrow-down' : 'el-icon-arrow-right'"></i>
              命中 {{ v.hits.length }} 处（{{ hitLines(v) }}），均为「{{ hitNames(v) }}」，点击展开代码
            </div>
            <template v-if="hitsOpen[v.key]">
              <div v-for="(h, i) in v.hits" :key="'h' + i" class="hit-row">
                <span class="hit-line">L{{ h.line }}</span>
                <span class="hit-name">{{ h.name }}</span>
                <code class="hit-code">{{ h.code }}</code>
              </div>
            </template>
          </div>
          <div v-else class="no-hit">未发现相关写法</div>

          <div v-if="v.zh || v.explanation" class="expl">{{ v.zh || v.explanation }}</div>

        </div>
      </div>

      <!-- Slither 终端原始输出 -->
      <div v-if="rec.report" class="raw">
        <div class="raw-head" @click="showRaw = !showRaw">
          <i :class="showRaw ? 'el-icon-arrow-down' : 'el-icon-arrow-right'"></i>
          <span class="raw-title">Slither 原始输出</span>
          <span class="raw-sub">终端里的完整文本，逐字保留</span>
          <span class="raw-toggle">{{ showRaw ? '收起' : '展开' }}</span>
        </div>
        <pre v-if="showRaw" class="raw-body">{{ rec.report }}</pre>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'VulnDetail',
  data() {
    return {
      loading: true,
      err: '',
      rec: {},
      showRaw: false,
      hitsOpen: {}
    };
  },
  computed: {
    hitCount() {
      return (this.rec.vulns || []).filter(v => v.vulnerable).length;
    }
  },
  mounted() {
    this.load();
  },
  methods: {
    toggleHits(key) {
      this.$set(this.hitsOpen, key, !this.hitsOpen[key]);
    },
    hitLines(v) {
      return (v.hits || []).map(h => 'L' + h.line).join('、');
    },
    hitNames(v) {
      const ns = [];
      (v.hits || []).forEach(h => { if (h.name && ns.indexOf(h.name) < 0) ns.push(h.name); });
      return ns.join('、');
    },
    load() {
      const id = this.$route.params.id;
      this.loading = true;
      fetch('/ai/records/' + id)
        .then(r => r.json())
        .then(d => {
          if (d && d.code === 200 && d.data) {
            this.rec = d.data;
            this.err = '';
          } else {
            this.err = (d && d.message) || '记录不存在';
          }
        })
        .catch(() => {
          this.err = '读取分析记录失败';
        })
        .finally(() => {
          this.loading = false;
        });
    },
    goBack() {
      this.$router.push('/vuln');
    }
  }
};
</script>

<style scoped>
.detail-page {
  padding: 20px;
  min-height: calc(100vh - 128px);
  box-sizing: border-box;
  background-color: #f5f7fa;
}

.detail-head {
  display: flex;
  align-items: center;
  background: #fff;
  border-radius: 6px;
  padding: 14px 20px;
  margin-bottom: 16px;
  box-shadow: 0 1px 3px rgba(20, 40, 80, 0.06);
}
.back {
  display: flex;
  align-items: center;
  cursor: pointer;
  color: #1890ff;
  font-size: 13px;
  padding: 4px 10px 4px 4px;
  border-radius: 4px;
  margin-right: 14px;
  transition: background 0.2s;
}
.back:hover { background: #eef4ff; }
.back i { font-size: 17px; margin-right: 4px; }
.title-wrap { flex: 1; }
.title { font-size: 16px; font-weight: 600; color: #1f2d3d; }
.sub { font-size: 12px; color: #8c96a8; margin-top: 3px; }
.mono { font-family: Consolas, Monaco, monospace; }
.head-right { font-size: 13px; text-align: right; }
.meta-line { font-size: 11.5px; color: #8c96a8; margin-bottom: 3px; }
.res.hit { color: #cf1322; font-weight: 600; }
.res.safe { color: #389e0d; font-weight: 600; }

.state { text-align: center; padding: 80px 0; color: #8c96a8; font-size: 13px; }

.cards {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14px;
}
.card {
  background: #fff;
  border: 1px solid #e8ecf3;
  border-radius: 6px;
  padding: 14px 16px;
  box-shadow: 0 1px 3px rgba(20, 40, 80, 0.05);
}
.card-hit { border-color: #ffccc7; background: #fffdfd; }
.card-safe { border-color: #d9f2e0; background: #fbfefc; }

.card-head { display: flex; align-items: center; flex-wrap: wrap; }
.card-name { font-size: 14px; font-weight: 600; color: #25324a; margin-right: 10px; }
.tag {
  font-size: 11px;
  padding: 1px 7px;
  border-radius: 3px;
  line-height: 18px;
  margin-right: 6px;
}
.tag.hit { background: #fff1f0; color: #cf1322; }
.tag.safe { background: #f0f9f2; color: #389e0d; }
.tag.src { background: #eef4ff; color: #1d39c4; }

.lv {
  display: inline-block;
  padding: 1px 7px;
  margin-right: 6px;
  border-radius: 3px;
  font-size: 11px;
  line-height: 18px;
  font-weight: 600;
}
.lv.small { font-size: 10.5px; }
.lv-high { background: #fff1f0; color: #cf1322; border: 1px solid #ffa39e; }
.lv-mid { background: #fff7e6; color: #d46b08; border: 1px solid #ffd591; }
.lv-low { background: #e6f4ff; color: #0958d9; border: 1px solid #91caff; }
.lv-info { background: #f2f4f8; color: #5c6b8a; border: 1px solid #dfe4ee; }
.lv-opt { background: #f6ffed; color: #389e0d; border: 1px solid #b7eb8f; }

.hits { margin-top: 10px; border-left: 2px solid #ffccc7; padding-left: 8px; }
.hits-sum { font-size: 12px; color: #8c96a8; cursor: pointer; line-height: 1.8; }
.hits-sum i { margin-right: 4px; color: #5b6472; }
.hit-row { font-size: 12px; line-height: 1.7; margin-bottom: 3px; word-break: break-all; }
.hit-line {
  display: inline-block;
  min-width: 34px;
  margin-right: 6px;
  color: #cf1322;
  font-weight: 600;
  font-family: Consolas, Monaco, monospace;
}
.hit-name { color: #8c96a8; margin-right: 6px; }
.hit-code {
  display: block;
  margin-top: 2px;
  padding: 4px 6px;
  background: #fafbfc;
  border: 1px solid #eef0f4;
  border-radius: 3px;
  color: #3a4761;
  font-family: Consolas, Monaco, monospace;
  font-size: 11.5px;
  white-space: pre-wrap;
  word-break: break-all;
}
.no-hit { margin-top: 8px; font-size: 12px; color: #8c96a8; }
.expl {
  margin-top: 10px;
  font-size: 12.5px;
  line-height: 1.85;
  color: #25324a;
  white-space: pre-wrap;
  word-break: break-word;
}

/* Slither 原始输出 */
.raw {
  margin-top: 16px;
  background: #fff;
  border-radius: 6px;
  box-shadow: 0 1px 3px rgba(20, 40, 80, 0.05);
  overflow: hidden;
}
.raw-head {
  display: flex;
  align-items: center;
  cursor: pointer;
  padding: 12px 18px;
  user-select: none;
}
.raw-head:hover { background: #fafbfd; }
.raw-head i { color: #8c96a8; margin-right: 7px; font-size: 13px; }
.raw-title { font-size: 13.5px; font-weight: 600; color: #25324a; }
.raw-sub { font-size: 11.5px; color: #98a2b6; margin-left: 10px; }
.raw-toggle { margin-left: auto; font-size: 11.5px; color: #1890ff; }
.raw-body {
  margin: 0;
  padding: 14px 18px 18px;
  border-top: 1px solid #eef0f4;
  background: #fafbfc;
  color: #3a4761;
  font-family: Consolas, Monaco, monospace;
  font-size: 11.5px;
  line-height: 1.75;
  white-space: pre-wrap;
  word-break: break-word;
  max-height: 520px;
  overflow: auto;
}

</style>
