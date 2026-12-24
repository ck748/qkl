<template>
  <div class="agent-square">
    <!-- ============ 顶栏 ============ -->
    <header class="as-header">
      <div class="brand">
        <div class="logo"></div>
        <div>
          <h1>智能体广场 · 可信缺陷事件协同闭环</h1>
          <small>MULTI-AGENT ORCHESTRATION · AXLE DEFECT EVENT</small>
        </div>
      </div>

      <div class="progWrap">
        <span class="lab">场景进度</span>
        <div>
          <div class="segs">
            <i v-for="(s, i) in segLabels" :key="'seg' + i" class="seg" :class="segClass(i)"></i>
          </div>
          <div class="segLabels">
            <span v-for="(s, i) in segLabels" :key="'lab' + i">{{ s }}</span>
          </div>
        </div>
        <span class="progNum">{{ progressPercent }}%</span>
      </div>

      <div class="right_tools">
        <div class="legend">
          <span class="lg" data-r="A"><b>A</b>业务</span>
          <span class="lg" data-r="B"><b>B</b>链</span>
          <span class="lg" data-r="C"><b>C</b>安全</span>
          <span class="lg" data-r="D"><b>D</b>集成</span>
        </div>
        <button class="btn primary" :disabled="demo" @click="doDemo">{{ demo ? '● 演示中…' : '▶ 演示模式' }}</button>
        <button class="btn go" @click="startFlow">启动协同分析</button>
        <button class="btn" @click="reset(false)">重置</button>
      </div>
    </header>

    <!-- ============ 三栏主体 ============ -->
    <div class="as-main">
      <!-- 左栏：工程助手区 -->
      <section class="col">
        <div class="colhead">
          <span class="t"><i></i>工程助手区</span>
          <span class="hint">{{ leftCount }} agents</span>
        </div>
        <div class="scroll">
          <div class="group" v-for="g in leftGroups" :key="g.key">
            <div class="gtag">{{ g.label }}<b>{{ g.no }}</b></div>
            <div
              class="card"
              v-for="a in g.list"
              :key="a.id"
              :class="{ hot: hotId === a.id, soon: a.soon }"
              :title="a.name + '｜' + a.duty"
              @click="openDetail(a.link || a.id)"
            >
              <div class="crow">
                <span :class="codeClass(a)">{{ a.id }}</span>
                <span class="cname">{{ a.name }}</span>
                <span class="stat" :class="statClass(status[a.id])">{{ statText(status[a.id]) }}</span>
              </div>
              <div class="duty">{{ a.duty }}</div>
              <div class="evrow">
                <span class="tag">{{ a.owner.split(' / ')[0] }}</span>
                <span class="tag gate" v-if="a.gate">人工闸门</span>
                <span class="evc">◈ {{ evidenceList(a)[0] }}</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- 中栏：生产业务区 -->
      <section class="col">
        <div class="colhead">
          <span class="t"><i></i>生产业务区</span>
          <span class="hint">B1 → B2 → B3 → B4</span>
        </div>
        <div class="scroll">
          <div class="biztop">
            <div class="lt">协同链路 <span class="chipmini">{{ ctx.event_id }}</span></div>
            <span class="chipmini" :class="chainLive ? 'live' : (ctxLive ? 'part' : 'demo')">{{ chainLive ? '链上实时' : (ctxLive ? '部分实时' : '演示数据') }}</span>
          </div>
          <template v-for="(a, i) in bizAgents">
            <div
              :key="a.id"
              class="bcard"
              :class="{ hot: hotId === a.id, soon: a.soon, running: status[a.id] === 'running', done: status[a.id] === 'done' }"
              :title="a.name + '｜' + a.duty"
              @click="openDetail(a.id)"
            >
              <div class="bhead">
                <span :class="codeClass(a)">{{ a.id }}</span>
                <span class="bn">{{ a.name }}</span>
                <span class="stat" :class="statClass(status[a.id])">{{ statText(status[a.id]) }}</span>
              </div>
              <div class="bduty"><span class="ow">{{ a.owner }}</span>{{ a.duty }}</div>
              <div class="bkv">
                <span class="k">输入</span><span class="v">{{ a.input }}</span>
                <span class="k">输出</span><span class="v">{{ a.output }}</span>
              </div>
              <div class="bfoot">
                <span class="evc" v-for="e in evidenceList(a)" :key="e">{{ e }}</span>
                <span class="tag gate" v-if="a.gate">人工闸门</span>
                <span class="hash">{{ a.audit }}</span>
              </div>
            </div>
            <div
              :key="a.id + '-link'"
              v-if="i < bizAgents.length - 1"
              class="arrowLink"
              :class="{ on: status[a.id] === 'done' }"
            >
              <div class="ln"></div>
              <span class="txt">{{ a.id }} 输出 → {{ bizAgents[i + 1].id }} 输入</span>
            </div>
          </template>
        </div>
      </section>

      <!-- 右栏：协同编排区 -->
      <section class="col">
        <div class="colhead">
          <span class="t"><i></i>协同编排区</span>
          <span class="hint">Orchestrator</span>
        </div>
        <div class="rscroll">
          <!-- 协同编排区智能体（扣子端 C1 协同分析助手） -->
          <div
            class="card"
            v-for="a in orchAgents"
            :key="a.id"
            :class="{ hot: hotId === a.id, soon: a.soon }"
            :title="a.name + '｜' + a.duty"
            @click="openDetail(a.id)"
          >
            <div class="crow">
              <span :class="codeClass(a)">{{ a.id }}</span>
              <span class="cname">{{ a.name }}</span>
              <span class="stat" :class="statClass(status[a.id])">{{ statText(status[a.id]) }}</span>
            </div>
            <div class="duty">{{ a.duty }}</div>
            <div class="evrow">
              <span class="tag">{{ a.owner.split(' / ')[0] }}</span>
              <span class="tag gate" v-if="a.gate">人工闸门</span>
              <span class="evc">◈ {{ evidenceList(a)[0] }}</span>
            </div>
          </div>

          <div class="panel">
            <div class="ptitle">
              <span class="t">共享上下文 DefectEvent</span>
              <span class="m">ctx://{{ ctx.event_id }}</span>
            </div>
            <div class="evGrid">
              <div
                class="evItem"
                v-for="f in ctxFields"
                :key="f.k"
                :class="{ cart: f.k === 'cart_position', pulse: f.k === 'cart_position' && cartPulse }"
              >
                <span class="k">{{ f.k }}</span>
                <span class="v" :class="{ hi: f.hi }">{{ f.v }}</span>
              </div>
            </div>
          </div>

          <div class="panel">
            <div class="ptitle">
              <span class="t">工作流画布</span>
              <span class="m">{{ flowState }}</span>
            </div>
            <div class="flow">
              <template v-for="(a, i) in bizAgents">
                <div :key="a.id" class="fnode" :class="flowNodeClass(a.id)">
                  <span class="fdot"></span>
                  <span class="fcode">{{ a.id }}</span>
                  <span class="fname">{{ a.name }}</span>
                  <span class="fst">{{ flowLabel(a.id) }}</span>
                </div>
                <div
                  :key="a.id + '-line'"
                  v-if="i < bizAgents.length - 1"
                  class="fline"
                  :class="{ on: status[a.id] === 'done' }"
                ></div>
              </template>
            </div>
          </div>

          <div class="panel">
            <div class="ptitle">
              <span class="t">协同消息流</span>
              <span class="m">{{ msgs.length }} msg</span>
            </div>
            <div class="msglist" ref="msgList">
              <div class="kbempty" v-if="!msgs.length">等待协同启动</div>
              <div class="msg" v-for="(m, i) in msgs" :key="i" :class="m.cls">
                <div class="mhead">
                  <span class="mf">{{ m.from }}</span>
                  <span class="marrow">→</span>
                  <span class="mt">{{ m.to }}</span>
                  <span class="nh" :class="{ off: !m.nh }">need_human={{ m.nh }}</span>
                </div>
                <div class="mconcl">{{ m.concl }}</div>
                <div class="mfoot">
                  <span class="evc" v-for="e in m.ev" :key="e">{{ e }}</span>
                  <span class="hash">{{ m.hash }}</span>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div class="rfoot">
          <div class="gateBox">
            <div class="gateRow">
              <button class="btn gate" :disabled="!gate || approved" @click="approve(false)">人工复核通过</button>
              <div class="audit" :class="audit.cls">
                <span>审计回写</span>
                <span class="v">{{ audit.text }}</span>
              </div>
            </div>
          </div>
          <div class="panel kbpanel">
            <div class="ptitle">
              <span class="t">知识库回写</span>
              <span class="m">{{ kb.length }} case</span>
            </div>
            <div class="kbList">
              <div class="kbempty" v-if="!kb.length">暂无案例</div>
              <div class="kbItem" v-for="(k, i) in kb" :key="i">
                <div class="kbt"><span class="evc">{{ k.id }}</span>{{ k.title }}</div>
                <div class="kbs">{{ k.source }}</div>
              </div>
            </div>
          </div>
        </div>
      </section>
    </div>

    <!-- ============ 底部状态栏 ============ -->
    <div class="as-statusbar">
      <div class="sb"><span class="k">当前事件ID</span><span class="v cy">{{ ctx.event_id }}</span></div>
      <div class="vdiv"></div>
      <div class="sb"><span class="k">私有链块高</span><span class="v">{{ ctx.private_block }}</span></div>
      <div class="sb"><span class="k">跨链状态</span><span class="v" :class="ctx.cross_chain === 'synced' ? 'gr' : 'yl'">{{ ctx.cross_chain }}</span></div>
      <div class="sb"><span class="k">小车点位</span><span class="v yl">{{ ctx.cart_position }}</span></div>
      <div class="vdiv"></div>
      <div class="sb" style="min-width: 190px"><span class="k">当前步骤</span><span class="v">{{ curStep }}</span></div>
      <div class="narr">
        <span class="who" :data-r="narr.role">{{ narr.role }}</span>
        <span class="txt" :key="narr.text">{{ narr.text }}</span>
        <span class="mtag">{{ narr.tag }}</span>
      </div>
    </div>

    <!-- ============ 详情弹窗 ============ -->
    <div class="mask" v-if="detail" @click.self="closeDetail">
      <div class="modal">
        <div class="mhead2">
          <span :class="codeClass(detail)">{{ detail.id }}</span>
          <h3>{{ detail.name }}</h3>
          <span class="st">{{ statText(status[detail.id]) }}</span>
          <button class="close" @click="closeDetail">✕</button>
        </div>
        <div class="mbody qa-only">
          <!-- Coze 商场跳转（接入包 jump_url） -->
          <div class="store-row" v-if="detail.store">
            <a :href="detail.store" target="_blank" rel="noopener">↗ 在 Coze 商场打开该智能体</a>
          </div>
          <!-- 问答框（置顶，仅此保留） -->
          <div class="sec coze">
            <div class="coze-row">
              <input
                class="coze-input"
                v-model="coze.message"
                placeholder="输入问题，自动检索相关项目代码作为上下文…"
                @keyup.enter="callAgent(detail)"
              />
              <button class="btn primary" :disabled="coze.loading || detail.soon" @click="callAgent(detail)">
                {{ coze.loading ? '调用中…' : '发送' }}
              </button>
            </div>
            <div class="coze-tip" v-if="!coze.configured">
              扣子 API 尚未配置（后端 coze.token / coze.bots 未填写），当前为静态演示。
            </div>
            <div class="coze-attached" v-if="coze.attached">已自动附带代码：{{ coze.attached }}</div>
