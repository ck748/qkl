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
              <div class="io">
                <b>IN</b><span>{{ a.input }}</span>
              </div>
              <div class="io">
                <b>OUT</b><span>{{ a.output }}</span>
              </div>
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
              :class="{ hot: hotId === a.id, soon: a.soon }"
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
            <div class="io">
              <b>IN</b><span>{{ a.input }}</span>
            </div>
            <div class="io">
              <b>OUT</b><span>{{ a.output }}</span>
            </div>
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
        <div class="mbody">
          <div class="sec" v-if="detail.soon">
            <div class="sl">STATUS</div>
            <div class="sc warn">即将上线，不参与主流程。能力已定义，等待接入生产环境后启用。</div>
          </div>
          <div class="two">
            <div class="sec">
              <div class="sl">做什么 / DUTY</div>
              <div class="sc">{{ detail.duty }}</div>
            </div>
            <div class="sec no">
              <div class="sl">不做什么 / BOUNDARY</div>
              <div class="sc">{{ detail.notDo }}</div>
            </div>
          </div>
          <div class="two">
            <div class="sec">
              <div class="sl">输入 JSON / INPUT</div>
              <pre class="json">{{ pretty(detail.inJSON) }}</pre>
            </div>
            <div class="sec">
              <div class="sl">输出 JSON / OUTPUT</div>
              <pre class="json">{{ pretty(detail.outJSON) }}</pre>
            </div>
          </div>
          <div class="sec">
            <div class="sl">证据引用 / EVIDENCE</div>
            <div class="mrow2">
              <span class="evc" v-for="e in evidenceList(detail)" :key="e">{{ e }}</span>
            </div>
          </div>
          <div class="two">
            <div class="sec">
              <div class="sl">审计哈希 / AUDIT_HASH</div>
              <div class="mnote">{{ detail.audit }}</div>
            </div>
            <div class="sec">
              <div class="sl">调用角色 / CALLER</div>
              <div class="mnote">{{ detail.caller }}{{ detail.gate ? ' · 部署/执行前需人工确认' : ' · 无需人工闸门' }}</div>
            </div>
          </div>

          <!-- 扣子（Coze）调用入口 -->
          <div class="sec coze">
            <div class="sl">扣子（Coze）调用 / COZE API</div>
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

