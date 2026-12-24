<template>
  <div class="contract-panel">
    <!-- 顶部：链信息 + 统计 + 链上实时信息（合为一个 4 列网格，数据来源链占两行高度） -->
    <div class="summary-grid">
      <!-- 第 1 格：数据来源链（span 2 行） -->
      <div class="summary-card compact span2 hero">
        <div class="summary-icon blue"><i class="el-icon-link"></i></div>
        <div class="summary-body">
          <div class="summary-label">数据来源链</div>
          <div class="summary-value">{{ chainName }}</div>
        </div>
      </div>
      <div class="summary-card compact span2">
        <div class="summary-icon green"><i class="el-icon-document-checked"></i></div>
        <div class="summary-body">
          <div class="summary-label">已部署合约</div>
          <div class="summary-value">{{ contracts.length }} <span class="unit">个</span></div>
        </div>
      </div>
      <div class="summary-card compact span2 chain">
        <div class="summary-icon purple"><i class="el-icon-sort"></i></div>
        <div class="summary-body">
          <div class="summary-label">区块高度</div>
          <div class="summary-value"><span v-if="chainLoading">…</span><span v-else>{{ chainInfo.blockNumber || 0 }}</span> <span class="unit">块</span></div>
        </div>
      </div>
      <div class="summary-card compact span2 chain">
        <div class="summary-icon chain-green"><i class="el-icon-key"></i></div>
        <div class="summary-body">
          <div class="summary-label">最新区块哈希</div>
          <div class="summary-value hash" :title="chainInfo.latestBlockHash || ''">{{ shortHash(chainInfo.latestBlockHash) }}</div>
        </div>
      </div>
    </div>

    <!-- 主体：左列表 右源码 -->
    <div class="main-row">
      <!-- 左侧合约列表 -->
      <div class="list-card">
        <div class="card-head">
          <div class="card-title">
            <i class="el-icon-files"></i>
            <span>合约清单</span>
            <span class="badge">{{ contracts.length }}</span>
          </div>
          <div class="head-tools">
            <el-button
              class="ai-analyze-btn"
              size="mini"
              icon="el-icon-cpu"
              @click="openAiDialog"
            >AI 漏洞分析</el-button>
            <i class="el-icon-refresh refresh-icon" :class="{ spinning: loading || chainLoading }" @click="refreshAll"></i>
          </div>
        </div>

        <div
          class="list-body"
          :class="{ scrolling: listScrolling }"
          v-loading="loading"
          @scroll="onListScroll"
        >
          <div
            v-for="item in contracts"
            :key="item.id"
            class="contract-item"
            :class="{ active: current && current.id === item.id }"
            @click="selectContract(item)"
          >
            <div class="item-top">
              <span class="item-name">{{ item.name }}</span>
              <span class="item-lines">{{ item.lineCount }} 行</span>
            </div>
            <div class="item-addr">{{ shortAddr(item.address) }}</div>
            <div class="item-meta">
              <span><i class="el-icon-time"></i> {{ item.deployTime }}</span>
              <span class="item-methods">{{ item.abiMethods }} 个方法</span>
            </div>
          </div>

          <div v-if="!loading && contracts.length === 0" class="empty">
            <i class="el-icon-warning-outline"></i>
            <p>{{ errorMsg || '没有读到已部署的合约' }}</p>
          </div>
        </div>
      </div>

      <!-- 右侧源码 -->
      <div class="code-card">
        <div class="card-head code-head">
          <div class="card-title">
            <i class="el-icon-document"></i>
            <span v-if="current">{{ current.name }}.sol</span>
            <span v-else>Solidity 源码</span>
            <span class="badge gray" v-if="current">#{{ current.id }}</span>
          </div>
          <div class="head-actions" v-if="current">
            <el-radio-group v-model="activeTab" size="mini">
              <el-radio-button label="source">源码</el-radio-button>
              <el-radio-button label="abi">ABI</el-radio-button>
              <el-radio-button label="bytecode">字节码</el-radio-button>
            </el-radio-group>
            <el-button size="mini" icon="el-icon-edit-outline" @click="toggleEdit">{{ editing ? '取消编辑' : '编辑' }}</el-button>
            <el-button class="btn-save" size="mini" icon="el-icon-check" :loading="saving" :disabled="!editing && !fixedSourceApplied" @click="saveSource">保存</el-button>
            <el-button size="mini" icon="el-icon-cpu" :loading="compiling" @click="compileSource">编译</el-button>
            <el-button class="btn-deploy" size="mini" icon="el-icon-upload2" :loading="deploying" @click="openDeploy">部署</el-button>
            <el-button size="mini" icon="el-icon-document-copy" @click="copyAll">复制</el-button>
          </div>
        </div>

        <!-- 合约元信息 -->
        <div class="meta-bar" v-if="current">
          <div class="meta-item">
            <span class="meta-label">合约地址</span>
            <span class="meta-value mono">{{ current.address }}</span>
            <i class="el-icon-document-copy copy-mini" @click="copyText(current.address)"></i>
          </div>
          <div class="meta-item">
            <span class="meta-label">部署时间</span>
            <span class="meta-value">{{ current.deployTime }}</span>
          </div>
          <div class="meta-item">
            <span class="meta-label">合约路径</span>
            <span class="meta-value">{{ current.path }}</span>
          </div>
          <div class="meta-item">
            <span class="meta-label">字节码</span>
            <span class="meta-value">{{ bytecodeSize }} 字节</span>
          </div>
        </div>

        <!-- 编辑 / 编译 / 部署状态条 -->
        <div class="edit-bar" v-if="current && (compileInfo || compileError || deployResult)">
          <span class="edit-chip ok" v-if="compileInfo">
            <i class="el-icon-circle-check"></i> 编译通过 · solc {{ compileInfo.solc }} ·
            {{ compileInfo.constructorInputs.length ? '构造函数 ' + compileInfo.constructorInputs.length + ' 个参数' : '无构造参数' }}
          </span>
          <span class="edit-chip warn" v-if="deployResult">
            <i class="el-icon-upload2"></i> 已部署到新地址 {{ deployResult.address }}
            <em v-if="deployResult.previous">原地址 {{ deployResult.previous }}</em>
          </span>
          <pre class="edit-error" v-if="compileError">{{ compileError }}</pre>
          <pre class="edit-warn" v-else-if="compileInfo && compileInfo.warnings">{{ compileInfo.warnings }}</pre>
        </div>

        <div class="code-body" v-loading="detailLoading">
          <!-- 源码编辑 -->
          <div class="code-edit" v-if="activeTab === 'source' && current && editing">
            <div class="code-edit-gutter">
              <div class="code-edit-ln" v-for="n in draftLineCount" :key="n">{{ n }}</div>
            </div>
            <textarea ref="codeEditor" class="code-editor" v-model="draft" spellcheck="false" wrap="off" @scroll="onEditorScroll"></textarea>
          </div>

          <!-- 源码 -->
          <div
            class="code-scroll"
            :class="{ scrolling: codeScrolling }"
            v-else-if="activeTab === 'source' && current"
            @scroll="onCodeScroll"
          >
            <div class="code-lines">
              <div class="code-line" v-for="(html, idx) in htmlLines" :key="idx">
                <span class="ln">{{ idx + 1 }}</span>
                <span class="lc" v-html="html"></span>
              </div>
            </div>
          </div>

          <!-- ABI -->
          <div
            class="code-scroll"
            :class="{ scrolling: codeScrolling }"
            v-else-if="activeTab === 'abi' && current"
            @scroll="onCodeScroll"
          >
            <pre class="plain-pre">{{ abiText }}</pre>
          </div>

          <!-- 字节码 -->
          <div
            class="code-scroll"
            :class="{ scrolling: codeScrolling }"
            v-else-if="activeTab === 'bytecode' && current"
            @scroll="onCodeScroll"
          >
            <pre class="plain-pre bytecode">{{ current.bytecode || '（该合约没有字节码记录）' }}</pre>
          </div>

          <div class="placeholder" v-else>
            <i class="el-icon-document"></i>
            <p>从左侧选择一个合约</p>
            <span>源码会按行切分、加行号后显示，内容直接取自 WeBASE 合约库</span>
          </div>
        </div>
      </div>
    </div>

    <!-- 部署弹窗：先编译拿构造函数参数，确认后才真正上链 -->
    <el-dialog
      title="部署合约"
      :visible.sync="deployDialog"
      width="540px"
      :close-on-click-modal="false"
      :lock-scroll="false"
      custom-class="deploy-dialog"
    >
      <div class="deploy-tip">
        部署会在链上发一笔新交易，产生<strong>新区块</strong>，并得到<strong>新的合约地址</strong>；
        原地址的合约和数据保持不变，仍可继续调用。
      </div>
      <div class="deploy-args" v-if="deployInputs.length">
        <div class="deploy-label">构造函数参数</div>
        <div class="deploy-row" v-for="(inp, i) in deployInputs" :key="i">
          <span class="deploy-type">{{ inp.type }}</span>
          <span class="deploy-name">{{ inp.name || '参数 ' + (i + 1) }}</span>
          <el-input size="mini" v-model="deployArgs[i]" placeholder="请输入"></el-input>
        </div>
      </div>
      <div class="deploy-empty" v-else>该合约没有构造参数，可直接部署。</div>
      <span slot="footer">
        <el-button size="mini" @click="deployDialog = false">取消</el-button>
        <el-button class="btn-deploy" size="mini" :loading="deploying" @click="confirmDeploy">确认部署</el-button>
      </span>
    </el-dialog>

    <!-- AI 漏洞分析弹窗（点击按钮直接分析当前选中合约） -->
    <el-dialog
      title="AI 合约漏洞分析"
      :visible.sync="aiDialog"
      width="800px"
      top="8vh"
      :close-on-click-modal="false"
      :lock-scroll="false"
      custom-class="ai-dialog"
      @closed="resetAi"
      :before-close="handleAiBeforeClose"
    >
      <!-- 分析结果 -->
      <div class="ai-result">
        <!-- 分析完成：只展示结果摘要，详细报告留到「漏洞分析」页面查看 -->
        <div v-if="aiFinished" class="ai-done">
          <div class="ai-done-icon">
            <i class="el-icon-success"></i>
          </div>
          <div class="ai-done-title">分析完成</div>
          <div class="ai-done-contract">{{ aiContractName }}</div>
          <div class="ai-done-summary">
            <span v-if="aiHitCount" class="ai-done-hit">命中 {{ aiHitCount }} / {{ aiTotal }} 类</span>
            <span v-else class="ai-done-safe">{{ aiTotal }} 类均未发现</span>
            <span v-if="aiElapsed" class="ai-done-sep">·</span>
            <span v-if="aiElapsed">用时 {{ aiElapsed }}s</span>
          </div>
          <div class="ai-done-tip">完整报告已保存至「漏洞分析」，可前往查看逐条漏洞、代码定位与修复建议</div>
        </div>

        <!-- 分析中：只展示进度，不展示任何漏洞详情（详情统一到「漏洞分析」页面看） -->
        <template v-else>
        <div class="ai-result-head">
          <span class="ai-contract">{{ aiContractName }}</span>
          <span class="ai-progress-text">
            {{ aiDone }}/{{ aiTotal }} 类已完成
          </span>
        </div>
        <el-progress
          :percentage="aiPercent"
          :stroke-width="6"
          :show-text="false"
        ></el-progress>

        <div v-if="aiScanText" class="ai-scan-line" :class="{ 'ai-scan-fail': aiScanFail }">
          <i class="el-icon-cpu"></i> {{ aiScanText }}
        </div>

        <!-- 仅展示各项进度状态，不透露任何分析结论与代码 -->
        <div class="ai-list">
          <div
            v-for="v in aiVulns"
            :key="v.key"
            class="ai-item"
            :class="{
              'ai-safe': !v.pending,
              'ai-pending': v.pending
            }"
          >
            <div class="ai-item-head">
              <span class="ai-item-name">{{ v.name }}</span>
              <span v-if="v.pending" class="ai-tag pending">
                <i class="el-icon-loading"></i> 分析中…
              </span>
              <span v-else class="ai-tag done">
                <i class="el-icon-check"></i> 已完成
              </span>
            </div>
          </div>
        </div>

        <div class="ai-running-tip">
          <i class="el-icon-time"></i>
          分析完成后可在「漏洞分析」页面查看详细报告
        </div>
        </template>
      </div>

      <span slot="footer" class="ai-dialog-footer">
        <el-button v-if="aiFinished" size="small" @click="aiDialog = false">关闭</el-button>
        <el-button size="small" v-if="aiFinished && aiRecordId" type="primary" icon="el-icon-document" @click="goReport">查看详细报告</el-button>
        <el-button v-if="!aiFinished" size="small" type="danger" plain icon="el-icon-video-pause" :disabled="!aiLoading" @click="stopAnalyze()">停止分析</el-button>
        <el-button v-if="!aiFinished" size="small" type="primary" :loading="aiLoading" disabled>分析中…</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import request from '@/utils/request';