<div class="coze-reply" v-if="coze.reply">{{ coze.reply }}</div>
            <div class="coze-err" v-if="coze.error">{{ coze.error }}</div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import axios from 'axios';

// 左栏分组（工程助手区）
const GROUPS = [
  { key: '集成', label: '系统集成工程师', no: '01' },
  { key: '区块链', label: '区块链工程师', no: '02' },
  { key: '安全', label: '安全生产工程师', no: '03' },
  { key: '扩展', label: '扩展能力 · 即将上线', no: '04' }
];

// 智能体清单（接入包 2026-12-24 最终版，13 个）：工程助手区 E1/E3/E4/E5 / 设备安全区 D1 / B1-B4 生产业务 / X1-X3 扩展 / C1 协同；store 为 Coze 商场跳转地址
const AGENTS = [
  { id: 'E4', grp: '集成', name: '接口联调助手', owner: '系统集成工程师', store: 'https://www.coze.cn/store/agent/7717854562124136475?bot_id=true',
    duty: '前后端接口字段映射、联调日志定位、报错建议',
    input: '接口文档＋日志＋报错', output: '字段映射、联调建议、问题定位',
    evidence: '接口文档、联调日志', gate: false, notDo: '不自动改生产代码', soon: false,
    inJSON: { api: '/defect/report', log: 'integ-2026-0618.log', error: '字段 imageHash 缺失' },
    outJSON: { mapping: { image_hash: 'imageHash', tx_hash: 'txHash' }, suggestion: '补字段并统一驼峰命名', locate: 'DefectController#report L142' },
    audit: '0x4b17…8e2f', caller: '系统集成工程师 / D' },

  { id: 'X1', grp: '集成', name: '项目打包检查智能体', owner: '系统集成工程师', store: 'https://www.coze.cn/store/agent/7721223331668164644?bot_id=true',
    duty: '检查依赖、配置、构建产物、部署清单、回滚',
    input: '项目资料、package.json、pom.xml、构建/部署日志', output: 'checks、blocking、warnings、commands、checklist、missing',
    evidence: '依赖清单、构建产物', gate: false, notDo: '不执行部署', soon: false,
    inJSON: { deps: 'requirements.txt', build: 'dist/', manifest: 'deploy.yaml' },
    outJSON: { checks: ['依赖完整', '配置一致'], blocking: [], warnings: ['dist 未压缩'], commands: ['mvn -q clean package'], checklist: ['回滚脚本已归档'], missing: [] },
    audit: '0x——', caller: '系统集成工程师 / D' },

  { id: 'E1', grp: '区块链', name: '智能合约开发智能体', owner: '区块链工程师', store: 'https://www.coze.cn/store/agent/7719156331039162395?bot_id=true',
    duty: '生成、扫描并复核 FISCO BCOS 2.9.2 / Solidity 0.6.x 合约；固定演示',
    input: '业务需求、固定提示词、合约源码、diff、业务规则', output: '合约源码/固定合约；漏洞列表、风险等级、整改建议、复核结论',
    evidence: 'SmartLlama 扫描报告、整改 diff', gate: true, notDo: '不自动部署、不替代人改', soon: false,
    inJSON: { contract_source: 'AxleTrace.sol', biz_rules: ['缺陷事件不可篡改', '跨链同步需双签'], diff: 'fix/onlyOperator.patch', rules: 'SmartLlama rule-set v3' },
    outJSON: { vulns: [{ id: 'V-01', level: '中', desc: '事件写入缺少权限校验' }], risk_level: '中', advice: '增加 onlyOperator 修饰符', evidence_ref: 'SmartLlama-2026-0618-09', review: { conclusion: '剩余风险低', remain_risk: 1, deploy_allowed: true } },
    audit: '0x7a3f…e41c', caller: '区块链工程师 / B' },

  { id: 'E3', grp: '区块链', name: '跨链同步助手', owner: '区块链工程师 / 系统集成工程师', store: 'https://www.coze.cn/store/agent/7718731879721353258?bot_id=true',
    duty: 'WeCross 同步脚本建议、同步状态检查、双链一致性诊断',
    input: '交易哈希＋链配置', output: '同步脚本建议、同步状态、异常诊断',
    evidence: 'WeCross 日志、双链状态', gate: true, notDo: '不自动放行跨链', soon: false,
    inJSON: { tx_hash: '0xTX20260001', chains: ['private', 'alliance'] },
    outJSON: { sync_script: 'wecross sync --resource axle.defect --tx 0xTX20260001', status: 'synced', consistency: { private: 1287, alliance: 2045 } },
    audit: '0x5d31…f2a9', caller: '区块链工程师 / B' },

  { id: 'X2', grp: '区块链', name: '链上证据查询智能体', owner: '区块链工程师', store: 'https://www.coze.cn/store/agent/7721229782020669450?bot_id=true',
    duty: '按事件/半轴/交易哈希查询存证、跨链、审计证据',
    input: 'eventId、axleId、txHash、imageHash', output: 'chain_evidence、evidence、missing、limitations、handoff',
    evidence: '私有链、联盟链、审计链', gate: false, notDo: '不写入链上数据', soon: false,
    inJSON: { eventId: 'AXLE-2026-001', axleId: 'halfshaft-2026-001', txHash: '0xTX20260001', imageHash: '0xIMG0231A9F3' },
    outJSON: { chain_evidence: { block: 1287, tx: '0xTX20260001' }, evidence: ['存证记录', '跨链记录'], missing: [], limitations: ['仅查已上链数据'], handoff: 'B2 可信溯源' },
    audit: '0x——', caller: '区块链工程师 / B' },

  { id: 'E5', grp: '安全', name: '硬件点位采集助手（专注于小车）', owner: '安全生产工程师', store: 'https://www.coze.cn/store/agent/7720139493386584073?bot_id=true',
    duty: '小车到达点位等硬件信息采集入库与前端显示',
    input: '设备协议＋点位配置', output: '采集接口建议、入库结构、前端字段',
    evidence: '硬件采集日志、点位表', gate: false, notDo: '不判断缺陷，只保证物理上下文可信采集', soon: false,
    inJSON: { protocol: 'MQTT', points: ['P-07 划痕区'] },
    outJSON: { api: '/cart/position', struct: { cart: 'AGV-02', point: 'P-07', ts: '2026-06-18 10:32:41' }, frontend: ['点位徽标', '采集时间戳'] },
    audit: '0x9e02…5c3d', caller: '安全生产工程师 / C' },

  { id: 'D1', grp: '安全', name: '服务器设备安全检测智能体', owner: '安全生产工程师', store: 'https://www.coze.cn/store/agent/7721687465610199090?bot_id=true',
    duty: '只读检测服务器 CPU/内存/磁盘/负载安全状态，输出 L0-L4 告警',
    input: 'SysMon 实时指标＋DataJson＋历史巡检', output: 'alarmLevel、alarmColor、issues、levelBasis、recommendedAction',
    evidence: 'SysMon 实时指标、历史巡检记录', gate: false, notDo: '只读检测，不执行处置动作', soon: false,
    inJSON: { cpu_pct: 91, mem_pct: 63, disk_pct: 48, load_1m: 5.2 },
    outJSON: { alarmLevel: 'L3', alarmColor: '#E6A23C', issues: ['CPU 持续高位'], levelBasis: 'cpu_pct ≥ 90%', recommendedAction: '排查高负载进程', missing: [] },
    audit: '0x——', caller: '安全生产工程师 / C' },

  { id: 'X3', grp: '扩展', name: '案例复盘与生产优化智能体', owner: '生产业务 / 管理层', store: 'https://www.coze.cn/store/agent/7721214078127325203?bot_id=true',
    duty: '真实案例频次分析、根因假设、整改建议、知识库回写建议',
    input: '真实历史案例、时间范围、工位/产线、缺陷类型', output: 'findings、rootCauseHypotheses、improvementActions、kbWritebackSuggestions',
    evidence: '知识库、工单记录', gate: false, notDo: '不直接修改工艺参数', soon: false,
    inJSON: { cases: 'KB-*', period: '2026Q2', station: 'A 线', defect_type: '划痕' },
    outJSON: { findings: ['划痕集中于 P-07 点位'], rootCauseHypotheses: ['夹具定位偏差'], improvementActions: ['增加定位销'], kbWritebackSuggestions: ['KB-2026-002'] },
    audit: '0x——', caller: '生产业务 / 管理层' },

  { id: 'B1', grp: 'business', name: '质量诊断智能体', owner: '生产业务 / 质检', store: 'https://www.coze.cn/store/agent/7720618909934305290?bot_id=true',
    duty: '判断划痕缺陷风险等级和是否需人工复核',
    input: '缺陷类别＋图片编号', output: '风险等级、复核建议、证据引用',
    evidence: 'IMG-0231、缺陷类别“划痕”', gate: true, notDo: '不直接放行', soon: false, biz: true,
    inJSON: { defect_type: '划痕', image_no: 'IMG-0231' },
    outJSON: { risk_level: '中', need_human: true, evidence: ['IMG-0231'] },
    audit: '0x7a3f…e41c', caller: '质检员 / A' },

  { id: 'B2', grp: 'business', name: '可信溯源智能体', owner: '生产业务 / 上下游', store: 'https://www.coze.cn/store/agent/7720633763726098459?bot_id=true',
    duty: '核验链上存证与跨链同步完整性',
    input: '块高＋交易哈希＋图片哈希＋跨链状态', output: '证据完整性结论',
    evidence: '私有链 #1287、0xTX20260001、WeCross synced', gate: false, notDo: '不生成处置', soon: false, biz: true,
    inJSON: { block: 1287, tx: '0xTX20260001', image_hash: '0xIMG0231A9F3', cross: 'synced' },
    outJSON: { integrity: '完整', anchor: 'height#1287', cross_verified: true },
    audit: '0x2c88…9b07', caller: '区块链工程师 / B' },

  { id: 'B3', grp: 'business', name: '安全合规智能体', owner: '安全生产 / 业务', store: 'https://www.coze.cn/store/agent/7720652167660437538?bot_id=true',
    duty: '判断是否触发安全整改或人工复核闸门',
    input: 'SmartLlama 结果＋历史案例＋缺陷风险', output: '合规结论、闸门建议',
    evidence: 'SmartLlama 合规报告、历史事故知识库', gate: true, notDo: '不自动整改', soon: false, biz: true,
    inJSON: { smartllama: '合规报告 / 风险 中', cases: 3, defect_risk: '中' },
    outJSON: { conclusion: '触发人工复核闸门', gate: 'B4 执行前人工确认' },
    audit: '0x5d31…f2a9', caller: '安全生产工程师 / C' },

  { id: 'B4', grp: 'business', name: '处置调度智能体', owner: '生产业务 / 调度', store: 'https://www.coze.cn/store/agent/7720640377082429475?bot_id=true',
    duty: '生成工单、通知上下游、知识库回写建议',
    input: 'B1/B2/B3 输出＋小车点位', output: '工单号、处置建议、回写条目',
    evidence: '点位 P-07、工单 WO-2026-001', gate: true, notDo: '不跳过人工确认', soon: false, biz: true,
    inJSON: { b1_risk: '中', b2_integrity: '完整', b3_gate: true, cart: 'P-07' },
    outJSON: { work_order: 'WO-2026-001', notify: ['质检组', '产线 A', '工艺组'], kb: 'KB-2026-001' },
    audit: '0x9e02…5c3d', caller: '生产业务 / 调度 · 人工确认' },

  { id: 'C1', grp: '协同', name: '协同分析智能体', owner: '生产业务 / 协同编排', store: 'https://www.coze.cn/store/agent/7720638296703303699?bot_id=true',
    duty: '以同一 DefectEvent 串起质量/溯源/合规/调度，执行人工闸门',
    input: 'DefectEvent、质量/溯源/合规数据', output: '分析结果；人工审批通过后才生成调度结果',
    evidence: 'DefectEvent、B1-B3 结果', gate: true, notDo: '未获人工审批不生成调度结果', soon: false, orch: true,
    inJSON: { event_id: 'AXLE-2026-001', quality: { risk_level: '中', need_human: true }, trace: { integrity: '完整' }, compliance: { gate: true } },
    outJSON: { analysis: '风险中 · 证据完整 · 触发人工闸门', human_gate_required: true, dispatch: null },
    audit: '0x——', caller: '生产业务 / 管理层 · 人工确认' }
];

