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
          solc {{ rec.meta.solc }} · {{ rec.meta.detectors }} 个检测器 · 命中 {{ rec.meta.results }} 处
        </div>
        <div>
          <span v-if="hitCount" class="res hit">命中 {{ hitCount }} / {{ (rec.vulns || []).length }} 类</span>
          <span v-else class="res safe">4 类均未发现</span>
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

      <div v-if="rec.other && rec.other.length" class="other">
        <div class="other-head">
          <span class="other-title">其它风险提示</span>
          <span class="other-total">共 {{ rec.other.length }} 项 / {{ otherPoints }} 处</span>
          <span v-for="c in levelChips" :key="c.key" class="lv" :class="'lv-' + c.key">{{ c.name }} {{ c.n }}</span>
        </div>

        <div class="other-list">
          <div v-for="(o, i) in rec.other" :key="'o' + i" class="of">
            <div class="of-head">
              <span class="lv" :class="'lv-' + o.level">{{ o.levelName }}</span>
              <span class="of-cn">{{ o.cn }}</span>
              <span class="of-check">{{ o.check }}</span>
              <span v-if="o.count > 1" class="of-count">{{ o.count }} 处</span>
              <span v-if="o.confidence" class="of-conf">置信度 {{ confName(o.confidence) }}</span>
            </div>

            <div class="of-sum" @click="toggleOther(i)">
              <i :class="otherOpen[i] ? 'el-icon-arrow-down' : 'el-icon-arrow-right'"></i>
              <template v-if="otherCount(o)">{{ otherCount(o) }} 处代码（{{ otherLines(o) }}）</template>
              <template v-else>无代码定位</template>
              <template v-if="o.bullets && o.bullets.length">，已知缺陷 {{ o.bullets.length }} 项</template>
              ，点击展开原文与代码
            </div>
            <template v-if="otherOpen[i]">
            <!-- 新版：逐条还原 Slither 的每一处命中 -->
            <template v-if="o.entries && o.entries.length">
              <div v-for="(en, j) in o.entries" :key="'e' + j" class="of-entry">
                <div v-if="en.head" class="of-desc">{{ en.head }}</div>
                <div v-for="(it, k) in en.items" :key="'i' + k" class="of-line">
                  <span class="hit-line">
                    L{{ it.line }}<template v-if="it.end && it.end !== it.line">-{{ it.end }}</template>
                  </span>
                  <code class="hit-code">{{ it.code }}</code>
                </div>
              </div>
            </template>

            <!-- 兼容老记录 -->
            <template v-else>
              <span v-if="o.line" class="hit-line">L{{ o.line }}</span>
              <div v-if="o.code" class="hit-code">{{ o.code }}</div>
            </template>

            <div v-if="o.bullets && o.bullets.length" class="of-bugs">
              <span class="of-bugs-label">已知缺陷 {{ o.bullets.length }} 项</span>
              <span v-for="(b, m) in o.bullets" :key="'b' + m" class="bug">{{ b }}</span>
            </div>
            </template>

            <div v-if="o.advice" class="other-advice">建议：{{ o.advice }}</div>
            <a v-if="o.reference" class="of-ref" :href="o.reference" target="_blank" rel="noopener">
              Slither 官方说明 ↗
            </a>
          </div>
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
      hitsOpen: {},
      otherOpen: {}
    };
  },
  computed: {
    hitCount() {
      return (this.rec.vulns || []).filter(v => v.vulnerable).length;
    },
    /* 其它风险提示里的命中处数（同一 detector 可能多处） */
    otherPoints() {
      return (this.rec.other || []).reduce((s, o) => s + (o.count || 1), 0);
    },
    levelChips() {
      const names = { high: '高危', mid: '中危', low: '低危', info: '提示', opt: '优化' };
      const counts = {};
      (this.rec.other || []).forEach(o => {
        counts[o.level] = (counts[o.level] || 0) + 1;
      });
      return ['high', 'mid', 'low', 'info', 'opt']
        .filter(k => counts[k])
        .map(k => ({ key: k, name: names[k], n: counts[k] }));
    }
  },
  mounted() {
    this.load();
  },
  methods: {
    toggleOther(i) {
      this.$set(this.otherOpen, i, !this.otherOpen[i]);
    },
    otherLines(o) {
      const ls = [];
      const push = n => { if (n && ls.indexOf(n) < 0) ls.push(n); };
      if (o.entries) o.entries.forEach(en => (en.items || []).forEach(it => push(it.line)));
      if (o.line) push(o.line);
      return ls.map(n => 'L' + n).join('、');
    },
    otherCount(o) {
      let n = 0;
      if (o.entries) o.entries.forEach(en => { n += (en.items || []).length; });
      if (!n && o.line) n = 1;
      return n;
    },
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
    confName(c) {
      const m = { High: '高', Medium: '中', Low: '低' };
      return m[c] || c;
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
.of-sum { font-size: 12px; color: #8c96a8; cursor: pointer; line-height: 1.8; margin: 2px 0 4px; }
.of-sum i { margin-right: 4px; color: #5b6472; }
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

.other {
  margin-top: 20px;
  background: #fff;
  border-radius: 6px;
  padding: 14px 18px;
  box-shadow: 0 1px 3px rgba(20, 40, 80, 0.05);
}
.other-head { display: flex; align-items: center; flex-wrap: wrap; margin-bottom: 9px; }
.other-title { font-size: 14px; font-weight: 600; color: #25324a; }
.other-total { font-size: 12px; color: #8c96a8; margin: 0 8px 0 8px; }
.other-row { padding: 6px 0; border-bottom: 1px dashed #f0f2f6; }
.other-row:last-child { border-bottom: none; }
.other-cn { font-size: 12.5px; color: #3a4761; }
.other-cn em { font-style: normal; color: #8c96a8; font-size: 11.5px; }
.other-fn {
  margin-left: 6px;
  font-size: 11.5px;
  color: #8c96a8;
  font-family: Consolas, Monaco, monospace;
}
.other-advice { margin-top: 4px; font-size: 11.5px; color: #7a869a; }

/* 其它风险提示：逐条还原 Slither 的每一处命中 */
.of { padding: 10px 0; border-bottom: 1px dashed #f0f2f6; }
.of:last-child { border-bottom: none; }
.of-head { display: flex; align-items: center; flex-wrap: wrap; }
.of-cn { font-size: 13px; font-weight: 600; color: #25324a; margin-right: 8px; }
.of-check {
  font-size: 11px;
  color: #8c96a8;
  font-family: Consolas, Monaco, monospace;
  background: #f5f7fa;
  border: 1px solid #eef0f4;
  border-radius: 3px;
  padding: 1px 6px;
  margin-right: 8px;
}
.of-count {
  font-size: 11px;
  color: #d46b08;
  background: #fff7e6;
  border-radius: 3px;
  padding: 1px 6px;
  margin-right: 8px;
}
.of-conf { font-size: 11px; color: #98a2b6; }

.of-entry {
  margin-top: 8px;
  padding-left: 10px;
  border-left: 2px solid #eef0f4;
}
.of-desc {
  font-size: 12px;
  color: #5c6b8a;
  line-height: 1.7;
  word-break: break-word;
}
.of-line { margin-top: 4px; display: flex; align-items: flex-start; }
.of-line .hit-code { flex: 1; min-width: 0; margin-top: 0; }

.of-bugs { margin-top: 7px; display: flex; flex-wrap: wrap; align-items: center; }
.of-bugs-label { font-size: 11.5px; color: #8c96a8; margin-right: 10px; flex: 0 0 auto; }
.bug {
  display: inline-block;
  margin: 2px 5px 2px 0;
  padding: 1px 6px;
  font-size: 11px;
  color: #5c6b8a;
  background: #f5f7fa;
  border: 1px solid #e8ecf3;
  border-radius: 3px;
  font-family: Consolas, Monaco, monospace;
}
.of-ref {
  display: inline-block;
  margin-top: 6px;
  font-size: 11.5px;
  color: #1890ff;
  text-decoration: none;
}
.of-ref:hover { text-decoration: underline; }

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