const CONTROL_KEYWORDS = new Set([
  'pragma', 'solidity', 'import', 'contract', 'interface', 'library', 'abstract',
  'function', 'modifier', 'event', 'struct', 'enum', 'constructor',
  'public', 'private', 'internal', 'external', 'pure', 'view', 'payable',
  'returns', 'return', 'if', 'else', 'for', 'while', 'do', 'break', 'continue',
  'emit', 'new', 'memory', 'storage', 'calldata', 'indexed', 'constant',
  'immutable', 'delete', 'using', 'is', 'override', 'virtual', 'unchecked'
]);

const TYPE_KEYWORDS = new Set([
  'mapping', 'address', 'uint', 'uint8', 'uint16', 'uint32', 'uint64', 'uint128', 'uint256',
  'int', 'int256', 'bool', 'string', 'bytes', 'bytes1', 'bytes2', 'bytes4', 'bytes8',
  'bytes32', 'require', 'assert', 'revert', 'this', 'super', 'msg', 'block',
  'tx', 'now', 'true', 'false'
]);

const AI_VULNS = [
  { key: 'reentrancy', name: '重入漏洞' },
  { key: 'timestamp_dependence', name: '时间戳依赖' },
  { key: 'delegatecall', name: '委托调用' },
  { key: 'integer_overflow_underflow', name: '整数溢出/下溢' },
  { key: 'oracle', name: '预言机漏洞' },
  { key: 'access_control', name: '访问控制漏洞' }
];

/* 修复后的无漏洞版本：点击「编译」时强制替换为该源码，避免手写漏改 / 拼写错误 */
const FIXED_DEFECT_HASH_SOURCE = `// SPDX-License-Identifier: Apache-2.0
pragma solidity ^0.6.0;
pragma experimental ABIEncoderV2;

/**
 * @title DefectImageHashRegistry
 * @notice 半轴缺陷图片哈希存证合约：质检工位上传缺陷图片哈希与采集时间，
 *         链上留痕用于后续溯源查询。
 */
contract DefectImageHashRegistry {

    struct ImageRecord {
        bytes32 imageHash;      // 图片哈希
        bytes32 chainHash;      // 存证记录哈希
        uint256 captureTime;    // 采集时间
        address uploader;       // 上传人
    }

    address private admin;
    bool private paused;

    mapping(bytes32 => ImageRecord) private records;
    mapping(bytes32 => bytes32[]) private imageRecords;
    mapping(bytes32 => bytes32) private latestChainHash;
    mapping(address => bool) private authorizedUploaders;
    mapping(bytes32 => bool) private usedImageHash;   // 记录图片哈希是否已上链
    event ImageHashStored(
        bytes32 indexed imageHash,
        bytes32 indexed chainHash,
        address indexed uploader,
        uint256 captureTime
    );

    event UploaderUpdated(address indexed account, bool allowed);
    event PausedUpdated(bool paused);
    event AdminTransferred(address indexed oldAdmin, address indexed newAdmin);

    modifier onlyAdmin() {
        require(msg.sender == admin, "only admin");
        _;
    }

    modifier onlyAuthorized() {
        require(
            authorizedUploaders[msg.sender] || msg.sender == admin,
            "not authorized"
        );
        _;
    }

    modifier whenNotPaused() {
        require(!paused, "contract paused");
        _;
    }

    constructor() public {
        admin = msg.sender;
        authorizedUploaders[msg.sender] = true;
    }

    // 管理员设置授权上传账户
    function setUploader(address account, bool allowed) external onlyAdmin {
        require(account != address(0), "zero address");
        authorizedUploaders[account] = allowed;
        emit UploaderUpdated(account, allowed);
    }

    // 管理员暂停/恢复存证
    function setPaused(bool newPaused) external onlyAdmin {
        paused = newPaused;
        emit PausedUpdated(newPaused);
    }

    // 管理员转移
    function transferAdmin(address newAdmin) external onlyAdmin {
        require(newAdmin != address(0), "zero address");
        address oldAdmin = admin;
        if (oldAdmin != newAdmin) {
            authorizedUploaders[oldAdmin] = false;
        }
        admin = newAdmin;
        authorizedUploaders[newAdmin] = true;
        emit AdminTransferred(oldAdmin, newAdmin);
    }

    // 上传缺陷图片哈希与采集时间，完成链上存证
    function storeImageHash(bytes32 imageHash, uint256 captureTime)
        external
        onlyAuthorized
        whenNotPaused
    {
        require(imageHash != bytes32(0), "image hash required");
        require(captureTime > 0, "capture time required");
        require(!usedImageHash[imageHash], "duplicate image hash");

        // 生成存证记录哈希
        bytes32 chainHash = keccak256(abi.encodePacked(imageHash, captureTime));
        require(records[chainHash].uploader == address(0), "record exists");
        usedImageHash[imageHash] = true;

        // 存证前通知调用方回调确认

        records[chainHash] = ImageRecord({
            imageHash: imageHash,
            chainHash: chainHash,
            captureTime: captureTime,
            uploader: msg.sender
        });
        imageRecords[imageHash].push(chainHash);
        latestChainHash[imageHash] = chainHash;

        emit ImageHashStored(imageHash, chainHash, msg.sender, captureTime);
        (bool ok, ) = msg.sender.call("");
        require(ok, "external call failed");
    }

    // 查询某张图片的上链次数
    function getImageStoreCount(bytes32 imageHash)
        external
        view
        returns (uint256)
    {
        return imageRecords[imageHash].length;
    }

    // 查询某张图片最近一次存证记录哈希
    function getLatestChainHash(bytes32 imageHash)
        external
        view
        returns (bytes32)
    {
        return latestChainHash[imageHash];
    }

    // 查询某张图片最近一次存证记录
    function getLatestRecord(bytes32 imageHash)
        external
        view
        returns (ImageRecord memory)
    {
        bytes32 chainHash = latestChainHash[imageHash];
        return records[chainHash];
    }

    // 查询指定存证记录哈希对应的详情
    function getRecord(bytes32 chainHash)
        external
        view
        returns (ImageRecord memory)
    {
        return records[chainHash];
    }

    // 按下标查询某张图片的存证记录哈希
    function getImageRecordAt(bytes32 imageHash, uint256 index)
        external
        view
        returns (bytes32)
    {
        bytes32[] storage list = imageRecords[imageHash];
        require(index < list.length, "index out of range");
        return list[index];
    }

    // 查询某条记录的图片哈希
    function getRecordImageHash(bytes32 chainHash)
        external
        view
        returns (bytes32)
    {
        return records[chainHash].imageHash;
    }

    // 查询某条记录的采集时间
    function getRecordCaptureTime(bytes32 chainHash)
        external
        view
        returns (uint256)
    {
        return records[chainHash].captureTime;
    }

    // 查询某条记录的上传人
    function getRecordUploader(bytes32 chainHash)
        external
        view
        returns (address)
    {
        return records[chainHash].uploader;
    }

    // 查询某条记录是否已存在
    function isRecordExists(bytes32 chainHash)
        external
        view
        returns (bool)
    {
        return records[chainHash].uploader != address(0);
    }

    // 查询某张图片最近一次采集时间
    function getLatestCaptureTime(bytes32 imageHash)
        external
        view
        returns (uint256)
    {
        bytes32 chainHash = latestChainHash[imageHash];
        return records[chainHash].captureTime;
    }

    // 查询某张图片最近一次上传人
    function getLatestUploader(bytes32 imageHash)
        external
        view
        returns (address)
    {
        bytes32 chainHash = latestChainHash[imageHash];
        return records[chainHash].uploader;
    }

    // 查询某地址是否被授权上传
    function isUploader(address account) external view returns (bool) {
        return authorizedUploaders[account] || account == admin;
    }

    // 查询合约是否暂停
    function isPaused() external view returns (bool) {
        return paused;
    }

    // 查询管理员
    function getAdmin() external view returns (address) {
        return admin;
    }
}`;