// 协同消息流（协同链路上的 5 条消息）
const MSGS = [
  { from: '质量诊断智能体', to: '可信溯源智能体', concl: '风险等级“中”，建议人工复核',
    ev: ['IMG-0231', '划痕'], nh: true, hash: '0x7a3f…e41c', cls: '' },
  { from: '可信溯源智能体', to: '安全合规智能体', concl: '证据完整，链上存证与跨链一致',
    ev: ['块高 #1287', '0xTX20260001', 'synced'], nh: false, hash: '0x2c88…9b07', cls: '' },
  { from: '安全合规智能体', to: '处置调度智能体', concl: '触发人工复核闸门，整改建议已附带',
    ev: ['SmartLlama 合规结果'], nh: true, hash: '0x5d31…f2a9', cls: 'gate' },
  { from: '人工复核', to: '处置调度智能体', concl: '人工复核通过，工单已生成',
    ev: ['复核人 A', 'WO-2026-001'], nh: false, hash: '0x4b17…8e2f', cls: 'ok' },
  { from: '处置调度智能体', to: '知识库', concl: '生成工单 WO-2026-001，通知上下游，回写案例',
    ev: ['P-07', 'WO-2026-001', 'KB-2026-001'], nh: true, hash: '0x9e02…5c3d', cls: 'ok' }
];

const STATTEXT = { idle: '空闲', ready: '就绪', running: '运行中', done: '完成', pause: '待人工复核', soon: '即将上线' };