// 智能体清单：工程助手区（E1 智能合约 / E3 跨链同步 / E4 接口联调 / E5 硬件点位采集）/ B1-B4 生产业务 / X1-X3 扩展
const AGENTS = [
  { id: 'E4', grp: '集成', name: '接口联调助手', owner: '系统集成工程师',
    duty: '前后端接口字段映射、联调日志定位、报错建议',
    input: '接口文档＋日志＋报错', output: '字段映射、联调建议、问题定位',
    evidence: '接口文档、联调日志', gate: false, notDo: '不自动改生产代码', soon: false,
    inJSON: { api: '/defect/report', log: 'integ-2026-0618.log', error: '字段 imageHash 缺失' },
    outJSON: { mapping: { image_hash: 'imageHash', tx_hash: 'txHash' }, suggestion: '补字段并统一驼峰命名', locate: 'DefectController#report L142' },
    audit: '0x4b17…8e2f', caller: '系统集成工程师 / D' },

  { id: 'X1', grp: '集成', name: '项目打包检查智能体', owner: '系统集成工程师',
    duty: '检查依赖、配置、构建产物、部署清单、回滚',
    input: '项目资料、package.json、pom.xml、构建/部署日志', output: 'checks、blocking、warnings、commands、checklist、missing',
    evidence: '依赖清单、构建产物', gate: false, notDo: '不执行部署', soon: false,
    inJSON: { deps: 'requirements.txt', build: 'dist/', manifest: 'deploy.yaml' },
    outJSON: { checks: ['依赖完整', '配置一致'], blocking: [], warnings: ['dist 未压缩'], commands: ['mvn -q clean package'], checklist: ['回滚脚本已归档'], missing: [] },
    audit: '0x——', caller: '系统集成工程师 / D' },

  { id: 'E1', grp: '区块链', name: '智能合约开发智能体', owner: '区块链工程师',
    duty: '生成、扫描并复核 FISCO BCOS 2.9.2 / Solidity 0.6.x 合约；固定演示',
    input: '业务需求、固定提示词、合约源码、diff、业务规则', output: '合约源码/固定合约；漏洞列表、风险等级、整改建议、复核结论',
    evidence: 'SmartLlama 扫描报告、整改 diff', gate: true, notDo: '不自动部署、不替代人改', soon: false,
    inJSON: { contract_source: 'AxleTrace.sol', biz_rules: ['缺陷事件不可篡改', '跨链同步需双签'], diff: 'fix/onlyOperator.patch', rules: 'SmartLlama rule-set v3' },
    outJSON: { vulns: [{ id: 'V-01', level: '中', desc: '事件写入缺少权限校验' }], risk_level: '中', advice: '增加 onlyOperator 修饰符', evidence_ref: 'SmartLlama-2026-0618-09', review: { conclusion: '剩余风险低', remain_risk: 1, deploy_allowed: true } },
    audit: '0x7a3f…e41c', caller: '区块链工程师 / B' },

  { id: 'E3', grp: '区块链', name: '跨链同步助手', owner: '区块链工程师 / 系统集成工程师',
    duty: 'WeCross 同步脚本建议、同步状态检查、双链一致性诊断',
    input: '交易哈希＋链配置', output: '同步脚本建议、同步状态、异常诊断',
    evidence: 'WeCross 日志、双链状态', gate: true, notDo: '不自动放行跨链', soon: false,
    inJSON: { tx_hash: '0xTX20260001', chains: ['private', 'alliance'] },
    outJSON: { sync_script: 'wecross sync --resource axle.defect --tx 0xTX20260001', status: 'synced', consistency: { private: 1287, alliance: 2045 } },
    audit: '0x5d31…f2a9', caller: '区块链工程师 / B' },

  { id: 'X2', grp: '区块链', name: '链上证据查询智能体', owner: '区块链工程师',
    duty: '按事件/半轴/交易哈希查询存证、跨链、审计证据',
    input: 'eventId、axleId、txHash、imageHash', output: 'chain_evidence、evidence、missing、limitations、handoff',
    evidence: '私有链、联盟链、审计链', gate: false, notDo: '不写入链上数据', soon: false,
    inJSON: { eventId: 'AXLE-2026-001', axleId: 'halfshaft-2026-001', txHash: '0xTX20260001', imageHash: '0xIMG0231A9F3' },
    outJSON: { chain_evidence: { block: 1287, tx: '0xTX20260001' }, evidence: ['存证记录', '跨链记录'], missing: [], limitations: ['仅查已上链数据'], handoff: 'B2 可信溯源' },
    audit: '0x——', caller: '区块链工程师 / B' },

  { id: 'E5', grp: '安全', name: '硬件点位采集助手', owner: '安全生产工程师',
    duty: '小车到达点位等硬件信息采集入库与前端显示',
    input: '设备协议＋点位配置', output: '采集接口建议、入库结构、前端字段',
    evidence: '硬件采集日志、点位表', gate: false, notDo: '不判断缺陷，只保证物理上下文可信采集', soon: false,
    inJSON: { protocol: 'MQTT', points: ['P-07 划痕区'] },
    outJSON: { api: '/cart/position', struct: { cart: 'AGV-02', point: 'P-07', ts: '2026-06-18 10:32:41' }, frontend: ['点位徽标', '采集时间戳'] },
    audit: '0x9e02…5c3d', caller: '安全生产工程师 / C' },

  { id: 'X3', grp: '扩展', name: '案例复盘与生产优化智能体', owner: '生产业务 / 管理层',
    duty: '真实案例频次分析、根因假设、整改建议、知识库回写建议',
    input: '真实历史案例、时间范围、工位/产线、缺陷类型', output: 'findings、rootCauseHypotheses、improvementActions、kbWritebackSuggestions',
    evidence: '知识库、工单记录', gate: false, notDo: '不直接修改工艺参数', soon: false,
    inJSON: { cases: 'KB-*', period: '2026Q2', station: 'A 线', defect_type: '划痕' },
    outJSON: { findings: ['划痕集中于 P-07 点位'], rootCauseHypotheses: ['夹具定位偏差'], improvementActions: ['增加定位销'], kbWritebackSuggestions: ['KB-2026-002'] },
    audit: '0x——', caller: '生产业务 / 管理层' },

  { id: 'B1', grp: 'business', name: '质量诊断智能体', owner: '生产业务 / 质检',
    duty: '判断划痕缺陷风险等级和是否需人工复核',
    input: '缺陷类别＋图片编号', output: '风险等级、复核建议、证据引用',
    evidence: 'IMG-0231、缺陷类别“划痕”', gate: true, notDo: '不直接放行', soon: false, biz: true,
    inJSON: { defect_type: '划痕', image_no: 'IMG-0231' },
    outJSON: { risk_level: '中', need_human: true, evidence: ['IMG-0231'] },
    audit: '0x7a3f…e41c', caller: '质检员 / A' },

  { id: 'B2', grp: 'business', name: '可信溯源智能体', owner: '生产业务 / 上下游',
    duty: '核验链上存证与跨链同步完整性',
    input: '块高＋交易哈希＋图片哈希＋跨链状态', output: '证据完整性结论',
    evidence: '私有链 #1287、0xTX20260001、WeCross synced', gate: false, notDo: '不生成处置', soon: false, biz: true,
    inJSON: { block: 1287, tx: '0xTX20260001', image_hash: '0xIMG0231A9F3', cross: 'synced' },
    outJSON: { integrity: '完整', anchor: 'height#1287', cross_verified: true },
    audit: '0x2c88…9b07', caller: '区块链工程师 / B' },

  { id: 'B3', grp: 'business', name: '安全合规智能体', owner: '安全生产 / 业务',
    duty: '判断是否触发安全整改或人工复核闸门',
    input: 'SmartLlama 结果＋历史案例＋缺陷风险', output: '合规结论、闸门建议',
    evidence: 'SmartLlama 合规报告、历史事故知识库', gate: true, notDo: '不自动整改', soon: false, biz: true,
    inJSON: { smartllama: '合规报告 / 风险 中', cases: 3, defect_risk: '中' },
    outJSON: { conclusion: '触发人工复核闸门', gate: 'B4 执行前人工确认' },
    audit: '0x5d31…f2a9', caller: '安全生产工程师 / C' },

  { id: 'B4', grp: 'business', name: '处置调度智能体', owner: '生产业务 / 调度',
    duty: '生成工单、通知上下游、知识库回写建议',
    input: 'B1/B2/B3 输出＋小车点位', output: '工单号、处置建议、回写条目',
    evidence: '点位 P-07、工单 WO-2026-001', gate: true, notDo: '不跳过人工确认', soon: false, biz: true,
    inJSON: { b1_risk: '中', b2_integrity: '完整', b3_gate: true, cart: 'P-07' },
    outJSON: { work_order: 'WO-2026-001', notify: ['质检组', '产线 A', '工艺组'], kb: 'KB-2026-001' },
    audit: '0x9e02…5c3d', caller: '生产业务 / 调度 · 人工确认' },

  { id: 'C1', grp: '协同', name: '协同分析助手', owner: '生产业务 / 协同编排',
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
  --bg: #0b1220;
  --card: #111c2e;
  --line: rgba(148, 163, 184, 0.25);
  --cy: #22d3ee;
  --blue: #3b82f6;
  --orange: #f59e0b;
  --green: #22c55e;
  --yellow: #facc15;
  --red: #ef4444;
  --gray: #64748b;
  --t1: #e6edf7;
  --t2: #94a3b8;
  --t3: #64748b;
  --mono: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;

  position: relative;
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  color: var(--t1);
  font-family: -apple-system, BlinkMacSystemFont, 'PingFang SC', 'Microsoft YaHei', 'Segoe UI', sans-serif;
  background:
    radial-gradient(1100px 560px at 12% -12%, rgba(34, 211, 238, 0.1), transparent 62%),
    radial-gradient(900px 520px at 92% -6%, rgba(59, 130, 246, 0.1), transparent 60%),
    var(--bg);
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
  background-image: linear-gradient(rgba(148, 163, 184, 0.055) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.055) 1px, transparent 1px);
  background-size: 44px 44px;
  -webkit-mask-image: radial-gradient(ellipse at 50% 30%, #000 40%, transparent 85%);
  mask-image: radial-gradient(ellipse at 50% 30%, #000 40%, transparent 85%);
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
  background: linear-gradient(180deg, rgba(17, 28, 46, 0.92), rgba(11, 18, 32, 0.72));
  border-bottom: 1px solid var(--line);
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.35);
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
  background: conic-gradient(from 210deg, #22d3ee, #3b82f6, #0ea5b7, #22d3ee);
  box-shadow: 0 0 18px rgba(34, 211, 238, 0.45), inset 0 0 12px rgba(255, 255, 255, 0.25);
  position: relative;
}
.logo::after {
  content: '';
  position: absolute;
  inset: 9px;
  border-radius: 5px;
  background: rgba(11, 18, 32, 0.86);
  box-shadow: inset 0 0 8px rgba(34, 211, 238, 0.5);
}
.brand h1 {
  margin: 0;
  font-size: 15.5px;
  font-weight: 600;
  letter-spacing: 0.3px;
  line-height: 1.2;
  white-space: nowrap;
  color: var(--t1);
}
.brand small {
  display: block;
  font-size: 9.5px;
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
  font-size: 11.5px;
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
  font-size: 9.5px;
  color: var(--t3);
  letter-spacing: 0.5px;
}
.progNum {
  font-family: var(--mono);
  font-size: 12px;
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
  padding: 3.5px 7px;
  border-radius: 20px;
  font-size: 10.5px;
  color: var(--t2);
  border: 1px solid var(--line);
  background: rgba(148, 163, 184, 0.06);
  white-space: nowrap;
}
.lg b {
  width: 15px;
  height: 15px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  font-size: 9.5px;
  font-weight: 700;
  color: #0b1220;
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
  background: rgba(148, 163, 184, 0.08);
  color: var(--t1);
  padding: 6px 11px;
  border-radius: 9px;
  font-size: 12px;
  cursor: pointer;
  transition: 0.18s;
  white-space: nowrap;
  font-family: inherit;
}
.btn:hover {
  background: rgba(148, 163, 184, 0.16);
  border-color: rgba(148, 163, 184, 0.45);
}
.btn.primary {
  background: linear-gradient(180deg, rgba(34, 211, 238, 0.22), rgba(34, 211, 238, 0.08));
  border-color: rgba(34, 211, 238, 0.55);
  color: #a5f3fc;
  box-shadow: 0 0 16px rgba(34, 211, 238, 0.25);
}
.btn.primary:hover {
  background: rgba(34, 211, 238, 0.3);
}
.btn.go {
  background: linear-gradient(180deg, rgba(59, 130, 246, 0.28), rgba(59, 130, 246, 0.1));
  border-color: rgba(59, 130, 246, 0.6);
  color: #bfdbfe;
  box-shadow: 0 0 16px rgba(59, 130, 246, 0.25);
}
.btn:disabled {
  opacity: 0.38;
  cursor: not-allowed;
  box-shadow: none;
}
.btn.gate {
  flex: 1;
  background: linear-gradient(180deg, rgba(250, 204, 21, 0.24), rgba(245, 158, 11, 0.1));
  border-color: rgba(250, 204, 21, 0.6);
  color: #fde68a;
  font-weight: 600;
  letter-spacing: 0.5px;
}
.btn.gate:not(:disabled) {
  box-shadow: 0 0 20px rgba(250, 204, 21, 0.35);
  animation: gateBreath 2s ease-in-out infinite;
}
@keyframes gateBreath {
  0%,
  100% {
    box-shadow: 0 0 14px rgba(250, 204, 21, 0.25);
  }
  50% {
    box-shadow: 0 0 26px rgba(250, 204, 21, 0.55);
  }
}

/* ============ 主体三栏 ============ */
.as-main {
  position: relative;
  z-index: 2;
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 318px minmax(0, 1fr) 462px;
  gap: 12px;
  padding: 12px 14px;
}
.col {
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: rgba(17, 28, 46, 0.55);
  border: 1px solid var(--line);
  border-radius: 14px;
  backdrop-filter: blur(4px);
  box-shadow: 0 12px 34px rgba(0, 0, 0, 0.28), inset 0 1px 0 rgba(255, 255, 255, 0.03);
}
.colhead {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 9px 12px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.14);
}
.colhead .t {
  font-size: 12.5px;
  font-weight: 600;
  letter-spacing: 1px;
  display: flex;
  align-items: center;
  gap: 7px;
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
  font-size: 10.5px;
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
  background: rgba(148, 163, 184, 0.28);
  border-radius: 4px;
}

/* ============ 卡片 ============ */
.card {
  position: relative;
  flex: 0 0 auto;
  background: var(--card);
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 8px 9px;
  cursor: pointer;
  transition: transform 0.18s, border-color 0.18s, box-shadow 0.18s;
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.25);
}
.card:hover {
  transform: translateY(-2px);
  border-color: rgba(34, 211, 238, 0.5);
  box-shadow: 0 8px 22px rgba(0, 0, 0, 0.4), 0 0 0 1px rgba(34, 211, 238, 0.18);
}
.card.hot {
  border-color: rgba(34, 211, 238, 0.75);
  box-shadow: 0 0 0 1px rgba(34, 211, 238, 0.35), 0 0 24px rgba(34, 211, 238, 0.25);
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
  font-size: 10.5px;
  font-weight: 700;
  color: #0b1220;
  background: linear-gradient(180deg, #67e8f9, #22d3ee);
  padding: 1px 5px;
  border-radius: 5px;
  flex: none;
  letter-spacing: 0.5px;
}
.code.blue {
  background: linear-gradient(180deg, #93c5fd, #3b82f6);
  color: #04122b;
}
.code.orange {
  background: linear-gradient(180deg, #fcd34d, #f59e0b);
}
.code.gray {
  background: rgba(148, 163, 184, 0.35);
  color: #233;
}
.cname {
  font-size: 12.5px;
  font-weight: 600;
  flex: 1;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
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
  font-size: 10px;
  padding: 1.5px 6px;
  border-radius: 5px;
  color: var(--t2);
  border: 1px solid rgba(148, 163, 184, 0.22);
  background: rgba(148, 163, 184, 0.07);
  white-space: nowrap;
}
.tag.gate {
  color: #fde68a;
  border-color: rgba(250, 204, 21, 0.45);
  background: rgba(250, 204, 21, 0.12);
}
.duty {
  font-size: 10.5px;
  color: var(--t2);
  line-height: 1.4;
  margin-top: 3px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.io {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 3px;
  font-size: 10px;
  color: var(--t3);
  white-space: nowrap;
  overflow: hidden;
}
.io b {
  color: var(--t2);
  font-weight: 500;
  font-family: var(--mono);
  font-size: 9.5px;
  border: 1px solid rgba(148, 163, 184, 0.2);
  border-radius: 4px;
  padding: 0 3px;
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
  font-size: 10px;
  color: #a5f3fc;
  font-family: var(--mono);
  background: rgba(34, 211, 238, 0.08);
  border: 1px solid rgba(34, 211, 238, 0.25);
  border-radius: 5px;
  padding: 1.5px 6px;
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
  font-size: 10.5px;
  color: var(--t2);
  letter-spacing: 1px;
  margin: 2px 2px 6px;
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
  font-size: 9.5px;
}

/* ============ 中栏业务卡 ============ */
.biztop {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.biztop .lt {
  font-size: 11px;
  color: var(--t2);
  display: flex;
  align-items: center;
  gap: 6px;
}
.chipmini {
  font-family: var(--mono);
  font-size: 9.5px;
  color: #a5f3fc;
  border: 1px solid rgba(34, 211, 238, 0.28);
  background: rgba(34, 211, 238, 0.08);
  border-radius: 5px;
  padding: 1px 5px;
}
.chipmini.live {
  color: #bbf7d0;
  border-color: rgba(34, 197, 94, 0.4);
  background: rgba(34, 197, 94, 0.1);
}
.chipmini.demo {
  color: #fde68a;
  border-color: rgba(250, 204, 21, 0.4);
  background: rgba(250, 204, 21, 0.1);
}
.chipmini.part {
  color: #bfdbfe;
  border-color: rgba(59, 130, 246, 0.4);
  background: rgba(59, 130, 246, 0.1);
}
.bcard {
  flex: 0 0 auto;
  background: var(--card);
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 13px;
  cursor: pointer;
  position: relative;
  overflow: hidden;
  transition: transform 0.18s, border-color 0.18s, box-shadow 0.18s;
}
.bcard::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 3px;
  background: linear-gradient(180deg, #3b82f6, #22d3ee);
  opacity: 0.55;
}
.bcard:hover {
  transform: translateY(-2px);
  border-color: rgba(34, 211, 238, 0.5);
  box-shadow: 0 10px 26px rgba(0, 0, 0, 0.4);
}
.bcard.hot {
  border-color: rgba(34, 211, 238, 0.8);
  box-shadow: 0 0 0 1px rgba(34, 211, 238, 0.4), 0 0 26px rgba(34, 211, 238, 0.28);
}
.bcard.hot::before {
  opacity: 1;
  box-shadow: 0 0 14px var(--cy);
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
  font-size: 11px;
  padding: 3px 7px;
}
.bhead .bn {
  font-size: 14px;
  font-weight: 600;
  flex: 1;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.stat {
  font-size: 9.5px;
  padding: 1.5px 7px;
  border-radius: 20px;
  white-space: nowrap;
  flex: none;
  border: 1px solid rgba(148, 163, 184, 0.28);
  background: rgba(148, 163, 184, 0.1);
  color: var(--t2);
}
.stat.running {
  color: #a5f3fc;
  border-color: rgba(34, 211, 238, 0.55);
  background: rgba(34, 211, 238, 0.14);
  box-shadow: 0 0 12px rgba(34, 211, 238, 0.28);
}
.stat.done {
  color: #bbf7d0;
  border-color: rgba(34, 197, 94, 0.5);
  background: rgba(34, 197, 94, 0.13);
}
.stat.pause {
  color: #fde68a;
  border-color: rgba(250, 204, 21, 0.6);
  background: rgba(250, 204, 21, 0.15);
  box-shadow: 0 0 12px rgba(250, 204, 21, 0.25);
}
.stat.ready {
  color: #bfdbfe;
  border-color: rgba(59, 130, 246, 0.45);
  background: rgba(59, 130, 246, 0.12);
}
.stat.soon {
  color: var(--t3);
}
.bduty {
  font-size: 11.5px;
  color: #cbd5e1;
  line-height: 1.5;
  margin-top: 9px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.ow {
  font-size: 9.5px;
  color: #93c5fd;
  border: 1px solid rgba(59, 130, 246, 0.3);
  background: rgba(59, 130, 246, 0.1);
  border-radius: 5px;
  padding: 0 5px;
  margin-right: 6px;
  font-family: var(--mono);
}
.bkv {
  display: grid;
  grid-template-columns: 44px 1fr;
  gap: 2px 8px;
  margin-top: 5px;
  font-size: 10.8px;
}
.bkv .k {
  color: var(--t3);
  font-family: var(--mono);
  font-size: 10px;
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
  gap: 5px;
  margin-top: 11px;
  flex-wrap: nowrap;
  overflow: hidden;
}
.bfoot .evc,
.bfoot .tag {
  flex: none;
}
.hash {
  font-family: var(--mono);
  font-size: 9.5px;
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
  font-size: 9.5px;
  letter-spacing: 0.5px;
  color: var(--t3);
  font-family: var(--mono);
  padding: 1px 6px;
  border-radius: 4px;
  background: rgba(148, 163, 184, 0.06);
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
  background: rgba(17, 28, 46, 0.9);
  border: 1px solid var(--line);
  border-radius: 11px;
  padding: 8px 10px;
  flex: none;
}
.ptitle {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}
.ptitle .t {
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 0.8px;
  display: flex;
  align-items: center;
  gap: 6px;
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
  font-size: 9.5px;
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
  font-size: 9px;
  color: var(--t3);
  font-family: var(--mono);
  letter-spacing: 0.4px;
}
.evItem .v {
  font-size: 10px;
  color: #cbd5e1;
  font-family: var(--mono);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.evItem .v.hi {
  color: #a5f3fc;
}
.evItem.cart .v {
  color: #fde68a;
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
  padding: 4.5px 8px;
  border-radius: 7px;
  border: 1px solid rgba(148, 163, 184, 0.2);
  background: rgba(148, 163, 184, 0.05);
  font-size: 11px;
  transition: 0.25s;
  position: relative;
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
  font-size: 10px;
  color: var(--t2);
}
.fnode .fname {
  flex: 1;
  color: var(--t2);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.fnode .fst {
  font-size: 9.5px;
  color: var(--t3);
  font-family: var(--mono);
}
.fnode.run {
  border-color: rgba(34, 211, 238, 0.6);
  background: rgba(34, 211, 238, 0.1);
  box-shadow: 0 0 16px rgba(34, 211, 238, 0.22);
}
.fnode.run .fdot {
  background: var(--cy);
  box-shadow: 0 0 9px var(--cy);
  animation: pulse 1.1s infinite;
}
.fnode.run .fst {
  color: #a5f3fc;
}
.fnode.done {
  border-color: rgba(34, 197, 94, 0.45);
  background: rgba(34, 197, 94, 0.09);
}
.fnode.done .fdot {
  background: var(--green);
  box-shadow: 0 0 9px var(--green);
}
.fnode.done .fst {
  color: #bbf7d0;
}
.fnode.pause {
  border-color: rgba(250, 204, 21, 0.65);
  background: rgba(250, 204, 21, 0.12);
  box-shadow: 0 0 16px rgba(250, 204, 21, 0.2);
}
.fnode.pause .fdot {
  background: var(--yellow);
  box-shadow: 0 0 9px var(--yellow);
}
.fnode.pause .fst {
  color: #fde68a;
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
  max-height: 126px;
  overflow-y: auto;
  padding-right: 2px;
}
.msg {
  border: 1px solid rgba(148, 163, 184, 0.2);
  border-radius: 9px;
  padding: 6px 8px;
  background: rgba(148, 163, 184, 0.045);
  animation: fadeIn 0.35s ease both;
}
.msg.gate {
  border-color: rgba(250, 204, 21, 0.4);
  background: rgba(250, 204, 21, 0.07);
}
.msg.ok {
  border-color: rgba(34, 197, 94, 0.4);
  background: rgba(34, 197, 94, 0.07);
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
  font-size: 9.8px;
  flex-wrap: wrap;
}
.mf {
  color: #a5f3fc;
}
.mt {
  color: #bfdbfe;
}
.marrow {
  color: var(--t3);
}
.nh {
  margin-left: auto;
  font-family: var(--mono);
  font-size: 9px;
  padding: 1px 5px;
  border-radius: 4px;
  border: 1px solid rgba(250, 204, 21, 0.45);
  background: rgba(250, 204, 21, 0.12);
  color: #fde68a;
}
.nh.off {
  border-color: rgba(148, 163, 184, 0.25);
  background: rgba(148, 163, 184, 0.08);
  color: var(--t3);
}
.mconcl {
  font-size: 11px;
  color: #cbd5e1;
  margin-top: 3px;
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
  font-size: 9.2px;
  padding: 1px 5px;
}
.mfoot .hash {
  font-size: 9px;
  margin-left: auto;
}

/* 人工闸门 */
.gateBox {
  background: rgba(17, 28, 46, 0.9);
  border: 1px solid rgba(250, 204, 21, 0.28);
  border-radius: 12px;
  padding: 9px 10px;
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
  font-size: 9.5px;
  color: var(--t3);
}
.audit .v {
  font-family: var(--mono);
  font-size: 10px;
}
.audit.wait .v {
  color: var(--t3);
}
.audit.run .v {
  color: #a5f3fc;
}
.audit.done .v {
  color: #bbf7d0;
}
.kbList {
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.kbempty {
  font-size: 10.5px;
  color: var(--t3);
  padding: 6px 0;
  text-align: center;
}
.kbItem {
  border: 1px dashed rgba(34, 197, 94, 0.4);
  border-radius: 8px;
  padding: 5px 7px;
  background: rgba(34, 197, 94, 0.07);
  animation: fadeIn 0.4s ease both;
}
.kbItem .kbt {
  font-size: 10.5px;
  color: #bbf7d0;
  display: flex;
  align-items: center;
  gap: 5px;
}
.kbItem .kbs {
  font-size: 9.5px;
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
  background: linear-gradient(180deg, rgba(11, 18, 32, 0.7), rgba(17, 28, 46, 0.95));
}
.sb {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: none;
}
.sb .k {
  font-size: 9px;
  color: var(--t3);
  letter-spacing: 0.6px;
  font-family: var(--mono);
}
.sb .v {
  font-size: 11.5px;
  color: #cbd5e1;
  font-family: var(--mono);
}
.sb .v.cy {
  color: #a5f3fc;
}
.sb .v.gr {
  color: #bbf7d0;
}
.sb .v.yl {
  color: #fde68a;
}
.vdiv {
  width: 1px;
  height: 26px;
  background: rgba(148, 163, 184, 0.2);
  flex: none;
}
.narr {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 9px;
  border: 1px solid rgba(34, 211, 238, 0.25);
  border-radius: 10px;
  background: linear-gradient(90deg, rgba(34, 211, 238, 0.1), rgba(59, 130, 246, 0.06));
  padding: 7px 11px;
}
.who {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  flex: none;
  display: grid;
  place-items: center;
  font-size: 11px;
  font-weight: 700;
  color: #0b1220;
  background: #22d3ee;
  box-shadow: 0 0 12px rgba(34, 211, 238, 0.5);
}
.who[data-r='B'] {
  background: #3b82f6;
  color: #fff;
  box-shadow: 0 0 12px rgba(59, 130, 246, 0.5);
}
.who[data-r='C'] {
  background: #f59e0b;
}
.who[data-r='D'] {
  background: #a78bfa;
}
.narr .txt {
  font-size: 12px;
  color: #cbd5e1;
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
  font-size: 9px;
  color: var(--t3);
  flex: none;
}

/* ============ 弹窗 ============ */
.mask {
  position: fixed;
  inset: 0;
  z-index: 60;
  background: rgba(4, 9, 18, 0.72);
  backdrop-filter: blur(6px);
  display: grid;
  place-items: center;
  padding: 30px;
}
.modal {
  width: min(780px, 94vw);
  max-height: 86vh;
  overflow-y: auto;
  background: linear-gradient(180deg, #101b2c, #0d1524);
  border: 1px solid rgba(34, 211, 238, 0.32);
  border-radius: 16px;
  box-shadow: 0 30px 80px rgba(0, 0, 0, 0.7), 0 0 60px rgba(34, 211, 238, 0.1);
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
}
.mhead2 .code {
  font-size: 12px;
  padding: 3px 8px;
}
.mhead2 h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  flex: 1;
  color: var(--t1);
}
.mhead2 .st {
  font-size: 11px;
  padding: 3px 10px;
  border-radius: 20px;
  border: 1px solid rgba(148, 163, 184, 0.3);
  color: var(--t2);
}
.close {
  background: none;
  border: none;
  color: var(--t3);
  font-size: 20px;
  cursor: pointer;
  line-height: 1;
  padding: 2px 6px;
  border-radius: 6px;
}
.close:hover {
  color: var(--t1);
  background: rgba(148, 163, 184, 0.12);
}
.mbody {
  padding: 14px 18px 18px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.sec .sl {
  font-size: 10.5px;
  color: var(--t3);
  letter-spacing: 1px;
  font-family: var(--mono);
  margin-bottom: 5px;
}
.sec .sc {
  font-size: 12px;
  color: #cbd5e1;
  line-height: 1.6;
}
.sec .sc.warn {
  color: #fde68a;
}
.sec.no .sc {
  color: #fca5a5;
}
.two {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
pre.json {
  margin: 0;
  font-family: var(--mono);
  font-size: 11px;
  line-height: 1.6;
  color: #a5f3fc;
  background: rgba(2, 6, 14, 0.75);
  border: 1px solid rgba(148, 163, 184, 0.2);
  border-radius: 9px;
  padding: 9px 11px;
  overflow-x: auto;
  white-space: pre;
}
.mrow2 {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.mnote {
  font-size: 10.5px;
  color: var(--t3);
  font-family: var(--mono);
}

/* ============ 扣子（Coze）调用 ============ */
.sec.coze {
  border: 1px solid rgba(34, 211, 238, 0.22);
  background: rgba(34, 211, 238, 0.05);
  border-radius: 11px;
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
  height: 32px;
  padding: 0 10px;
  border-radius: 8px;
  border: 1px solid rgba(148, 163, 184, 0.3);
  background: rgba(2, 6, 14, 0.6);
  color: var(--t1);
  font-size: 12px;
  font-family: inherit;
  outline: none;
}
.coze-input:focus {
  border-color: rgba(34, 211, 238, 0.6);
  box-shadow: 0 0 0 2px rgba(34, 211, 238, 0.15);
}
.coze-tip {
  margin-top: 7px;
  font-size: 10.5px;
  color: #fde68a;
  line-height: 1.5;
}
.coze-attached {
  margin-top: 8px;
  font-size: 10.5px;
  color: #67e8f9;
  line-height: 1.5;
  word-break: break-all;
}
.coze-reply {
  margin-top: 8px;
  font-size: 12px;
  color: #cbd5e1;
  line-height: 1.6;
  white-space: pre-wrap;
  background: rgba(2, 6, 14, 0.6);
  border: 1px solid rgba(34, 197, 94, 0.3);
  border-radius: 8px;
  padding: 8px 10px;
}
.coze-err {
  margin-top: 8px;
  font-size: 11px;
  color: #fca5a5;
  line-height: 1.5;
}
</style>