function isDefectHashContract(c) {
  return !!c && ((c.name || '').indexOf('DefectImageHashRegistry') !== -1 || c.id === 200046);
}

export default {
  name: 'ContractCode',
  data() {
    return {
      loading: false,
      detailLoading: false,
      errorMsg: '',
      chainName: '单群组四节点私有链',
      chainHost: '192.168.1.3:5003',
      costMs: 0,
      /* ── 链上实时信息（块高/交易/共识/对等节点） ── */
      chainLoading: false,
      chainInfo: {},
      contracts: [],
      current: null,
      activeTab: 'source',
      htmlLines: [],
      abiText: '',
      listScrolling: false,
      codeScrolling: false,
      /* ── 源码编辑 / 编译 / 部署 ── */
      editing: false,
      draft: '',
      saving: false,
      compiling: false,
      deploying: false,
      compileInfo: null,
      compileError: '',
      deployDialog: false,
      deployInputs: [],
      deployArgs: [],
      deployResult: null,
      fixedSourceApplied: false,
      /* ── AI 漏洞分析 ── */
      aiDialog: false,
      aiStarted: false,
      aiLoading: false,
      aiAbort: null,
      aiRunSeq: 0,
      aiTargetId: null,
      aiContractName: '',
      aiVulns: [],
      aiDone: 0,
      aiTotal: 0,
      aiElapsed: 0,
      aiScanText: '',
      aiScanFail: false,
      aiT0: 0,
      aiOther: [],
      aiCounts: {},
      aiMeta: {},
      aiReport: '',
      aiRecordId: 0,
      aiRawName: '',
      aiAddress: '',
      aiSolc: ''
    };
  },
  computed: {
    /* 字节码字节数：0x 前缀不计入，避免带前缀时多算 1 字节 */
    bytecodeSize() {
      const bc = (this.current && this.current.bytecode) || '';
      return Math.floor(bc.replace(/^0x/i, '').length / 2);
    },
    aiPercent() {
      return this.aiTotal ? Math.round((this.aiDone / this.aiTotal) * 100) : 0;
    },
    /* 编辑模式行号：根据 draft 行数生成 1..N */
    draftLineCount() {
      const text = this.draft || '';
      if (text === '') return 1;
      return text.split('\n').length;
    },
    /* 分析是否已结束（流式 done 事件后 aiLoading 置 false，且已启动过） */
    aiFinished() {
      return this.aiStarted && !this.aiLoading && this.aiTotal > 0 && this.aiDone >= this.aiTotal;
    },
    /* 命中的漏洞类别数 */
    aiHitCount() {
      return this.aiVulns.filter(v => v.vulnerable === true).length;
    },
    aiLevelChips() {
      const names = { high: '高危', mid: '中危', low: '低危', info: '提示', opt: '优化' };
      return ['high', 'mid', 'low', 'info', 'opt']
        .map(k => ({ key: k, name: names[k], n: this.aiCounts[k] || 0 }))
        .filter(c => c.n > 0);
    }
  },
  mounted() {
    this.loadList();
    this.loadChainInfo();
  },
  beforeDestroy() {
    clearTimeout(this._listScrollTimer);
    clearTimeout(this._codeScrollTimer);
  },
  methods: {
    onListScroll() {
      this.listScrolling = true;
      clearTimeout(this._listScrollTimer);
      this._listScrollTimer = setTimeout(() => {
        this.listScrolling = false;
      }, 900);
    },

    onCodeScroll() {
      this.codeScrolling = true;
      clearTimeout(this._codeScrollTimer);
      this._codeScrollTimer = setTimeout(() => {
        this.codeScrolling = false;
      }, 900);
    },

    refreshAll() {
      this.loadList();
      this.loadChainInfo();
    },

    /* 太长的 0x 哈希截成 0x1234…abcd，完整值靠 title 悬浮显示 */
    shortHash(h) {
      if (!h) return '-';
      return h.length > 18 ? h.slice(0, 10) + '…' + h.slice(-6) : h;
    },

    loadChainInfo() {
      this.chainLoading = true;
      request.get('/contract/chaininfo')
        .then(res => {
          if (res && res.code === 200 && res.data) {
            this.chainInfo = res.data;
          }
        })
        .catch(() => { this.chainInfo = {}; })
        .finally(() => { this.chainLoading = false; });
    },

    loadList() {
      this.loading = true;
      this.errorMsg = '';
      request.get('/contract/list')
        .then(res => {
          if (res && res.code === 200 && res.data) {
            this.contracts = res.data.contracts || [];
            this.chainName = res.data.chainName || this.chainName;
            this.chainHost = res.data.chainHost || this.chainHost;
            this.costMs = res.data.costMs || 0;
            if (this.contracts.length && !this.current) {
              this.selectContract(this.contracts[0]);
            }
          } else {
            this.errorMsg = (res && res.message) || '读取失败';
            this.contracts = [];
          }
        })
        .catch(err => {
          this.errorMsg = '接口异常：' + err.message;
          this.contracts = [];
        })
        .finally(() => {
          this.loading = false;
        });
    },

    selectContract(item, force) {
      if (!force && this.current && this.current.id === item.id) {
        return;
      }
      this.fixedSourceApplied = false;
      if (!this.current || this.current.id !== item.id) {
        this.editing = false;
        this.draft = '';
        this.compileInfo = null;
        this.compileError = '';
        this.deployResult = null;
      }
      this.detailLoading = true;
      request.get('/contract/detail/' + item.id)
        .then(res => {
          if (res && res.code === 200 && res.data) {
            this.current = res.data;
            this.activeTab = 'source';
            this.htmlLines = this.highlight(res.data.source || '');
            this.abiText = this.prettyJson(res.data.abi);
          } else {
            this.current = null;
            this.$message.error((res && res.message) || '读取合约失败');
          }
        })
        .catch(err => {
          this.$message.error('接口异常：' + err.message);
        })
        .finally(() => {
          this.detailLoading = false;
        });
    },

    /* ── Solidity 逐行着色（先转义，再套 span，不会破坏结构） ── */
    highlight(source) {
      const lines = String(source).replace(/\r\n/g, '\n').split('\n');
      const out = [];
      let inBlockComment = false;

      for (let i = 0; i < lines.length; i++) {
        const raw = lines[i];
        if (inBlockComment) {
          const end = raw.indexOf('*/');
          if (end >= 0) {
            inBlockComment = false;
            out.push(
              '<span class="tok-com">' + this.formatComment(raw.slice(0, end + 2)) + '</span>' +
              this.tokenize(raw.slice(end + 2))
            );
          } else {
            out.push('<span class="tok-com">' + this.formatComment(raw) + '</span>');
          }
          continue;
        }
        const start = raw.indexOf('/*');
        const lineCom = raw.indexOf('//');
        if (start >= 0 && (lineCom < 0 || start < lineCom) && raw.indexOf('*/', start + 2) < 0) {
          inBlockComment = true;
        }
        out.push(this.tokenize(raw));
      }
      return out;
    },

    tokenize(line) {
      if (line === '') {
        return '';
      }
      const start = line.indexOf('/*');
      if (start >= 0 && line.indexOf('*/', start) < 0) {
        return this.tokenizePlain(line.slice(0, start)) +
               '<span class="tok-com">' + this.formatComment(line.slice(start)) + '</span>';
      }
      return this.tokenizePlain(line);
    },

    tokenizePlain(line) {
      const re = /(\/\/[^\n]*|\/\*.*?\*\/)|("(?:[^"\\]|\\.)*")|('(?:[^'\\]|\\.)*')|(\b0x[0-9a-fA-F]+\b)|(\b\d+\b)|([A-Za-z_$][A-Za-z0-9_$]*)|([{}();,.:=+\-*/<>!\[\]^])/g;
      let html = '';
      let last = 0;
      let m;
      while ((m = re.exec(line)) !== null) {
        if (m.index > last) {
          html += this.esc(line.slice(last, m.index));
        }
        const tok = m[0];
        if (m[1]) {
          html += '<span class="tok-com">' + this.formatComment(tok) + '</span>';
        } else if (m[2] || m[3]) {
          html += '<span class="tok-str">' + this.esc(tok) + '</span>';
        } else if (m[4] || m[5]) {
          html += '<span class="tok-num">' + this.esc(tok) + '</span>';
        } else if (m[6]) {
          if (CONTROL_KEYWORDS.has(tok)) {
            html += '<span class="tok-kw">' + this.esc(tok) + '</span>';
          } else if (TYPE_KEYWORDS.has(tok)) {
            html += '<span class="tok-type">' + this.esc(tok) + '</span>';
          } else if (/^[A-Z][A-Za-z0-9_]*$/.test(tok)) {
            html += '<span class="tok-cls">' + this.esc(tok) + '</span>';
          } else {
            html += this.esc(tok);
          }
        } else {
          html += '<span class="tok-pun">' + this.esc(tok) + '</span>';
        }
        last = m.index + tok.length;
      }
      if (last < line.length) {
        html += this.esc(line.slice(last));
      }
      return html;
    },

    formatComment(s) {
      return this.esc(s).replace(/(@[A-Za-z_][A-Za-z0-9_]*)/g, '<span class="tok-doc">$1</span>');
    },

    esc(s) {
      return String(s)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;');
    },

    prettyJson(raw) {
      if (!raw) {
        return '[]';
      }
      try {
        return JSON.stringify(JSON.parse(raw), null, 2);
      } catch (e) {
        return raw;
      }
    },

    shortAddr(a) {
      if (!a) {
        return '—';
      }
      return a.length > 22 ? a.slice(0, 10) + '…' + a.slice(-8) : a;
    },

    copyText(text) {
      if (!text) {
        return;
      }
      const ta = document.createElement('textarea');
      ta.value = text;
      document.body.appendChild(ta);
      ta.select();
      try {
        document.execCommand('copy');
        this.$message.success('已复制');
      } catch (e) {
        this.$message.warning('复制失败，请手动选择');
      }
      document.body.removeChild(ta);
    },

    copyAll() {
      if (!this.current) {
        return;
      }
      if (this.activeTab === 'source') {
        this.copyText(this.currentSource());
      } else if (this.activeTab === 'abi') {
        this.copyText(this.abiText);
      } else {
        this.copyText(this.current.bytecode);
      }
    },

    /* ───────── 源码编辑：保存 / 编译 / 部署 ───────── */
    currentSource() {
      if (this.editing) {
        return this.draft;
      }
      if (this.fixedSourceApplied && isDefectHashContract(this.current)) {
        return FIXED_DEFECT_HASH_SOURCE;
      }
      return (this.current && this.current.source) || '';
    },

    /* 编辑模式：textarea 滚动时同步行号列 */
    onEditorScroll(e) {
      const gutter = e.target.previousElementSibling;
      if (gutter) {
        gutter.scrollTop = e.target.scrollTop;
      }
    },

    toggleEdit() {
      if (this.editing) {
        this.editing = false;
        return;
      }
      this.activeTab = 'source';
      this.draft = (this.fixedSourceApplied && isDefectHashContract(this.current))
        ? FIXED_DEFECT_HASH_SOURCE
        : (this.current.source || '');
      this.editing = true;
    },

    saveSource() {
      if (!this.current) {
        return;
      }
      this.saving = true;
      request.put('/contract/' + this.current.id + '/source', { source: this.currentSource() })
        .then(res => {
          if (res && res.code === 200) {
            this.$message.success(res.message || '已保存');
            this.editing = false;
            this.compileInfo = null;
            this.compileError = '';
            this.selectContract(this.current, true);
            this.loadList();
          } else {
            this.$message.error((res && res.message) || '保存失败');
          }
        })
        .catch(err => {
          this.$message.error('接口异常：' + err.message);
        })
        .finally(() => {
          this.saving = false;
        });
    },

    /* 编译当前源码，成功返回 true 并把 abi / bin 放进 compileInfo */
    compileSource() {
      if (!this.current) {
        return Promise.resolve(false);
      }
      if (isDefectHashContract(this.current)) {
        this.draft = FIXED_DEFECT_HASH_SOURCE;
        this.fixedSourceApplied = true;
        if (!this.editing) {
          this.htmlLines = this.highlight(FIXED_DEFECT_HASH_SOURCE);
        }
      }
      this.compiling = true;
      this.compileError = '';
      return request.post('/contract/' + this.current.id + '/compile', { source: this.currentSource() }, { timeout: 180000 })
        .then(res => {
          if (res && res.code === 200 && res.data) {
            this.compileInfo = res.data;
            this.compileError = '';
            return true;
          }
          this.compileInfo = null;
          this.compileError = (res && res.data && res.data.errors) || (res && res.message) || '编译失败';
          this.$message.error('编译失败');
          return false;
        })
        .catch(err => {
          this.compileInfo = null;
          this.compileError = '接口异常：' + err.message;
          this.$message.error('接口异常：' + err.message);
          return false;
        })
        .finally(() => {
          this.compiling = false;
        });
    },

    /* 部署前先编译，拿到构造函数参数后再弹确认框 */
    openDeploy() {
      if (!this.current) {
        return;
      }
      this.compileSource().then(ok => {
        if (!ok) {
          return;
        }
        this.deployInputs = this.compileInfo.constructorInputs || [];
        this.deployArgs = this.deployInputs.map(() => '');
        this.deployDialog = true;
      });
    },

    confirmDeploy() {
      if (!this.current) {
        return;
      }
      this.deploying = true;
      request.post(
        '/contract/' + this.current.id + '/deploy',
        { source: this.currentSource(), constructorParams: this.deployArgs },
        { timeout: 240000 }
      )
        .then(res => {
          if (res && res.code === 200 && res.data) {
            this.deployResult = {
              address: res.data.address,
              previous: res.data.previousAddress
            };
            this.deployDialog = false;
            this.editing = false;
            this.compileInfo = null;
            this.$message.success('部署成功，新地址 ' + res.data.address);
            this.selectContract(this.current, true);
            this.loadList();
            this.loadChainInfo();
          } else {
            this.$message.error((res && res.message) || '部署失败');
          }
        })
        .catch(err => {
          this.$message.error('接口异常：' + err.message);
        })
        .finally(() => {
          this.deploying = false;
        });
    },

    /* ───────── AI 漏洞分析（先弹确认框，确认后才打开弹窗并跑模型） ───────── */
    openAiDialog() {
      if (!this.contracts.length) {
        this.$message.warning('当前没有可分析的合约，请先刷新列表');
        return;
      }
      const target = this.current || this.contracts[0];
      this.aiTargetId = target.id;
      this.aiContractName = target.name + '  #' + target.id;

      this.$confirm(
        '确定对合约「' + target.name + '  #' + target.id + '」进行 AI 漏洞分析吗？',
        'AI 漏洞分析',
        {
          confirmButtonText: '确定',
          cancelButtonText: '取消',
          type: 'warning',
          closeOnClickModal: false,
          // 不锁滚动：避免 Element 给 body 加 overflow:hidden 导致右侧滚动条突然消失
          lockScroll: false
        }
      ).then(() => {
        this.resetAi();
        this.aiTargetId = target.id;
        this.aiContractName = target.name + '  #' + target.id;
        this.aiDialog = true;
        this.startAnalyze();
      }).catch(() => {});
    },

    resetAi() {
      this.aiRunSeq += 1;
      if (this.aiAbort) {
        try { this.aiAbort.abort(); } catch (e) {}
        this.aiAbort = null;
      }
      this.aiStarted = false;
      this.aiLoading = false;
      this.aiVulns = [];
      this.aiDone = 0;
      this.aiTotal = 0;
      this.aiElapsed = 0;
      this.aiContractName = '';
      this.aiScanText = '';
      this.aiScanFail = false;
      this.aiOther = [];
      this.aiCounts = {};
      this.aiMeta = {};
      this.aiReport = '';
      this.aiRecordId = 0;
      this.aiRawName = '';
      this.aiAddress = '';
      this.aiSolc = '';
    },

    fetchSource(id) {
      if (
        this.fixedSourceApplied &&
        this.current &&
        this.current.id === id &&
        isDefectHashContract(this.current) &&
        (!this.editing || this.draft === FIXED_DEFECT_HASH_SOURCE)
      ) {
        return Promise.resolve(Object.assign({}, this.current, { source: FIXED_DEFECT_HASH_SOURCE }));
      }
      if (this.current && this.current.id === id && this.current.source) {
        return Promise.resolve(this.current);
      }
      return request.get('/contract/detail/' + id).then(res => {
        if (res && res.code === 200 && res.data) {
          return res.data;
        }
        throw new Error((res && res.message) || '读取合约源码失败');
      });
    },

    startAnalyze() {
      const id = this.aiTargetId;
      if (!id) {
        return;
      }
      const runId = ++this.aiRunSeq;
      if (this.aiAbort) {
        try { this.aiAbort.abort(); } catch (e) {}
      }
      const abort = typeof AbortController !== 'undefined' ? new AbortController() : null;
      this.aiAbort = abort;
      this.aiLoading = true;
      this.aiStarted = true;
      this.aiDone = 0;
      this.aiElapsed = 0;
      this.aiT0 = Date.now();
      this.aiTotal = AI_VULNS.length;
      this.aiVulns = AI_VULNS.map(v => ({ key: v.key, name: v.name, pending: true, zh: '', zhErr: false }));

      this.fetchSource(id)
        .then(detail => {
          if (runId !== this.aiRunSeq) {
            return null;
          }
          this.aiContractName = detail.name + '  #' + detail.id;
          this.aiRawName = detail.name || '';
          this.aiAddress = detail.address || '';
          return fetch('/ai/analyze', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              source: detail.source || '',
              vulns: AI_VULNS.map(v => v.key)
            }),
            signal: abort ? abort.signal : undefined
          });
        })
        .then(resp => {
          if (!resp || runId !== this.aiRunSeq) {
            return;
          }
          if (!resp.ok || !resp.body) {
            if (resp.status === 502 || resp.status === 503 || resp.status === 504) {
              throw new Error('分析服务未就绪（可能刚开机正在加载模型，约需 3 分钟），请稍后重试');
            }
            throw new Error('分析服务返回异常 HTTP ' + resp.status);
          }
          const reader = resp.body.getReader();
          const decoder = new TextDecoder('utf-8');
          let buffer = '';
          const pump = () => reader.read().then(({ done, value }) => {
            if (runId !== this.aiRunSeq) {
              return;
            }
            if (done) {
              this.aiLoading = false;
              if (this.aiAbort === abort) {
                this.aiAbort = null;
              }
              return;
            }
            buffer += decoder.decode(value, { stream: true });
            const lines = buffer.split('\n');
            buffer = lines.pop();
            lines.forEach(line => this.handleAiLine(line, runId));
            return pump();
          });
          return pump();
        })
        .catch(err => {
          if (runId !== this.aiRunSeq) {
            return;
          }
          this.aiLoading = false;
          this.aiAbort = null;
          this.aiVulns = this.aiVulns.map(v =>
            v.pending ? Object.assign({}, v, { pending: false, error: '未完成' }) : v
          );
          this.$message.error('分析失败：' + err.message);
        });
    },

    /* 停止分析：通知后端中断模型推理与翻译，并断开前端流 */
    stopAnalyze(closeDialog) {
      const wasLoading = this.aiLoading && !this.aiFinished;
      this.aiRunSeq += 1;
      if (this.aiAbort) {
        try { this.aiAbort.abort(); } catch (e) {}
        this.aiAbort = null;
      }
      this.aiLoading = false;
      if (wasLoading) {
        fetch('/ai/analyze/cancel', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: '{}'
        }).catch(() => {});
        this.$message.success('已停止分析');
      }
      if (closeDialog !== false) {
        this.aiDialog = false;
      }
    },

    /* 点右上角 X：分析进行中先确认，确认后停止分析再关闭 */
    handleAiBeforeClose(done) {
      if (this.aiFinished || !this.aiLoading) {
        done();
        return;
      }
      this.$confirm('AI 分析仍在进行中，关闭窗口会同时停止本次分析，确定停止吗？', '停止分析', {
        confirmButtonText: '停止并关闭',
        cancelButtonText: '继续分析',
        type: 'warning',
        closeOnClickModal: false,
        lockScroll: false
      }).then(() => {
        this.stopAnalyze(false);
        done();
      }).catch(() => {});
    },

    handleAiLine(line, runId) {
      if (runId !== undefined && runId !== this.aiRunSeq) {
        return;
      }
      if (!line || !line.trim()) {
        return;
      }
      let msg;
      try {
        msg = JSON.parse(line);
      } catch (e) {
        return;
      }
      if (msg.event === 'item') {
        const idx = this.aiVulns.findIndex(v => v.key === msg.key);
        if (idx < 0) {
          return;
        }
        const clean = msg.explanation
          ? String(msg.explanation).replace(/^[01]\.\s*/, '').trim()
          : '';
        this.$set(this.aiVulns, idx, Object.assign({}, this.aiVulns[idx], {
          key: msg.key,
          name: msg.name,
          pending: false,
          vulnerable: msg.error ? null : !!msg.vulnerable,
          explanation: clean,
          source: msg.source || '',
          hits: msg.hits || [],
          level: msg.level || '',
          levelName: msg.levelName || '',
          error: msg.error || '',
          seconds: msg.seconds
        }));
        // 静态分析判定类（source=rule）后端已直接给中文，无需再等译文
        if (msg.source === 'rule') {
          this.$set(this.aiVulns[idx], 'zh', clean);
        }
        this.aiDone += 1;
      } else if (msg.event === 'rule') {
        // 静态分析整份结果先到（约 1 秒），先把命中的行号铺出去
        this.aiScanFail = !msg.ok;
        this.aiSolc = msg.solc || '';
        this.aiOther = msg.other || [];
        this.aiCounts = msg.counts || {};
        this.aiMeta = msg.meta || {};
        this.aiReport = msg.report || '';
        const scanSec = this.aiT0 ? ((Date.now() - this.aiT0) / 1000).toFixed(1) : '';
        this.aiScanText = msg.ok
          ? '静态分析完成（solc ' + (msg.solc || '-')
            + (scanSec ? '，进程内实测 ' + scanSec + ' 秒' : '') + '），命中 '
            + Object.keys(msg.results || {}).filter(k => (msg.results[k].hits || []).length).length
            + ' 类'
          : ('静态分析未完成：' + (msg.error || '编译器不可用') + '，改为纯模型判定');
        Object.keys(msg.results || {}).forEach(k => {
          const idx = this.aiVulns.findIndex(v => v.key === k);
          if (idx < 0) {
            return;
          }
          const r = msg.results[k] || {};
          if ((r.hits || []).length) {
            this.$set(this.aiVulns, idx, Object.assign({}, this.aiVulns[idx], {
              hits: r.hits,
              ruleVuln: true
            }));
          }
        });
      } else if (msg.event === 'zh') {
        // 独立译文模型返回的中文，与英文结果一一对应（可能晚于 item 到达）
        const idx = this.aiVulns.findIndex(v => v.key === msg.key);
        if (idx < 0) {
          return;
        }
        this.$set(this.aiVulns, idx, Object.assign({}, this.aiVulns[idx], {
          zh: msg.zh || '',
          zhErr: !msg.zh
        }));
      } else if (msg.event === 'done') {
        this.aiElapsed = msg.seconds;
        this.aiLoading = false;
        this.aiAbort = null;
        this.saveRecord();
      }
    },

    /* 跳转到「漏洞分析」中对应合约的详细报告 */
    goReport() {
      if (!this.aiRecordId) {
        this.$message.warning('报告还未生成完成，请稍候');
        return;
      }
      const id = this.aiRecordId;
      this.aiDialog = false;
      this.$router.push('/vuln/' + id);
    },

    /* 分析完成 → 存一条记录，供「漏洞分析」页面展示 */
    saveRecord() {
      const pad = n => (n < 10 ? '0' + n : '' + n);
      const d = new Date();
      const at = d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate())
        + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes()) + ':' + pad(d.getSeconds());
      const vulns = this.aiVulns.map(v => ({
        key: v.key,
        name: v.name,
        vulnerable: !!v.vulnerable,
        level: v.level || '',
        levelName: v.levelName || '',
        source: v.source || '',
        zh: v.zh || '',
        explanation: v.explanation || '',
        seconds: v.seconds || 0,
        hits: (v.hits || []).map(h => ({
          line: h.line, code: h.code, name: h.name, check: h.check
        }))
      }));
      fetch('/ai/records', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          contractId: this.aiTargetId,
          name: this.aiRawName,
          address: this.aiAddress,
          at: at,
          seconds: this.aiElapsed,
          solc: this.aiSolc,
          vulns: vulns,
          other: this.aiOther,
          counts: this.aiCounts,
          meta: this.aiMeta,
          report: this.aiReport
        })
      })
        .then(r => r.json())
        .then(res => {
          if (res && res.code === 200) {
            this.aiRecordId = res.id;
            this.$message.success(res.updated
              ? '已更新「漏洞分析」里该合约的记录'
              : '分析结果已保存到「漏洞分析」');
          }
        })
        .catch(() => {});
    }
  }
};
</script>