export default {
  name: 'AgentSquare',
  data() {
    return {
      agents: AGENTS,
      segLabels: ['诊断', '溯源', '合规', '闸门', '调度', '回写'],
      status: {},
      hotId: '',
      step: 0,
      msgs: [],
      gate: false,
      approved: false,
      running: false,
      demo: false,
      timers: [],
      curStep: '待启动 · 空闲',
      narr: { role: 'A', text: '点击「演示模式」自动播放协同流程，或点击「启动协同分析」手动推进。', tag: 'standby' },
      audit: { cls: 'wait', text: '待触发' },
      kb: [],
      cartPulse: false,
      detail: null,
      coze: { configured: false, loading: false, message: '', reply: '', error: '', attached: '' },
      // 共享上下文 DefectEvent（默认演示值，created 时用真实数据覆盖）
      ctx: {
        event_id: 'AXLE-2026-001',
        axle_no: '半轴-2026-001',
        defect_type: '划痕',
        image_no: 'IMG-0231',
        image_hash: '0xIMG0231A9F3',
        private_block: '#1287',
        alliance_block: '#2045',
        tx_hash: '0xTX20260001',
        cross_chain: 'synced',
        cart_position: 'P-07 划痕区',
        detect_time: '06-18 10:32:15',
        operator: 'A'
      },
      ctxLive: false,
      chainLive: false
    };
  },
  computed: {
    leftGroups() {
      return GROUPS.map(g => ({ ...g, list: this.agents.filter(a => a.grp === g.key) })).filter(g => g.list.length);
    },
    leftCount() {
      return this.agents.filter(a => !a.biz && !a.orch).length;
    },
    bizAgents() {
      return this.agents.filter(a => a.biz);
    },
    orchAgents() {
      return this.agents.filter(a => a.orch);
    },
    progressPercent() {
      return Math.round(this.step / 6 * 100);
    },
    flowState() {
      if (this.step >= 6) return 'closed-loop';
      if (this.step === 0) return 'idle';
      return 'step-' + this.step;
    },
    ctxFields() {
      const hi = { event_id: true, private_block: true, cross_chain: true };
      return Object.keys(this.ctx).map(k => ({ k, v: this.ctx[k], hi: !!hi[k] }));
    }
  },
  created() {
    this.resetStatus();
    this.loadAgentConfig();
    this.fetchContext();
  },
  beforeDestroy() {
    this.clearTimers();
  },
  methods: {
    // ---------- 基础工具 ----------
    later(ms, fn) {
      const t = setTimeout(fn, ms);
      this.timers.push(t);
      return t;
    },
    clearTimers() {
      this.timers.forEach(clearTimeout);
      this.timers = [];
    },
    resetStatus() {
      const s = {};
      this.agents.forEach(a => { s[a.id] = a.soon ? 'soon' : (a.biz ? 'idle' : 'ready'); });
      this.status = s;
    },
    codeClass(a) {
      if (a.grp === '区块链') return 'code';
      if (a.grp === '集成') return 'code blue';
      if (a.grp === '安全') return 'code orange';
      if (a.grp === '扩展') return 'code gray';
      return 'code blue';
    },
    statClass(st) {
      return { running: 'running', done: 'done', pause: 'pause', ready: 'ready', soon: 'soon', idle: '' }[st] || '';
    },
    statText(st) {
      return STATTEXT[st] || st;
    },
    evidenceList(a) {
      return String(a.evidence || '').split('、').filter(Boolean);
    },
    flowNodeClass(id) {
      const st = this.status[id];
      return st === 'running' ? 'run' : st === 'done' ? 'done' : st === 'pause' ? 'pause' : '';
    },
    flowLabel(id) {
      const st = this.status[id];
      return { idle: 'IDLE', running: 'RUNNING', done: 'DONE', pause: 'PAUSED·GATE' }[st] || String(st).toUpperCase();
    },
    segClass(i) {
      if (this.step === 4 && i === 3) return 'hold';
      return i < this.step ? 'on' : '';
    },
    pretty(obj) {
      try {
        return JSON.stringify(obj, null, 2);
      } catch (e) {
        return String(obj);
      }
    },

    // ---------- 状态同步 ----------
    setStatus(id, st) {
      this.$set(this.status, id, st);
      if (st === 'running' || st === 'pause') this.hotId = id;
    },
    focus(id) {
      this.hotId = id;
    },
    setProgress(n) {
      this.step = n;
    },
    say(role, text) {
      this.narr = { role, text, tag: this.demo ? 'demo' : 'manual' };
    },
    pushMsg(idx) {
      const m = MSGS[idx];
      if (!m) return;
      this.msgs.push(m);
      this.$nextTick(() => {
        const el = this.$refs.msgList;
        if (el) el.scrollTop = el.scrollHeight;
      });
    },

    // ---------- 流程 ----------
    startFlow() {
      if (this.running || this.demo) return;
      if (this.approved || this.step > 0) this.reset(true);
      this.running = true;
      this.msgs = [];
      this.approved = false;
      this.setProgress(1);
      this.say('A', '围绕刚才上链的同一个划痕缺陷事件，启动多智能体协同。');
      this.curStep = 'B1 质量诊断 · 运行中';
      this.setStatus('B1', 'running');
      this.focus('B1');

      this.later(1500, () => {
        this.setStatus('B1', 'done');
        this.pushMsg(0);
        this.setProgress(2);
        this.curStep = 'B1 完成 · B2 可信溯源运行中';
        this.setStatus('B2', 'running');
        this.focus('B2');
        this.later(1500, () => {
          this.setStatus('B2', 'done');
          this.pushMsg(1);
          this.setProgress(3);
          this.curStep = 'B2 完成 · B3 安全合规运行中';
          this.setStatus('B3', 'running');
          this.focus('B3');
          this.later(1500, () => {
            this.setStatus('B3', 'pause');
            this.pushMsg(2);
            this.setProgress(4);
            this.curStep = '安全合规完成 · 人工闸门待复核';
            this.gate = true;
            this.hotId = '';
            this.say('D', '流程停在人工闸门，这是人机协同，不是智能体自动放行。');
          });
        });
      });
    },

    doDemo() {
      if (this.demo) return;
      this.clearTimers();
      this.reset(true);
      this.demo = true;
      this.running = true;

      this.say('A', '围绕刚才上链的同一个划痕缺陷事件，启动多智能体协同。');
      this.setProgress(1);
      this.setStatus('B1', 'running');
      this.focus('B1');
      this.curStep = '0s · A 启动协同 · B1 质量诊断运行';

      this.later(2000, () => {
        this.setStatus('B1', 'done');
        this.pushMsg(0);
        this.setProgress(2);
        this.say('A', '质量诊断完成，风险等级中，建议人工复核。');
        this.setStatus('B2', 'running');
        this.focus('B2');
        this.curStep = '2s · B1 完成 → B2 可信溯源运行';

        this.later(3000, () => {
          this.setStatus('B2', 'done');
          this.pushMsg(1);
          this.setProgress(3);
          this.say('B', '图片哈希和检测结果在块高 ' + this.ctx.private_block + '，跨链已同步，溯源核验的是链上证据。');
          this.setStatus('B3', 'running');
          this.focus('B3');
          this.curStep = '5s · B2 完成 → B3 安全合规运行';

          this.later(3000, () => {
            this.setStatus('B3', 'pause');
            this.pushMsg(2);
            this.setProgress(4);
            this.gate = true;
            this.say('D', '流程停在人工闸门，这是人机协同，不是智能体自动放行。');
            this.curStep = '8s · B3 完成 → 暂停于人工闸门';

            this.later(3000, () => {
              this.cartPulse = true;
              this.say('C', '小车到达划痕区点位已入库，作为处置调度的物理上下文。');
              this.curStep = '11s · C 展示小车点位 ' + this.ctx.cart_position + ' 已入库';

              this.later(3000, () => {
                this.say('A', '人工确认后，处置调度智能体生成工单 WO-2026-001 并通知上下游。');
                this.curStep = '14s · A 点击「人工复核通过」';
                this.approve(true);

                this.later(3000, () => {
                  this.say('D', '结果回写本地知识库，形成新的划痕缺陷处置案例，反哺后续智能体。');
                  this.curStep = '17s · 知识库回写 · 协同闭环完成';

                  this.later(3000, () => {
                    this.demo = false;
                    this.curStep = '协同闭环完成 · ' + this.ctx.event_id;
                    this.narr = { role: this.narr.role, text: this.narr.text, tag: 'closed-loop' };
                  });
                });
              });
            });
          });
        });
      });
    },

    approve(fromDemo) {
      if (!this.gate || this.approved) return;
      this.gate = false;
      this.approved = true;
      this.setStatus('B3', 'done');
      this.setProgress(5);
      this.audit = { cls: 'run', text: '写回中…' };
      if (!fromDemo) this.say('A', '人工确认通过，处置调度智能体已获得执行许可。');
      this.curStep = 'B4 处置调度 · 人工放行后运行';
      this.setStatus('B4', 'running');
      this.focus('B4');

      this.later(1500, () => {
        this.setStatus('B4', 'done');
        this.running = false;
        this.pushMsg(3);
        this.later(700, () => this.pushMsg(4));
        this.audit = { cls: 'done', text: '已回写 ✓ 0xBK-2026-001' };
        this.kb = [{
          id: 'KB-2026-001',
          title: '划痕缺陷处置案例',
          source: '来源 ' + this.ctx.event_id + ' · 工单 WO-2026-001 · 闸门 人工通过'
        }];
        this.setProgress(6);
        this.curStep = '协同闭环完成 · ' + this.ctx.event_id;
        if (!fromDemo) this.say('D', '结果回写本地知识库，形成新的划痕缺陷处置案例，反哺后续智能体。');
      });
    },

    reset(silent) {
      this.clearTimers();
      this.running = false;
      this.demo = false;
      this.approved = false;
      this.gate = false;
      this.msgs = [];
      this.kb = [];
      this.hotId = '';
      this.cartPulse = false;
      this.audit = { cls: 'wait', text: '待触发' };
      this.resetStatus();
      this.setProgress(0);
      this.curStep = '待启动 · 空闲';
      if (!silent) {
        this.say('A', '已重置到初始状态。');
        this.narr = { role: 'A', text: '已重置到初始状态。', tag: 'standby' };
      }
    },

    // ---------- 详情弹窗 ----------
    openDetail(id) {
      const a = this.agents.find(x => x.id === id);
      if (!a) return;
      this.detail = a;
      this.coze = { configured: this.coze.configured, loading: false, message: '', reply: '', error: '', attached: '' };
    },
    closeDetail() {
      this.detail = null;
    },

    // ---------- 扣子（Coze）接入 ----------
    loadAgentConfig() {
      axios.get('/api/agent/config').then(res => {
        if (res.data && res.data.code === 200 && res.data.data) {
          this.coze.configured = !!res.data.data.configured;
        }
      }).catch(() => {});
    },
    callAgent(agent) {
      const msg = (this.coze.message || '').trim();
      if (!msg || this.coze.loading) return;
      this.coze.loading = true;
      this.coze.reply = '';
      this.coze.error = '';
      this.coze.attached = '';
      axios.post('/api/agent/chat', { agentId: agent.id, message: msg, userId: 'web-user' })
        .then(res => {
          const d = res.data || {};
          if (d.code === 200 && d.data) {
            const att = d.data.attachedFiles || [];
            this.coze.attached = att.length ? att.join('、') : '';
            this.coze.reply = d.data.answer || JSON.stringify(d.data);
          } else {
            this.coze.error = d.message || '调用失败';
          }
        })
        .catch(() => {
          this.coze.error = '扣子接口不可达（后端未启动或未配置）';
        })
        .finally(() => {
          this.coze.loading = false;
        });
    },

    // ---------- 真实数据关联 ----------
    fetchContext() {
      const short = (h, n) => {
        const s = String(h || '');
        return s.length > n ? s.slice(0, n) + '…' : s;
      };
      const fmtTime = ts => {
        if (!ts) return '';
        const d = new Date(Number(ts));
        if (isNaN(d.getTime())) return '';
        const p = v => String(v).padStart(2, '0');
        return p(d.getMonth() + 1) + '-' + p(d.getDate()) + ' ' + p(d.getHours()) + ':' + p(d.getMinutes()) + ':' + p(d.getSeconds());
      };

      let live = 0;

      // 1) 双链总览：真实区块高度
      axios.get('/api/chain/dashboard/overview').then(res => {
        const ov = res.data && res.data.code === 200 ? res.data.data : null;
        if (!ov) return;
        const pv = ov.private || {};
        const cs = ov.consortium || {};
        if (pv.available && pv.height != null) {
          this.ctx.private_block = '#' + pv.height;
          live++;
        }
        if (cs.available && cs.height != null) {
          this.ctx.alliance_block = '#' + cs.height;
          live++;
        }
        if (pv.available && cs.available) {
          this.ctx.cross_chain = Math.abs(Number(pv.height) - Number(cs.height)) <= 50 ? 'synced' : 'pending';
        } else {
          this.ctx.cross_chain = 'unknown';
        }
        this.ctxLive = live > 0;
        this.chainLive = live > 0;
      }).catch(() => {});

      // 2) 私有链最新区块 → 真实交易哈希与检测时间
      axios.get('/api/chain/dashboard/blocks', { params: { chain: 'private', limit: 5 } }).then(res => {
        const list = res.data && res.data.code === 200 ? (res.data.data || []) : [];
        if (!list.length) return;
        const top = list[0];
        if (top.timestamp) this.ctx.detect_time = fmtTime(top.timestamp);
        const withTx = list.find(b => b.txCount > 0) || top;
        return axios.get('/api/chain/dashboard/block', { params: { chain: 'private', number: withTx.number } })
          .then(r2 => {
            const d = r2.data && r2.data.code === 200 ? r2.data.data : null;
            const txs = d && d.transactions ? d.transactions : [];
            if (txs.length && txs[0].hash) {
              this.ctx.tx_hash = short(txs[0].hash, 18);
              this.ctxLive = true;
            }
          });
      }).catch(() => {});

      // 3) AGV 点位
      axios.get('/api/agv/status').then(res => {
        const d = res.data && res.data.code === 200 ? (res.data.data || {}) : null;
        if (d && d.currentStation) {
          this.ctx.cart_position = String(d.currentStation) + ' 号站';
          this.ctxLive = true;
        }
      }).catch(() => {});

      // 4) 最新检测图片
      axios.get('/api/dashboard/local-images').then(res => {
        const list = res.data && res.data.code === 200 ? (res.data.data || []) : [];
        if (!list.length) return;
        const f = list[0];
        const name = typeof f === 'string' ? f : (f.name || f.filename || f.path || '');
        if (name) {
          this.ctx.image_no = String(name).replace(/^.*[\\/]/, '').slice(0, 24);
          this.ctxLive = true;
        }
      }).catch(() => {});
    }
  }
};
</script>

<style scoped>
.agent-square {
  --bg: #f1f5f9;
  --card: #ffffff;
  --line: #e2e8f0;
  --cy: #0891b2;
  --blue: #2563eb;
  --orange: #d97706;
  --green: #059669;
  --yellow: #ca8a04;
  --red: #dc2626;
  --gray: #64748b;
  --t1: #0f172a;
  --t2: #475569;
  --t3: #94a3b8;
  --mono: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;

  position: relative;
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  color: var(--t1);
  font-family: -apple-system, BlinkMacSystemFont, 'PingFang SC', 'Microsoft YaHei', 'Segoe UI', sans-serif;
  background: #f1f5f9;
  -webkit-font-smoothing: antialiased;
}
.agent-square * {
  box-sizing: border-box;
}
.agent-square::before {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  z-index: 0;
  background-image: none;
}

/* ============ 顶部 ============ */
.as-header {
  position: relative;
  z-index: 5;
  height: 66px;
  flex: none;
  display: grid;
  grid-template-columns: auto 1fr auto;
  align-items: center;
  gap: 20px;
  padding: 0 18px;
  background: #ffffff;
  border-bottom: 1px solid var(--line);
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.04);
}
.brand {
  display: flex;
  align-items: center;
  gap: 10px;
}
.logo {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  flex: none;
  background: conic-gradient(from 210deg, #06b6d4, #2563eb, #0891b2, #06b6d4);
  box-shadow: 0 2px 8px rgba(6, 182, 212, 0.3);
  position: relative;
}
.logo::after {
  content: '';
  position: absolute;
  inset: 9px;
  border-radius: 5px;
  background: #ffffff;
  box-shadow: inset 0 0 6px rgba(6, 182, 212, 0.3);
}
.brand h1 {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 0.3px;
  line-height: 1.2;
  white-space: nowrap;
  color: var(--t1);
}
.brand small {
  display: block;
  font-size: 11px;
  color: var(--t3);
  letter-spacing: 1.4px;
  margin-top: 3px;
  white-space: nowrap;
}

.progWrap {
  display: flex;
  align-items: center;
  gap: 10px;
  justify-content: center;
  flex-wrap: nowrap;
}
.progWrap .lab {
  font-size: 13px;
  color: var(--t2);
  white-space: nowrap;
}
.segs {
  display: flex;
  gap: 5px;
}
.seg {
  width: 52px;
  height: 8px;
  border-radius: 4px;
  background: rgba(148, 163, 184, 0.16);
  border: 1px solid rgba(148, 163, 184, 0.18);
  position: relative;
  overflow: hidden;
  transition: 0.35s;
}
.seg.on {
  background: linear-gradient(90deg, rgba(34, 211, 238, 0.9), rgba(59, 130, 246, 0.85));
  border-color: transparent;
  box-shadow: 0 0 12px rgba(34, 211, 238, 0.5);
}
.seg.hold {
  background: linear-gradient(90deg, rgba(250, 204, 21, 0.85), rgba(245, 158, 11, 0.8));
  border-color: transparent;
  box-shadow: 0 0 12px rgba(250, 204, 21, 0.45);
}
.segLabels {
  display: flex;
  gap: 5px;
  margin-top: 4px;
}
.segLabels span {
  width: 52px;
  text-align: center;
  font-size: 11px;
  color: var(--t3);
  letter-spacing: 0.5px;
}
.progNum {
  font-family: var(--mono);
  font-size: 14px;
  font-weight: 600;
  color: var(--cy);
  min-width: 38px;
}

.right_tools {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: nowrap;
}
.legend {
  display: flex;
  gap: 5px;
  margin-right: 4px;
  flex-wrap: nowrap;
}
.lg {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 4px 8px;
  border-radius: 20px;
  font-size: 12px;
  color: var(--t2);
  border: 1px solid var(--line);
  background: #f8fafc;
  white-space: nowrap;
}
.lg b {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  font-size: 10px;
  font-weight: 700;
  color: #fff;
}
.lg[data-r='A'] b {
  background: #22d3ee;
}
.lg[data-r='B'] b {
  background: #3b82f6;
  color: #fff;
}
.lg[data-r='C'] b {
  background: #f59e0b;
}
.lg[data-r='D'] b {
  background: #a78bfa;
}

.btn {
  border: 1px solid var(--line);
  background: #ffffff;
  color: var(--t1);
  padding: 7px 14px;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: 0.18s;
  white-space: nowrap;
  font-family: inherit;
}
.btn:hover {
  background: #f8fafc;
  border-color: #cbd5e1;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}
.btn.primary {
  background: #ecfeff;
  border-color: #06b6d4;
  color: #0e7490;
  font-weight: 600;
}
.btn.primary:hover {
  background: #cffafe;
}
.btn.go {
  background: #eff6ff;
  border-color: #3b82f6;
  color: #1d4ed8;
  font-weight: 600;
}
.btn:disabled {
  opacity: 0.38;
  cursor: not-allowed;
  box-shadow: none;
}
.btn.gate {
  flex: 1;
  background: #fef3c7;
  border-color: #fbbf24;
  color: #92400e;
  font-weight: 600;
  letter-spacing: 0.5px;
}
.btn.gate:not(:disabled) {
  box-shadow: 0 1px 3px rgba(251, 191, 36, 0.3);
}
@keyframes gateBreath {
  0%,
  100% {
    box-shadow: 0 1px 3px rgba(251, 191, 36, 0.2);
  }
  50% {
    box-shadow: 0 2px 8px rgba(251, 191, 36, 0.4);
  }
}

/* ============ 主体三栏 ============ */
.as-main {
  position: relative;
  z-index: 2;
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 380px minmax(0, 1fr) 460px;
  gap: 14px;
  padding: 14px 16px;
}
.col {
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: #ffffff;
  border: 1px solid var(--line);
  border-radius: 10px;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.04);
}
.colhead {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  border-bottom: 1px solid var(--line);
}
.colhead .t {
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.5px;
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--t1);
}
.colhead .t i {
  width: 3px;
  height: 12px;
  border-radius: 2px;
  background: var(--cy);
  display: inline-block;
  box-shadow: 0 0 8px var(--cy);
}
.colhead .hint {
  font-size: 12px;
  color: var(--t3);
}
.scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 10px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.scroll::-webkit-scrollbar,
.msglist::-webkit-scrollbar,
.rscroll::-webkit-scrollbar {
  width: 6px;
}
.scroll::-webkit-scrollbar-thumb,
.msglist::-webkit-scrollbar-thumb,
.rscroll::-webkit-scrollbar-thumb {
  background: #cbd5e1;
  border-radius: 4px;
}