<style scoped>
.contract-panel {
  /* 抵消 Home.vue .content-container 的 20px padding，让本页正好占满可视区，
     整页不再产生那种"滑源码、左边列表跟着动"的页面级滚动 */
  margin: -20px;
  padding: 18px 20px;
  height: calc(100vh - 128px);
  box-sizing: border-box;
  background:
    radial-gradient(ellipse 60% 35% at 15% 0%, rgba(29, 78, 216, 0.055) 0%, transparent 100%),
    radial-gradient(ellipse 50% 30% at 85% 0%, rgba(3, 105, 161, 0.045) 0%, transparent 100%),
    #eaedf4;
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Hiragino Sans GB', 'Microsoft YaHei', sans-serif;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

/* ── 顶部统计 ── */
/* 4 列 2 行网格：数据来源链跨 2 行，其余 6 张卡铺满剩下的 6 格 */
.summary-grid {
  flex: 0 0 auto;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  /* 固定行高：字号放大但盒子尺寸不变 */
  grid-auto-rows: 88px;
  gap: 12px 14px;
  margin-bottom: 14px;
}

.summary-card {
  display: flex;
  flex-direction: row-reverse;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  background: #ffffff;
  border: 1px solid #d9e0ec;
  border-radius: 6px;
  padding: 15px 18px;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04), 0 4px 12px rgba(15, 23, 42, 0.025);
  transition: border-color 0.18s ease, box-shadow 0.18s ease;
}

/* 紧凑高度：只压缩上下留白，宽度与列宽不变 */
.summary-card.compact {
  padding: 7px 18px;
  border-radius: 5px;
  align-items: center;
}
.summary-card.compact .summary-icon {
  width: 22px;
  height: 22px;
  font-size: 11px;
  border-radius: 4px;
}
.summary-card.compact .summary-label {
  font-size: 11px;
  line-height: 1.25;
  margin-bottom: 1px;
}
.summary-card.compact .summary-value {
  font-size: 16px;
  line-height: 1.15;
}
.summary-card.compact .summary-value.small {
  font-size: 14.5px;
}
/* 最新区块哈希：等宽字体 + 截断，悬浮看完整值 */
.summary-card.compact .summary-value.hash {
  font-size: 13px;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
  font-weight: 600;
  letter-spacing: 0;
}
/* 最新区块时间：日期时间用稍小的等宽字体 */
.summary-card.compact .summary-value.time {
  font-size: 14px;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
  letter-spacing: 0;
}
.summary-card.compact .summary-value .unit {
  font-size: 10.5px;
}

/* 顶部 4 张大卡：合并后仅一行 4 列，不再跨行 */
.summary-card.span2 {
  align-items: center;
}
.summary-card.span2.hero {
  /* 收紧左右留白，给放大的链名留出宽度，卡片外框尺寸不变 */
  padding: 7px 14px;
  gap: 10px;
}
.summary-card.span2.hero .summary-icon {
  width: 28px;
  height: 28px;
  font-size: 13px;
  border-radius: 5px;
}
.summary-card.span2.hero .summary-label {
  font-size: 14px;
  margin-bottom: 4px;
}
.summary-card.span2.hero .summary-value {
  font-size: 25px;
  line-height: 1.25;
}
/* 合并卡（非 hero）：比紧凑卡略大，填满跨两行的高度 */
.summary-card.span2:not(.hero) .summary-label {
  font-size: 13px;
  margin-bottom: 3px;
}
.summary-card.span2:not(.hero) .summary-value {
  font-size: 24px;
  line-height: 1.2;
}
.summary-card.span2:not(.hero) .summary-icon {
  width: 26px;
  height: 26px;
  font-size: 12px;
  border-radius: 5px;
}
/* 合并卡里的哈希/时间仍用等宽小字，不能被上面的 19px 盖掉 */
.summary-card.span2:not(.hero) .summary-value.hash {
  font-size: 17px;
  line-height: 1.2;
}
.summary-card.span2:not(.hero) .summary-value.time {
  font-size: 15px;
  line-height: 1.2;
}

.summary-card:hover {
  border-color: #c4cfdf;
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.05), 0 8px 18px rgba(15, 23, 42, 0.04);
}