/* ============ 卡片 ============ */
.card {
  position: relative;
  flex: 0 0 auto;
  background: #ffffff;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 12px 14px;
  cursor: pointer;
  transition: transform 0.18s, border-color 0.18s, box-shadow 0.18s;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
}
.card:hover {
  transform: translateY(-1px);
  border-color: #06b6d4;
  box-shadow: 0 4px 12px rgba(15, 23, 42, 0.08);
}
.card.hot {
  border-color: #06b6d4;
  box-shadow: 0 0 0 1px rgba(6, 182, 212, 0.2), 0 4px 12px rgba(6, 182, 212, 0.12);
}
.card.soon {
  opacity: 0.55;
  filter: saturate(0.4);
}
.card .crow {
  display: flex;
  align-items: center;
  gap: 6px;
}
.code {
  font-family: var(--mono);
  font-size: 12.5px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #06b6d4, #0891b2);
  padding: 2px 7px;
  border-radius: 4px;
  flex: none;
  letter-spacing: 0.5px;
}
.code.blue {
  background: linear-gradient(135deg, #3b82f6, #2563eb);
  color: #fff;
}
.code.orange {
  background: linear-gradient(135deg, #f59e0b, #d97706);
  color: #fff;
}
.code.gray {
  background: #e2e8f0;
  color: #475569;
}
.cname {
  font-size: 15px;
  font-weight: 600;
  flex: 1;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  color: var(--t1);
}
@keyframes pulse {
  0%,
  100% {
    opacity: 1;
    transform: scale(1);
  }
  50% {
    opacity: 0.35;
    transform: scale(0.8);
  }
}

.tag {
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 4px;
  color: var(--t2);
  border: 1px solid var(--line);
  background: #f8fafc;
  white-space: nowrap;
}
.tag.gate {
  color: #92400e;
  border-color: #fbbf24;
  background: #fef3c7;
}
.duty {
  font-size: 13px;
  color: var(--t2);
  line-height: 1.4;
  margin-top: 5px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.io {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 4px;
  font-size: 12px;
  color: var(--t3);
  white-space: nowrap;
  overflow: hidden;
}
.io b {
  color: var(--t2);
  font-weight: 600;
  font-family: var(--mono);
  font-size: 11px;
  border: 1px solid var(--line);
  border-radius: 3px;
  padding: 0 5px;
}
.io span {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  flex: 1;
}
.evc {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: #0e7490;
  font-family: var(--mono);
  background: #ecfeff;
  border: 1px solid #a5f3fc;
  border-radius: 4px;
  padding: 2px 8px;
  white-space: nowrap;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
}
.evrow {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 4px;
  flex-wrap: nowrap;
  overflow: hidden;
}
.evrow .tag,
.evrow .evc {
  flex: none;
}

.group {
  margin-bottom: 2px;
}
.gtag {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--t2);
  letter-spacing: 0.5px;
  margin: 4px 2px 8px;
  font-weight: 600;
}
.gtag::before {
  content: '';
  width: 5px;
  height: 5px;
  border-radius: 2px;
  background: var(--blue);
  box-shadow: 0 0 7px var(--blue);
}
.gtag b {
  font-weight: 400;
  color: var(--t3);
  font-family: var(--mono);
  font-size: 12px;
}

/* ============ 中栏业务卡 ============ */
.biztop {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.biztop .lt {
  font-size: 14px;
  color: var(--t2);
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 500;
}
.chipmini {
  font-family: var(--mono);
  font-size: 12px;
  color: #0e7490;
  border: 1px solid #a5f3fc;
  background: #ecfeff;
  border-radius: 4px;
  padding: 2px 7px;
}
.chipmini.live {
  color: #065f46;
  border-color: #6ee7b7;
  background: #ecfdf5;
}
.chipmini.demo {
  color: #92400e;
  border-color: #fbbf24;
  background: #fef3c7;
}
.chipmini.part {
  color: #1e40af;
  border-color: #93c5fd;
  background: #eff6ff;
}
.bcard {
  flex: 0 0 auto;
  background: #ffffff;
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 16px 18px;
  cursor: pointer;
  position: relative;
  overflow: hidden;
  transition: transform 0.18s, border-color 0.18s, box-shadow 0.18s;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
}
.bcard::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 3px;
  background: linear-gradient(180deg, #3b82f6, #06b6d4);
  opacity: 0.7;
}
.bcard:hover {
  transform: translateY(-1px);
  border-color: #06b6d4;
  box-shadow: 0 4px 12px rgba(15, 23, 42, 0.08);
}
.bcard.hot {
  border-color: #06b6d4;
  box-shadow: 0 0 0 1px rgba(6, 182, 212, 0.2), 0 4px 12px rgba(6, 182, 212, 0.12);
}
.bcard.hot::before {
  opacity: 1;
}
/* 当前执行环节：放大 + 变琥珀色 + 脉冲发光，突出显示 */
.bcard.running {
  transform: scale(1.05) translateY(-2px);
  border-color: #f59e0b;
  background: linear-gradient(135deg, #fffdf5 0%, #fff5e0 100%);
  box-shadow: 0 0 0 2px rgba(245, 158, 11, 0.4), 0 12px 30px rgba(245, 158, 11, 0.3);
  z-index: 3;
  animation: bcardPulse 1.4s ease-in-out infinite;
}
.bcard.running::before {
  width: 5px;
  background: linear-gradient(180deg, #f59e0b, #ef4444);
  opacity: 1;
}
.bcard.running .bhead .bn {
  color: #b45309;
  font-weight: 700;
}
.bcard.running .bhead .stat {
  color: #b45309 !important;
  background: #fef3c7 !important;
  border-color: #fcd34d !important;
}
@keyframes bcardPulse {
  0%, 100% { box-shadow: 0 0 0 2px rgba(245, 158, 11, 0.4), 0 12px 30px rgba(245, 158, 11, 0.28); }
  50% { box-shadow: 0 0 0 5px rgba(245, 158, 11, 0.18), 0 14px 36px rgba(245, 158, 11, 0.42); }
}
/* 已完成环节：绿色标识 */
.bcard.done {
  border-color: #10b981;
  background: linear-gradient(135deg, #f2fdfa 0%, #ecfdf5 100%);
}
.bcard.done::before {
  background: linear-gradient(180deg, #10b981, #06b6d4);
  opacity: 1;
}
.bcard.soon {
  opacity: 0.55;
  filter: saturate(0.4);
}
.bhead {
  display: flex;
  align-items: center;
  gap: 8px;
}
.bhead .code {
  font-size: 13px;
  padding: 3px 9px;
}
.bhead .bn {
  font-size: 17px;
  font-weight: 700;
  flex: 1;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  color: var(--t1);
}
.stat {
  font-size: 12px;
  padding: 3px 9px;
  border-radius: 20px;
  white-space: nowrap;
  flex: none;
  border: 1px solid var(--line);
  background: #f8fafc;
  color: var(--t2);
  font-weight: 500;
}
.stat.running {
  color: #0e7490;
  border-color: #06b6d4;
  background: #ecfeff;
}
.stat.done {
  color: #065f46;
  border-color: #34d399;
  background: #ecfdf5;
}
.stat.pause {
  color: #92400e;
  border-color: #fbbf24;
  background: #fef3c7;
}
.stat.ready {
  color: #1e40af;
  border-color: #93c5fd;
  background: #eff6ff;
}
.stat.soon {
  color: var(--t3);
}
.bduty {
  font-size: 14.5px;
  color: var(--t2);
  line-height: 1.5;
  margin-top: 10px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.ow {
  font-size: 12px;
  color: #1e40af;
  border: 1px solid #93c5fd;
  background: #eff6ff;
  border-radius: 4px;
  padding: 2px 7px;
  margin-right: 8px;
  font-family: var(--mono);
}
.bkv {
  display: grid;
  grid-template-columns: 52px 1fr;
  gap: 3px 10px;
  margin-top: 8px;
  font-size: 13.5px;
}
.bkv .k {
  color: var(--t3);
  font-family: var(--mono);
  font-size: 12px;
  letter-spacing: 0.5px;
}
.bkv .v {
  color: var(--t2);
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.bfoot {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
  flex-wrap: nowrap;
  overflow: hidden;
}
.bfoot .evc,
.bfoot .tag {
  flex: none;
}
.hash {
  font-family: var(--mono);
  font-size: 11.5px;
  color: var(--t3);
}

.arrowLink {
  height: 42px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding-left: 16px;
  position: relative;
  flex: 0 0 auto;
}
.arrowLink .ln {
  position: relative;
  width: 2px;
  height: 100%;
  background: rgba(148, 163, 184, 0.22);
  flex: none;
}
.arrowLink.on .ln {
  background: linear-gradient(180deg, rgba(34, 211, 238, 0.1), var(--cy));
}
.arrowLink .ln::after {
  content: '';
  position: absolute;
  left: -2px;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--cy);
  box-shadow: 0 0 10px var(--cy);
  opacity: 0;
}
.arrowLink.on .ln::after {
  opacity: 1;
  animation: flowdot 1.15s linear infinite;
}
@keyframes flowdot {
  0% {
    top: 0;
  }
  100% {
    top: calc(100% - 6px);
  }
}
.arrowLink .txt {
  font-size: 12px;
  letter-spacing: 0.5px;
  color: var(--t3);
  font-family: var(--mono);
  padding: 3px 8px;
  border-radius: 4px;
  background: #f8fafc;
  border: 1px solid var(--line);
}

/* ============ 右栏 ============ */
.rscroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 10px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.rscroll > * {
  flex: 0 0 auto;
}
.rfoot {
  flex: none;
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 0 10px 10px;
}
.kbpanel {
  border-color: rgba(34, 197, 94, 0.22);
}
.panel {
  background: #ffffff;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 12px 14px;
  flex: none;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
}
.ptitle {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.ptitle .t {
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.3px;
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--t1);
}
.ptitle .t::before {
  content: '';
  width: 2px;
  height: 10px;
  border-radius: 2px;
  background: var(--cy);
  box-shadow: 0 0 8px var(--cy);
}
.ptitle .m {
  font-size: 12px;
  color: var(--t3);
  font-family: var(--mono);
}
.evGrid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 4px 8px;
}
.evItem {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  line-height: 1.35;
}
.evItem .k {
  font-size: 11.5px;
  color: var(--t3);
  font-family: var(--mono);
  letter-spacing: 0.4px;
}
.evItem .v {
  font-size: 13px;
  color: var(--t1);
  font-family: var(--mono);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.evItem .v.hi {
  color: #0e7490;
}
.evItem.cart .v {
  color: #92400e;
}
.evItem.cart.pulse .v {
  animation: cartPulse 1.1s ease-in-out 3;
}
@keyframes cartPulse {
  0%,
  100% {
    background: transparent;
  }
  50% {
    background: rgba(245, 158, 11, 0.28);
  }
}

/* 工作流画布 */
.flow {
  display: flex;
  flex-direction: column;
  gap: 0;
  padding: 2px 0;
}
.fnode {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 10px;
  border-radius: 6px;
  border: 1px solid var(--line);
  background: #f8fafc;
  font-size: 13px;
  transition: 0.25s;
  position: relative;
  color: var(--t1);
}
.fnode .fdot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--gray);
  flex: none;
}
.fnode .fcode {
  font-family: var(--mono);
  font-size: 12px;
  color: var(--t2);
}
.fnode .fname {
  flex: 1;
  color: var(--t1);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.fnode .fst {
  font-size: 12px;
  color: var(--t3);
  font-family: var(--mono);
}
.fnode.run {
  border-color: #06b6d4;
  background: #ecfeff;
  box-shadow: 0 0 0 1px rgba(6, 182, 212, 0.15);
}
.fnode.run .fdot {
  background: var(--cy);
  animation: pulse 1.1s infinite;
}
.fnode.run .fst {
  color: #0e7490;
}
.fnode.done {
  border-color: #34d399;
  background: #ecfdf5;
}
.fnode.done .fdot {
  background: var(--green);
}
.fnode.done .fst {
  color: #065f46;
}
.fnode.pause {
  border-color: #fbbf24;
  background: #fef3c7;
  box-shadow: 0 0 0 1px rgba(251, 191, 36, 0.2);
}
.fnode.pause .fdot {
  background: var(--orange);
}
.fnode.pause .fst {
  color: #92400e;
}
.fline {
  height: 9px;
  position: relative;
}
.fline::before {
  content: '';
  position: absolute;
  left: 14px;
  top: 0;
  bottom: 0;
  width: 1.5px;
  background: rgba(148, 163, 184, 0.22);
}
.fline.on::before {
  background: linear-gradient(180deg, var(--cy), rgba(34, 211, 238, 0.25));
}
.fline::after {
  content: '';
  position: absolute;
  left: 11.5px;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--cy);
  box-shadow: 0 0 8px var(--cy);
  opacity: 0;
  z-index: 2;
}
.fline.on::after {
  opacity: 1;
  animation: flowdot 1.1s linear infinite;
}

/* 消息流 */
.msglist {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 180px;
  overflow-y: auto;
  padding-right: 2px;
}
.msg {
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 9px 12px;
  background: #f8fafc;
  animation: fadeIn 0.35s ease both;
}
.msg.gate {
  border-color: #fbbf24;
  background: #fffbeb;
}
.msg.ok {
  border-color: #34d399;
  background: #ecfdf5;
}
@keyframes fadeIn {
  from {
    opacity: 0;
    transform: translateY(6px);
  }
  to {
    opacity: 1;
    transform: none;
  }
}
.mhead {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  flex-wrap: wrap;
}
.mf {
  color: #0e7490;
}
.mt {
  color: #1e40af;
}
.marrow {
  color: var(--t3);
}
.nh {
  margin-left: auto;
  font-family: var(--mono);
  font-size: 11px;
  padding: 2px 6px;
  border-radius: 4px;
  border: 1px solid #fbbf24;
  background: #fef3c7;
  color: #92400e;
}
.nh.off {
  border-color: var(--line);
  background: #f8fafc;
  color: var(--t3);
}
.mconcl {
  font-size: 13.5px;
  color: var(--t2);
  margin-top: 4px;
  line-height: 1.45;
}
.mfoot {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 4px;
  flex-wrap: wrap;
}
.mfoot .evc {
  font-size: 12px;
  padding: 2px 7px;
}
.mfoot .hash {
  font-size: 11px;
  margin-left: auto;
}

/* 人工闸门 */
.gateBox {
  background: #fffbeb;
  border: 1px solid #fbbf24;
  border-radius: 10px;
  padding: 10px 12px;
}
.gateRow {
  display: flex;
  align-items: center;
  gap: 8px;
}
.audit {
  flex: none;
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 12px;
  color: var(--t3);
}
.audit .v {
  font-family: var(--mono);
  font-size: 13px;
}
.audit.wait .v {
  color: var(--t3);
}
.audit.run .v {
  color: #0e7490;
}
.audit.done .v {
  color: #065f46;
}
.kbList {
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.kbempty {
  font-size: 13px;
  color: var(--t3);
  padding: 8px 0;
  text-align: center;
}
.kbItem {
  border: 1px dashed #34d399;
  border-radius: 6px;
  padding: 7px 10px;
  background: #ecfdf5;
  animation: fadeIn 0.4s ease both;
}
.kbItem .kbt {
  font-size: 13px;
  color: #065f46;
  display: flex;
  align-items: center;
  gap: 5px;
}
.kbItem .kbs {
  font-size: 12px;
  color: var(--t3);
  margin-top: 2px;
  font-family: var(--mono);
}

/* ============ 底部状态栏 ============ */
.as-statusbar {
  position: relative;
  z-index: 5;
  flex: none;
  height: 60px;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 0 16px;
  border-top: 1px solid var(--line);
  background: #ffffff;
}
.sb {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: none;
}
.sb .k {
  font-size: 11.5px;
  color: var(--t3);
  letter-spacing: 0.6px;
  font-family: var(--mono);
}
.sb .v {
  font-size: 14px;
  color: var(--t1);
  font-family: var(--mono);
  font-weight: 600;
}
.sb .v.cy {
  color: #0e7490;
}
.sb .v.gr {
  color: #065f46;
}
.sb .v.yl {
  color: #92400e;
}
.vdiv {
  width: 1px;
  height: 26px;
  background: var(--line);
  flex: none;
}
.narr {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 9px;
  border: 1px solid #a5f3fc;
  border-radius: 8px;
  background: #ecfeff;
  padding: 8px 12px;
}
.who {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  flex: none;
  display: grid;
  place-items: center;
  font-size: 12px;
  font-weight: 700;
  color: #fff;
  background: #0891b2;
}
.who[data-r='B'] {
  background: #2563eb;
  color: #fff;
}
.who[data-r='C'] {
  background: #d97706;
  color: #fff;
}
.who[data-r='D'] {
  background: #7c3aed;
  color: #fff;
}
.narr .txt {
  font-size: 14px;
  color: var(--t1);
  line-height: 1.4;
  min-width: 0;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  white-space: normal;
  animation: fadeIn 0.3s ease both;
}
.narr .mtag {
  font-family: var(--mono);
  font-size: 12px;
  color: var(--t3);
  flex: none;
}

/* ============ 弹窗 ============ */
.mask {
  position: fixed;
  inset: 0;
  z-index: 60;
  background: rgba(15, 23, 42, 0.4);
  backdrop-filter: blur(4px);
  display: grid;
  place-items: center;
  padding: 30px;
}
.modal {
  width: min(1100px, 94vw);
  height: 88vh;
  max-height: 88vh;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  background: #ffffff;
  border: 1px solid var(--line);
  border-radius: 12px;
  box-shadow: 0 20px 60px rgba(15, 23, 42, 0.15);
  animation: modalIn 0.26s cubic-bezier(0.2, 0.9, 0.3, 1.2) both;
}
@keyframes modalIn {
  from {
    opacity: 0;
    transform: translateY(18px) scale(0.97);
  }
  to {
    opacity: 1;
    transform: none;
  }
}
.mhead2 {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 18px;
  border-bottom: 1px solid var(--line);
  background: #f8fafc;
}
.mhead2 .code {
  font-size: 12px;
  padding: 3px 8px;
}
.mhead2 h3 {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  flex: 1;
  color: var(--t1);
}
.mhead2 .st {
  font-size: 13px;
  padding: 3px 10px;
  border-radius: 20px;
  border: 1px solid var(--line);
  color: var(--t2);
  background: #f8fafc;
}
.close {
  background: none;
  border: none;
  color: var(--t3);
  font-size: 22px;
  cursor: pointer;
  line-height: 1;
  padding: 2px 6px;
  border-radius: 6px;
}
.close:hover {
  color: var(--t1);
  background: #f1f5f9;
}
.mbody {
  padding: 14px 18px 18px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
/* 问答弹窗：仅保留问答框，置顶并充满、放大 */
.mhead2 { flex-shrink: 0; }
.qa-only { flex: 1; min-height: 0; overflow-y: auto; }
.qa-only .sec.coze { flex: 1; display: flex; flex-direction: column; min-height: 0; padding: 18px; }
.qa-only .coze-row { gap: 12px; flex-shrink: 0; }
.qa-only .coze-input { height: 54px; font-size: 16px; padding: 0 16px; }
.qa-only .coze-row .btn.primary { height: 54px; font-size: 16px; padding: 0 24px; }
.qa-only .coze-tip, .qa-only .coze-attached, .qa-only .coze-err { font-size: 14px; }
.qa-only .coze-reply { flex: 1; min-height: 360px; overflow-y: auto; font-size: 15px; padding: 16px 18px; }
.sec .sl {
  font-size: 12.5px;
  color: var(--t3);
  letter-spacing: 1px;
  font-family: var(--mono);
  margin-bottom: 5px;
}
.sec .sc {
  font-size: 14px;
  color: var(--t2);
  line-height: 1.6;
}
.sec .sc.warn {
  color: #92400e;
}
.sec.no .sc {
  color: #dc2626;
}
.two {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
pre.json {
  margin: 0;
  font-family: var(--mono);
  font-size: 13px;
  line-height: 1.6;
  color: #0e7490;
  background: #f8fafc;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 10px 12px;
  overflow-x: auto;
  white-space: pre;
}
.mrow2 {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.mnote {
  font-size: 13px;
  color: var(--t3);
  font-family: var(--mono);
}

/* ============ 扣子（Coze）调用 ============ */
.sec.coze {
  border: 1px solid #a5f3fc;
  background: #f0fdfa;
  border-radius: 8px;
  padding: 10px 12px;
}
.coze-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.coze-input {
  flex: 1;
  min-width: 0;
  height: 36px;
  padding: 0 12px;
  border-radius: 6px;
  border: 1px solid var(--line);
  background: #ffffff;
  color: var(--t1);
  font-size: 14px;
  font-family: inherit;
  outline: none;
}
.coze-input:focus {
  border-color: #06b6d4;
  box-shadow: 0 0 0 2px rgba(6, 182, 212, 0.15);
}
.store-row {
  margin-bottom: 8px;
  font-size: 13px;
}
.store-row a {
  color: #0e7490;
  text-decoration: none;
  font-weight: 600;
}
.store-row a:hover {
  text-decoration: underline;
}
.coze-tip {
  margin-top: 7px;
  font-size: 13px;
  color: #92400e;
  line-height: 1.5;
}
.coze-attached {
  margin-top: 8px;
  font-size: 13px;
  color: #0e7490;
  line-height: 1.5;
  word-break: break-all;
}
.coze-reply {
  margin-top: 8px;
  font-size: 14px;
  color: var(--t1);
  line-height: 1.6;
  white-space: pre-wrap;
  background: #f8fafc;
  border: 1px solid #34d399;
  border-radius: 6px;
  padding: 10px 12px;
}
.coze-err {
  margin-top: 8px;
  font-size: 13px;
  color: #dc2626;
  line-height: 1.5;
}
</style>