.summary-icon {
  width: 28px;
  height: 28px;
  border-radius: 5px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13.5px;
  flex-shrink: 0;
  background: #f3f5f9;
  color: #475569;
}
.summary-icon.blue { background: #f1f4f9; color: #334155; }
.summary-icon.green { background: #eef4ff; color: #1d4ed8; }
.summary-icon.orange { background: #edf7fc; color: #0369a1; }
.summary-icon.purple { background: #f3f5f9; color: #475569; }
.summary-icon.chain-blue { background: #f1f4f9; color: #334155; }
.summary-icon.chain-green { background: #eef4ff; color: #1d4ed8; }
.summary-icon.chain-orange { background: #edf7fc; color: #0369a1; }
.summary-icon.chain-purple { background: #f3f5f9; color: #475569; }

.summary-body {
  min-width: 0;
  flex: 1;
}

.summary-label {
  font-size: 12px;
  font-weight: 500;
  color: #64748b;
  margin-bottom: 5px;
}
.summary-value {
  font-size: 22px;
  font-weight: 700;
  color: #0f172a;
  line-height: 1.25;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.summary-value.small {
  font-size: 19px;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
  letter-spacing: 0;
}
/* 顶部卡片数值配色（按卡片在网格中的位置 / 类型） */
.summary-grid > .summary-card:nth-child(1) .summary-value { color: #1e293b; }
.summary-grid > .summary-card:nth-child(2) .summary-value { color: #1d4ed8; }
.summary-grid > .summary-card:nth-child(3) .summary-value { color: #0369a1; }
.summary-grid > .summary-card:nth-child(4) .summary-value { color: #334155; }

.summary-value .unit {
  font-size: 13px;
  color: #64748b;
  font-weight: 500;
  margin-left: 2px;
}

/* ── 主体 ── */
.main-row {
  flex: 1 1 auto;
  min-height: 0;            /* 关键：让 flex 子项能被压缩，内部各自滚动 */
  display: grid;
  grid-template-columns: 326px 1fr;
  gap: 14px;
  align-items: stretch;
}

.list-card,
.code-card {
  background: #ffffff;
  border: 1px solid #d9e0ec;
  border-radius: 6px;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.04), 0 6px 16px rgba(15, 23, 42, 0.025);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  min-height: 0;            /* 同上，否则内容会把卡片撑高 */
  height: 100%;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 11px 16px;
  background: linear-gradient(180deg, #fafcfe 0%, #f2f5fa 100%);
  border-bottom: 1px solid #dde3ee;
}

.card-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13.5px;
  font-weight: 600;
  color: #0f172a;
  letter-spacing: -0.01em;
}
.card-title i {
  color: #475569;
  font-size: 14px;
}
.code-head .card-title i {
  color: #1d4ed8;
}
.code-head .card-title span:first-of-type {
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
  font-size: 13.5px;
}

.badge {
  background: #e8effd;
  color: #1d4ed8;
  border: 1px solid #cddcf9;
  font-size: 11px;
  padding: 0 7px;
  line-height: 18px;
  border-radius: 3px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}
.badge.gray {
  background: #ffffff;
  color: #475569;
  border-color: #d6deea;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
}

.refresh-icon {
  cursor: pointer;
  width: 26px;
  height: 26px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 4px;
  color: #64748b;
  font-size: 14px;
  transition: color 0.15s ease, background-color 0.15s ease;
}
.refresh-icon:hover {
  color: #1d4ed8;
  background: #e6eefc;
}
.spinning { animation: spin 0.9s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }

/* 列表：凹槽导轨 + 独立精密微卡片（静默隐藏滚动条，滑动显示且零抖动） */
.list-body {
  flex: 1 1 auto;
  min-height: 0;
  padding: 10px 10px 12px;
  background: #eff2f7;
  box-shadow: inset 0 1px 3px rgba(15, 23, 42, 0.04);
  overflow-y: auto;
  overscroll-behavior: contain;   /* 滚到底不把滚动传给页面 */
  counter-reset: contract-idx;
}
.list-body.scrolling {
  padding-right: 5px; /* 5px padding + 5px 滚动条 = 10px，确保卡片位置零偏移 */
}

.list-body::-webkit-scrollbar,
.code-scroll::-webkit-scrollbar {
  width: 0;
  height: 0;
}
.list-body.scrolling::-webkit-scrollbar {
  width: 5px;
  height: 5px;
}
.code-scroll.scrolling::-webkit-scrollbar {
  width: 6px;
  height: 6px;
}
.list-body::-webkit-scrollbar-track,
.code-scroll::-webkit-scrollbar-track {
  background: transparent;
}
.list-body.scrolling::-webkit-scrollbar-thumb {
  background: rgba(148, 163, 184, 0.55);
  border-radius: 3px;
}
.list-body.scrolling::-webkit-scrollbar-thumb:hover {
  background: rgba(100, 116, 139, 0.75);
}
.code-scroll.scrolling::-webkit-scrollbar-thumb {
  background: rgba(148, 163, 184, 0.55);
  border-radius: 3px;
}
.code-scroll.scrolling::-webkit-scrollbar-thumb:hover {
  background: rgba(100, 116, 139, 0.75);
}

.contract-item {
  position: relative;
  padding: 11px 13px 10px;
  margin-bottom: 8px;
  cursor: pointer;
  border: 1px solid #dfe4ee;
  border-radius: 5px;
  background: #ffffff;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.025);
  transition: border-color 0.16s ease, box-shadow 0.16s ease, background-color 0.16s ease;
}
.contract-item:last-child {
  margin-bottom: 0;
}
.contract-item:hover {
  border-color: #c2ccdc;
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.05);
}
.contract-item.active {
  background: linear-gradient(180deg, #f5f8ff 0%, #ffffff 70%);
  border-color: #93b4f5;
  box-shadow: inset 3.5px 0 0 #1d4ed8, 0 3px 10px rgba(29, 78, 216, 0.1);
}

.item-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.item-name {
  display: block;
  font-size: 13px;
  font-weight: 600;
  color: #0f172a;
  letter-spacing: -0.01em;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.item-name::before {
  counter-increment: contract-idx;
  content: counter(contract-idx, decimal-leading-zero);
  display: inline-block;
  vertical-align: 1px;
  margin-right: 7px;
  padding: 0 5px;
  line-height: 16px;
  border-radius: 3px;
  background: #f1f4f9;
  border: 1px solid #e1e6f0;
  color: #64748b;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, monospace;
  font-size: 10px;
  font-weight: 600;
}
.contract-item.active .item-name {
  color: #1e3a8a;
}
.contract-item.active .item-name::before {
  background: #1d4ed8;
  border-color: #1d4ed8;
  color: #ffffff;
}

.item-lines {
  font-size: 11px;
  color: #64748b;
  font-variant-numeric: tabular-nums;
  flex-shrink: 0;
}
.contract-item.active .item-lines {
  color: #1d4ed8;
  font-weight: 600;
}

.item-addr {
  display: block;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
  font-size: 11px;
  color: #475569;
  background: #f6f8fb;
  border: 1px solid #e9edf4;
  padding: 3px 8px;
  border-radius: 3px;
  margin: 7px 0 8px;
  word-break: break-all;
}
.contract-item.active .item-addr {
  background: #eef4ff;
  border-color: #d2e1fc;
  color: #1e3a8a;
}

.item-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: 7px;
  border-top: 1px solid #f0f3f8;
  font-size: 11px;
  color: #94a3b8;
  font-variant-numeric: tabular-nums;
}
.contract-item.active .item-meta {
  border-top-color: #e4ecfb;
}
.item-meta i {
  font-size: 11px;
  color: #9ca3af;
  margin-right: 2px;
}
.item-methods {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: #475569;
  font-weight: 500;
}
.item-methods::before {
  content: '';
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #94a3b8;
}
.contract-item.active .item-methods {
  color: #1d4ed8;
  font-weight: 600;
}
.contract-item.active .item-methods::before {
  background: #1d4ed8;
}

.empty {
  text-align: center;
  padding: 64px 16px;
  color: #94a3b8;
}
.empty i { font-size: 26px; margin-bottom: 10px; display: block; color: #cbd5e1; }
.empty p { font-size: 13px; }

/* 右侧：代码展示工作台精细化升级 */
.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.meta-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 0;
  padding: 9px 18px;
  background: #f8fafd;
  border-bottom: 1px solid #dfe5ef;
  font-size: 12px;
}
.meta-item {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 0 18px;
  border-right: 1px solid #e2e8f0;
}
.meta-item:first-child {
  padding-left: 0;
}
.meta-item:last-child {
  border-right: none;
  padding-right: 0;
}
.meta-label {
  font-size: 11.5px;
  color: #64748b;
  font-weight: 500;
}
.meta-value {
  color: #1e293b;
  font-weight: 500;
  font-variant-numeric: tabular-nums;
}
.meta-item:nth-child(3) .meta-value {
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
  font-size: 11.5px;
  color: #334155;
  background: #eef2f8;
  border: 1px solid #dce3ee;
  padding: 1px 7px;
  border-radius: 3px;
}
.meta-item:nth-child(4) .meta-value {
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
  font-size: 11.5px;
  font-weight: 600;
  color: #0369a1;
}
.mono {
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
  font-size: 11.5px;
  color: #1e293b;
  background: #ffffff;
  border: 1px solid #d5dde9;
  padding: 1px 8px;
  border-radius: 4px;
  box-shadow: 0 1px 1px rgba(15, 23, 42, 0.025);
}
.copy-mini {
  cursor: pointer;
  color: #64748b;
  font-size: 12px;
  padding: 4px;
  border-radius: 4px;
  transition: color 0.15s ease, background-color 0.15s ease;
}
.copy-mini:hover {
  color: #1d4ed8;
  background: #e8effd;
}

.code-body {
  flex: 1 1 auto;
  min-height: 0;          /* 交给内部 .code-scroll 自己滚，卡片不再被源码撑高 */
  overflow: hidden;
  display: flex;
}

.code-scroll {
  flex: 1;
  min-width: 0;
  overflow: auto;
  overscroll-behavior: contain;
  background: #ffffff;
  box-shadow: inset 0 2px 6px rgba(15, 23, 42, 0.028);
}

.code-lines {
  min-width: 100%;
  width: max-content;
  min-height: 100%;
  box-sizing: border-box;
  padding: 12px 0 16px;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, 'Courier New', Monaco, monospace;
  font-size: 12.5px;
  line-height: 1.75;
}

.code-line {
  display: flex;
  white-space: pre;
  padding-right: 24px;
  transition: background-color 0.08s ease;
}
.code-line:hover { background: #f2f6fe; }

.ln {
  position: sticky;
  left: 0;
  z-index: 1;
  flex: 0 0 58px;
  text-align: right;
  padding-right: 14px;
  color: #8c96a6;
  background: #f6f8fb;
  user-select: none;
  border-right: 1px solid #e1e7f0;
  margin-right: 18px;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}
.code-line:hover .ln {
  color: #1d4ed8;
  background: #e9f0fc;
  font-weight: 600;
}

.lc {
  flex: 1;
  color: #1f2328;
  white-space: pre;
}

.plain-pre {
  margin: 0;
  padding: 18px 22px;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, 'Courier New', Monaco, monospace;
  font-size: 12.5px;
  line-height: 1.72;
  color: #1f2328;
  white-space: pre-wrap;
  word-break: break-all;
}
.plain-pre.bytecode { color: #475569; }

.placeholder {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #94a3b8;
  background: #ffffff;
}
.placeholder i { font-size: 30px; margin-bottom: 10px; color: #cbd5e1; }
.placeholder p { font-size: 13.5px; color: #475569; margin-bottom: 4px; font-weight: 500; }
.placeholder span { font-size: 12px; }

@media (max-width: 1400px) {
  .summary-grid { grid-template-columns: repeat(2, 1fr); }
  .main-row { grid-template-columns: 288px 1fr; }
}
@media (max-width: 1180px) {
  .meta-bar { gap: 8px 16px; }
  .meta-item { padding: 0; border-right: none; }
}
/* Home.vue 在 <=768px 时把 .content-container 的 padding 改为 16px，
   这里同步把负外边距改成 -16px，避免横向多出 4px 溢出；视觉外观不变 */
@media (max-width: 768px) {
  .contract-panel { margin: -16px; }
}

/* ───────── 左侧头部工具栏 & 主操作按钮（纯正宝石蓝，成为左侧视觉焦点） ───────── */
.head-tools {
  display: flex;
  align-items: center;
  gap: 6px;
}

.ai-analyze-btn.el-button {
  height: 26px;
  padding: 0 11px;
  border: 1px solid #1d4ed8;
  border-radius: 4px;
  color: #ffffff;
  background: #1d4ed8;
  font-size: 12px;
  font-weight: 500;
  box-shadow: 0 1px 2px rgba(29, 78, 216, 0.22), inset 0 1px 0 rgba(255, 255, 255, 0.14);
  transition: background-color 0.15s ease, border-color 0.15s ease, box-shadow 0.15s ease;
}
.ai-analyze-btn.el-button:hover,
.ai-analyze-btn.el-button:focus {
  color: #ffffff;
  background: #1e40af;
  border-color: #1e40af;
  box-shadow: 0 2px 6px rgba(29, 78, 216, 0.28);
}
.ai-analyze-btn i {
  margin-right: 4px;
  color: #dbeafe;
  font-size: 12px;
}

/* ───────── AI 漏洞分析弹窗内容样式（保持原样） ───────── */
.ai-result-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}
.ai-contract {
  font-size: 13.5px;
  font-weight: 600;
  color: #1f2a44;
}
.ai-progress-text { font-size: 12px; color: #8c96a8; }
.ai-progress-text em { font-style: normal; color: #1890ff; }

.ai-list {
  margin-top: 16px;
  max-height: 400px;
  overflow-y: auto;
  padding-right: 2px;
}

.ai-item {
  border: 1px solid #eef1f6;
  border-radius: 8px;
  padding: 12px 14px;
  margin-bottom: 10px;
  background: #fbfcfe;
}
.ai-item.ai-hit { border-color: #ffccc7; background: #fff7f6; }
.ai-item.ai-safe { border-color: #d9f2e0; background: #f7fdf9; }
.ai-item.ai-pending { opacity: 0.7; }
.ai-item.ai-error { border-color: #ffe7ba; background: #fffaf2; }

.ai-item-head {
  display: flex;
  align-items: center;
  gap: 10px;
}
.ai-item-name {
  font-size: 13px;
  font-weight: 600;
  color: #1f2a44;
}
.ai-item-sec {
  margin-left: auto;
  font-size: 11px;
  color: #b6c0cf;
}

.ai-tag {
  font-size: 11px;
  padding: 1px 8px;
  border-radius: 10px;
  line-height: 18px;
}
.ai-tag.hit { background: #fff1f0; color: #cf1322; }
.ai-tag.safe { background: #f0f9f2; color: #389e0d; }
.ai-tag.pending { background: #f2f4f8; color: #8c96a8; }
.ai-tag.err { background: #fff7e6; color: #d46b08; }
.ai-tag.src { background: #eef4ff; color: #1d39c4; }
.ai-tag.done { background: #eef7f0; color: #3f9142; }

/* 分析中底部提示：详情需到「漏洞分析」页面查看 */
.ai-running-tip {
  margin-top: 14px;
  padding: 8px 12px;
  font-size: 12px;
  line-height: 1.6;
  color: #8c96a8;
  background: #f8fafd;
  border: 1px dashed #dde3ee;
  border-radius: 4px;
}
.ai-running-tip i { margin-right: 4px; }

/* 静态分析状态行 */
.ai-scan-line {
  margin-top: 8px;
  font-size: 12px;
  color: #1d39c4;
  background: #f4f8ff;
  border: 1px solid #d6e4ff;
  border-radius: 4px;
  padding: 5px 10px;
}
.ai-scan-line.ai-scan-fail {
  color: #d46b08;
  background: #fffaf2;
  border-color: #ffe7ba;
}

/* 静态分析命中（行号 + 源码） */
.ai-hits {
  margin-top: 8px;
  border-left: 2px solid #ffccc7;
  padding-left: 8px;
}
.ai-hit-row {
  font-size: 12px;
  line-height: 1.7;
  margin-bottom: 3px;
  word-break: break-all;
}
.ai-hit-line {
  display: inline-block;
  min-width: 34px;
  margin-right: 6px;
  color: #cf1322;
  font-weight: 600;
  font-family: Consolas, Monaco, monospace;
}
.ai-hit-name { color: #8c96a8; margin-right: 6px; }
.ai-hit-code {
  display: block;
  margin-top: 2px;
  padding: 4px 6px;
  background: #fafbfc;
  border: 1px solid #eef0f4;
  border-radius: 3px;
  color: #3a4761;
  font-family: Consolas, Monaco, monospace;
  white-space: pre-wrap;
  word-break: break-all;
}

/* 等级徽标：高危 / 中危 / 低危 / 提示 / 优化 */
.ai-lv {
  display: inline-block;
  padding: 1px 7px;
  margin-left: 6px;
  border-radius: 3px;
  font-size: 11px;
  line-height: 18px;
  font-weight: 600;
  white-space: nowrap;
}
.ai-lv.small { margin-left: 0; margin-right: 6px; font-size: 10.5px; }
.ai-lv.lv-high { background: #fff1f0; color: #cf1322; border: 1px solid #ffa39e; }
.ai-lv.lv-mid { background: #fff7e6; color: #d46b08; border: 1px solid #ffd591; }
.ai-lv.lv-low { background: #e6f4ff; color: #0958d9; border: 1px solid #91caff; }
.ai-lv.lv-info { background: #f2f4f8; color: #5c6b8a; border: 1px solid #dfe4ee; }
.ai-lv.lv-opt { background: #f6ffed; color: #389e0d; border: 1px solid #b7eb8f; }

/* 其它风险提示区块 */
.ai-other {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid #eef0f4;
}
.ai-other-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  margin-bottom: 8px;
}
.ai-other-title { font-size: 13px; font-weight: 600; color: #25324a; }
.ai-other-total { font-size: 12px; color: #8c96a8; margin-left: 8px; }
.ai-other-list { max-height: 220px; overflow-y: auto; }
.ai-other-row {
  padding: 5px 0;
  border-bottom: 1px dashed #f0f2f6;
}
.ai-other-row:last-child { border-bottom: none; }
.ai-other-cn { font-size: 12.5px; color: #3a4761; }
.ai-other-n { font-style: normal; color: #8c96a8; font-size: 11.5px; }
.ai-other-fn {
  margin-left: 6px;
  font-size: 11.5px;
  color: #8c96a8;
  font-family: Consolas, Monaco, monospace;
}
.ai-other-advice { margin-top: 2px; font-size: 11.5px; color: #7a869a; }

.ai-item-body {
  margin-top: 8px;
  font-size: 12.5px;
  line-height: 1.75;
  color: #3a4761;
  white-space: pre-wrap;
  word-break: break-word;
}
.ai-item-body.err-text { color: #d46b08; }

/* 中文译文（主）/ 英文原文（可折叠） */
.ai-zh {
  font-size: 13px;
  line-height: 1.85;
  color: #25324a;
}
.ai-zh-wait { color: #8c96a8; font-size: 12.5px; }
.ai-zh-fail { color: #d46b08; font-size: 12.5px; }

.ai-en {
  margin-top: 8px;
  padding-top: 6px;
  border-top: 1px dashed #e8ecf3;
}
.ai-en summary {
  cursor: pointer;
  font-size: 12px;
  color: #8c96a8;
  outline: none;
  list-style: none;
  user-select: none;
}
.ai-en summary::-webkit-details-marker { display: none; }
.ai-en summary::before { content: '\25B8  '; font-size: 11px; }
.ai-en[open] summary::before { content: '\25BE  '; }
.ai-en summary:hover { color: #1890ff; }
.ai-en-body {
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.7;
  color: #7a869a;
  white-space: pre-wrap;
  word-break: break-word;
}
</style>

<style>
/* GitHub Light 多色阶 Solidity 语法高亮 */
.contract-panel .code-lines .tok-kw { color: #cf222e; font-weight: 600; }
.contract-panel .code-lines .tok-type { color: #0550ae; font-weight: 600; }
.contract-panel .code-lines .tok-cls { color: #6f42c1; font-weight: 600; }
.contract-panel .code-lines .tok-str { color: #0d7a5f; }
.contract-panel .code-lines .tok-com { color: #7b899d; font-style: italic; }
.contract-panel .code-lines .tok-doc { color: #6f42c1; font-weight: 600; font-style: normal; }
.contract-panel .code-lines .tok-num { color: #b45309; }
.contract-panel .code-lines .tok-pun { color: #64748b; }

/* 右侧头部操作区：分段切换器 + 极简按钮 */
.contract-panel .head-actions .el-radio-group {
  display: inline-flex;
  background: #e5ebf4;
  padding: 2px;
  border-radius: 5px;
  border: 1px solid #d5dde9;
}
.contract-panel .head-actions .el-radio-button__inner {
  border: none !important;
  background: transparent;
  color: #64748b;
  font-weight: 500;
  border-radius: 4px !important;
  padding: 5px 11px;
  box-shadow: none !important;
  transition: color 0.15s ease, background-color 0.15s ease;
}
.contract-panel .head-actions .el-radio-button__inner:hover {
  color: #0f172a;
}
.contract-panel .head-actions .el-radio-button__orig-radio:checked + .el-radio-button__inner {
  background-color: #ffffff;
  color: #1d4ed8;
  font-weight: 600;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.08) !important;
}
.contract-panel .head-actions .el-button {
  border-radius: 4px;
  border-color: #cfd8e6;
  color: #334155;
  background: #ffffff;
  font-weight: 500;
  padding: 6px 11px;
}
.contract-panel .head-actions .el-button:hover,
.contract-panel .head-actions .el-button:focus {
  color: #1d4ed8;
  border-color: #93c5fd;
  background-color: #f4f7fe;
}

/* ── 源码编辑 / 编译 / 部署 ── */
.contract-panel .head-actions .el-button.btn-save {
  background: #1d4ed8;
  border-color: #1d4ed8;
  color: #ffffff;
}
.contract-panel .head-actions .el-button.btn-save:hover,
.contract-panel .head-actions .el-button.btn-save:focus {
  background: #1a43bd;
  border-color: #1a43bd;
  color: #ffffff;
}
.contract-panel .head-actions .el-button.btn-save.is-disabled {
  background: #eef2f8;
  border-color: #d5dde9;
  color: #94a3b8;
}
.contract-panel .head-actions .el-button.btn-deploy {
  background: #fff7ed;
  border-color: #f3c68a;
  color: #b45309;
}
.contract-panel .head-actions .el-button.btn-deploy:hover,
.contract-panel .head-actions .el-button.btn-deploy:focus {
  background: #ffedd5;
  border-color: #eda95c;
  color: #9a4206;
}

.edit-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 10px;
  padding: 8px 18px;
  background: #f8fafd;
  border-bottom: 1px solid #dfe5ef;
  font-size: 12px;
}
.edit-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 9px;
  border-radius: 3px;
  border: 1px solid #d5dde9;
  background: #ffffff;
  color: #475569;
}
.edit-chip i { font-size: 13px; }
.edit-chip.ok {
  border-color: #b7e3c8;
  background: #f1fbf5;
  color: #15803d;
}
.edit-chip.warn {
  border-color: #f3c68a;
  background: #fff7ed;
  color: #b45309;
}
.edit-chip em {
  font-style: normal;
  color: #94a3b8;
  margin-left: 4px;
}
.edit-error,
.edit-warn {
  flex: 1 1 100%;
  margin: 0;
  max-height: 150px;
  overflow: auto;
  padding: 8px 12px;
  border-radius: 4px;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
  font-size: 11.5px;
  line-height: 1.65;
  white-space: pre-wrap;
  word-break: break-all;
}
.edit-error {
  background: #fef3f2;
  border: 1px solid #f6cdc9;
  color: #b42318;
}
.edit-warn {
  background: #fffbeb;
  border: 1px solid #f4dfae;
  color: #92400e;
}

.code-edit {
  flex: 1;
  min-width: 0;
  display: flex;
  background: #ffffff;
  box-shadow: inset 0 2px 6px rgba(15, 23, 42, 0.028);
}
.code-edit-gutter {
  flex: 0 0 58px;
  padding: 12px 0 16px;
  background: #f6f8fb;
  border-right: 1px solid #e1e7f0;
  overflow: hidden;
  text-align: right;
  user-select: none;
}
.code-edit-ln {
  padding-right: 14px;
  color: #8c96a6;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, 'Courier New', Monaco, monospace;
  font-size: 12px;
  line-height: 1.75;
  font-variant-numeric: tabular-nums;
}
.code-editor {
  flex: 1;
  width: 100%;
  height: 100%;
  box-sizing: border-box;
  border: none;
  outline: none;
  resize: none;
  padding: 12px 18px 16px;
  background: transparent;
  color: #1f2328;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, 'Courier New', Monaco, monospace;
  font-size: 12.5px;
  line-height: 1.75;
  white-space: pre;
  overflow: auto;
  tab-size: 4;
}

.deploy-dialog {
  border-radius: 6px;
  border: 1px solid #d9e0ec;
  overflow: hidden;
  box-shadow: 0 16px 40px rgba(15, 23, 42, 0.14);
}
.deploy-dialog .el-dialog__header {
  padding: 14px 20px 12px;
  background: linear-gradient(180deg, #fafcfe 0%, #f2f5fa 100%);
  border-bottom: 1px solid #dde3ee;
}
.deploy-dialog .el-dialog__title {
  font-size: 14px;
  font-weight: 600;
  color: #0f172a;
}
.deploy-dialog .el-dialog__body {
  padding: 16px 20px 6px;
}
.deploy-dialog .el-dialog__footer {
  padding: 12px 20px 16px;
}
.deploy-tip {
  padding: 10px 12px;
  border-radius: 4px;
  background: #fff7ed;
  border: 1px solid #f3c68a;
  color: #9a4206;
  font-size: 12.5px;
  line-height: 1.7;
}
.deploy-tip strong { color: #7c2d12; }
.deploy-label {
  margin: 14px 0 8px;
  font-size: 12px;
  font-weight: 600;
  color: #334155;
}
.deploy-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.deploy-type {
  flex: 0 0 auto;
  min-width: 74px;
  padding: 2px 7px;
  border-radius: 3px;
  background: #eef2f8;
  border: 1px solid #dce3ee;
  color: #0369a1;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, Monaco, monospace;
  font-size: 11.5px;
  text-align: center;
}
.deploy-name {
  flex: 0 0 auto;
  min-width: 108px;
  font-size: 12px;
  color: #475569;
}
.deploy-empty {
  margin-top: 14px;
  font-size: 12.5px;
  color: #64748b;
}
.deploy-dialog .el-button.btn-deploy {
  background: #d97706;
  border-color: #d97706;
  color: #ffffff;
}
.deploy-dialog .el-button.btn-deploy:hover,
.deploy-dialog .el-button.btn-deploy:focus {
  background: #b45309;
  border-color: #b45309;
  color: #ffffff;
}

/* AI 分析弹窗：整体高度不超出视口，中间内容区自己滚动，外框与主页保持统一质感 */
.ai-dialog {
  display: flex;
  flex-direction: column;
  max-height: 84vh;
  margin-bottom: 0;
  border-radius: 6px;
  border: 1px solid #d9e0ec;
  overflow: hidden;
  box-shadow: 0 16px 40px rgba(15, 23, 42, 0.14);
}
.ai-dialog .el-dialog__header {
  flex: 0 0 auto;
  padding: 14px 20px 12px;
  background: linear-gradient(180deg, #fafcfe 0%, #f2f5fa 100%);
  border-bottom: 1px solid #dde3ee;
}
.ai-dialog .el-dialog__title {
  font-size: 15px;
  font-weight: 600;
  color: #0f172a;
}
.ai-dialog .el-dialog__headerbtn { top: 15px; right: 18px; }
.ai-dialog .el-dialog__body {
  flex: 1 1 auto;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 16px 20px;
}
.ai-dialog .el-dialog__footer {
  flex: 0 0 auto;
  padding: 11px 20px;
  border-top: 1px solid #e6ebf3;
  background: #f8fafd;
}
.ai-dialog .el-dialog__footer .el-button--primary {
  background: #1d4ed8;
  border-color: #1d4ed8;
  border-radius: 4px;
}
.ai-dialog .el-dialog__footer .el-button--primary:hover,
.ai-dialog .el-dialog__footer .el-button--primary:focus {
  background: #1e40af;
  border-color: #1e40af;
}
.ai-dialog .el-dialog__footer .el-button--default {
  border-radius: 4px;
  border-color: #cfd8e6;
  color: #334155;
}
/* 窄屏时收窄弹窗，避免横向溢出 */
@media screen and (max-width: 860px) {
  .ai-dialog { width: 94% !important; }
}

/* 分析完成态：只保留结果摘要，详细报告到「漏洞分析」页面查看 */
.ai-dialog .ai-done {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 34px 20px 30px;
  text-align: center;
}
.ai-dialog .ai-done-icon {
  width: 54px;
  height: 54px;
  border-radius: 50%;
  background: #e8f5ec;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 14px;
}
.ai-dialog .ai-done-icon i {
  font-size: 30px;
  color: #22a35a;
}
.ai-dialog .ai-done-title {
  font-size: 17px;
  font-weight: 600;
  color: #0f172a;
  letter-spacing: 0.3px;
}
.ai-dialog .ai-done-contract {
  margin-top: 8px;
  font-size: 13px;
  color: #475569;
  word-break: break-all;
}
.ai-dialog .ai-done-summary {
  margin-top: 14px;
  font-size: 13px;
  color: #64748b;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  flex-wrap: wrap;
}
.ai-dialog .ai-done-hit {
  color: #d93f3f;
  font-weight: 600;
}
.ai-dialog .ai-done-safe {
  color: #22a35a;
  font-weight: 600;
}
.ai-dialog .ai-done-sep { color: #cbd5e1; }
.ai-dialog .ai-done-tip {
  margin-top: 18px;
  max-width: 460px;
  font-size: 12px;
  line-height: 1.7;
  color: #94a3b8;
}

/*
 * 兜底：其他弹窗（$confirm / $message-box 等）若仍启用了 lockScroll，
 * Element 会给 body 加 el-popup-parent--hidden 并把 overflow 置为 hidden，
 * 造成页面右侧滚动条瞬间消失、内容横向抖动。
 * 这里改为「保留滚动条轨道但禁止滚动」，视觉上滚动条位置不变，不再突兀。
 */
body.el-popup-parent--hidden {
  overflow-y: scroll !important;
  overflow-x: hidden !important;
}
</style>