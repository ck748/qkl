<template>
  <div class="agv-page">
    <div class="agv-grid">
      <!-- 左上：串口连接 + AGV 控制（合并） + 运动控制 -->
      <div class="area-left">
        <el-card shadow="hover">
          <div slot="header" class="card-header">
            <span>串口连接 & AGV 控制</span>
            <el-tag :type="connected ? 'success' : 'info'" size="small">{{ connected ? '已连接' : '未连接' }}</el-tag>
          </div>
          <el-form label-width="70px">
            <el-form-item label="串口">
              <el-select v-model="portName" placeholder="选择串口" style="width: 190px;" :disabled="connected">
                <el-option v-for="p in ports" :key="p.name" :label="p.name" :value="p.name">
                  <span>{{ p.name }}</span>
                  <span style="float: right; color: #909399; font-size: 12px;">{{ p.description }}</span>
                </el-option>
              </el-select>
              <el-button icon="el-icon-refresh" circle style="margin-left: 6px;" :disabled="connected" @click="loadPorts"></el-button>
            </el-form-item>
            <el-form-item label="操作">
              <el-button v-if="!connected" type="primary" icon="el-icon-link" :loading="connecting" @click="connect">连接</el-button>
              <el-button v-else type="danger" icon="el-icon-switch-button" @click="disconnect">断开</el-button>
              <span v-if="connected" class="muted" style="margin-left: 8px;">{{ portName }}</span>
            </el-form-item>
            <el-form-item label="波特率">
              <span class="muted">9600，8 数据位，1 停止位，无校验（后端托管串口）</span>
            </el-form-item>
          </el-form>
          <!-- AGV 控制按钮 -->
          <div class="agv-btns" style="margin-top: 8px;">
            <el-button type="danger" :disabled="!connected" @click="agvEmergencyStop">急停</el-button>
            <el-button type="warning" :disabled="!connected" @click="agvReset">复位（回1号站）</el-button>
          </div>
        </el-card>

        <!-- 机械臂 + 工作流（合并卡片） -->
        <el-card shadow="hover" class="card-robot">
          <div slot="header" class="card-header">
            <span>机械臂 & 工作流</span>
            <el-tag :type="robotConnected ? 'success' : 'info'" size="small">{{ robotConnected ? '已连接' : '未连接' }}</el-tag>
          </div>
          <div class="robot-row">
            <div class="robot-section">
              <div class="section-title">机械臂</div>
              <div class="robot-btns">
                <el-button v-if="!robotConnected" type="primary" icon="el-icon-link" :loading="robotConnecting" @click="connectRobot">连接</el-button>
                <el-button v-else type="danger" icon="el-icon-switch-button" @click="disconnectRobot">断开</el-button>
                <el-button :disabled="!robotConnected" @click="robotMoveHome">回原位</el-button>
                <el-button :disabled="!robotConnected" @click="robotMovePhoto">拍照位</el-button>
                <el-button type="danger" :disabled="!robotConnected" @click="robotStop">急停</el-button>
              </div>
            </div>
            <el-divider style="margin: 6px 0;"></el-divider>
            <div class="robot-section">
              <div class="section-title">自动工作流 <el-tag :type="workflowTagType" size="small" style="margin-left:4px;">{{ workflowStateText }}</el-tag></div>
              <div class="muted hint" style="margin-bottom:6px;"></div>
              <div class="workflow-btns">
                <el-button type="success" :disabled="!canStartWorkflow" @click="startWorkflow">启动</el-button>
                <el-button type="warning" :disabled="workflowState === 'IDLE'" @click="stopWorkflow">停止</el-button>
                <el-button @click="resetWorkflow">重置</el-button>
              </div>
            </div>
          </div>
        </el-card>

      </div>

      <!-- 右上：项目流程图 -->
      <el-card shadow="hover" class="card-flow">
        <div slot="header" class="card-header">
          <span>项目流程</span>
          <el-button icon="el-icon-refresh-left" @click="resetFlow">重置流程</el-button>
        </div>
        <div class="flow-wrap">
          <div ref="agvViewer" class="agv-viewer" :class="steps[2].state">
            <div class="viewer-tag">检测数字孪生</div>
          </div>
          <div class="flow-row">
            <template v-for="(s, i) in steps">
              <div :key="'n' + i" class="flow-node" :class="[s.state, { disabled: !canClick(i) }]" @click="clickStep(i)">
                <div class="node-circle"><i :class="stepIcon(i)"></i></div>
                <div class="node-label">{{ s.label }}</div>
                <div class="node-state">{{ stateText(s.state) }}</div>
              </div>
              <div :key="'a' + i" v-if="i < steps.length - 1" class="flow-arrow" :class="{ lit: s.state === 'done' }"></div>
            </template>
          </div>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script>
import * as THREE from 'three';
import { GLTFLoader } from 'three/examples/jsm/loaders/GLTFLoader.js';
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js';
import { RoundedBoxGeometry } from 'three/examples/jsm/geometries/RoundedBoxGeometry.js';
import axios from 'axios';
import gsap from 'gsap';

// ==================== 机械臂上方的区块链（3D 悬浮链） ====================
const CHAIN_Y = 4.5;        // 链悬浮高度（机械臂正上方，机械臂实测顶部约 3.3m）
const CHAIN_MAX = 5;        // 链上同时显示的区块数量（超出后最旧的淡出）
const CHAIN_SLOT = 1.7;     // 相邻区块间距
const CHAIN_BLOCK = 1.0;    // 区块边长

// 到达这三个区域时各出一个新块：步骤索引 → 区域信息
// 第 1 个块改为在 AGV 到达 2 号站检测点位时出块（小车默认就在上料区，工作流启动时不再出块）
const ZONE_META = {
  0: { name: '到达检测区', color: 0x38bdf8, css: '#38bdf8' },
  3: { name: '检测完成', color: 0x22c55e, css: '#22c55e' },
  4: { name: '分拣已完成', color: 0xf59e0b, css: '#f59e0b' }
};

export default {
  name: 'AgvControl',
  data() {
    return {
      portName: '',
      ports: [],
      statusPollTimer: null,
      connected: false,
      connecting: false,
      stationLoading: 1,
      stationDetect: 2,
      steps: [
        { label: '到达上料区', state: 'pending' },
        { label: '到达检测区', state: 'pending' },
        { label: '检测中', state: 'pending' },
        { label: '检测完成', state: 'pending' },
        { label: '分拣已完成', state: 'pending' }
      ],
      pendingStep: -1,
      pendingStation: null,
      status: null,
      lastUpdate: '',
      agvMode: null,  // AGV当前工作模式：0=普通(基础) 1=站点编辑 2=站点召回
      agvSpeed: 500,  // AGV设定速度(米/小时)
      // 机械臂控制数据
      robotConnected: false,
      robotConnecting: false,
      workflowState: 'IDLE',
      previousWorkflowState: 'IDLE',
      workflowPollTimer: null,
      // 机械臂控制数据
      // 每一节均支持: 转台左右 / 肘部前伸下压与左右 / 头部下压与左右 / 相机前伸与左右平移
      robotAngles: {
        turntableYaw: 0,   // 转台左右(绕 Y)
        elbowPitch: 0,     // 肘部向前/下压(绕 X, 负值为前压)
        elbowYaw: 0,       // 肘部左右(绕 Y)
        elbowRoll: 0,      // 肘部侧倾(绕 Z)
        headPitch: 0,      // 头部低头/下压(绕 X, 负值为下压)
        headYaw: 0,        // 头部左右(绕 Y)
        cameraX: 0,        // 相机左右平移(米)
        cameraOut: 0       // 相机向前伸出(米)
      }
    };
  },
  computed: {
    canControl() {
      return this.connected;
    },
    canStartWorkflow() {
      return this.connected && this.robotConnected &&
        (this.workflowState === 'IDLE' || this.workflowState === 'COMPLETED' || this.workflowState === 'ERROR');
    },
    workflowStateText() {
      const map = {
        IDLE: '空闲',
        AGV_TO_STATION2: 'AGV→2号站',
        SCANNING: '28点位扫描中',
        COMPLETED: '已完成',
        ERROR: '异常'
      };
      return map[this.workflowState] || this.workflowState;
    },
    workflowTagType() {
      const map = {
        IDLE: 'info',
        AGV_TO_STATION2: '',
        SCANNING: 'warning',
        COMPLETED: 'success',
        ERROR: 'danger'
      };
      return map[this.workflowState] || 'info';
    },
    view() {
      const s = this.status;
      const d = '--';
      return {
        battery: s ? s.battery + '%' : d,
        realSpeed: s ? s.realSpeed + ' 米/小时' : d,
        setSpeed: s ? s.setSpeed + ' 米/小时' : d,
        currentStation: s ? (s.currentStation || d) : d,
        targetStation: s ? (s.targetStation || d) : d,
        mode: s ? this.modeText(s.mode) : d,
        run: s ? this.runText(s) : d,
        runClass: s ? (s.stopFlag ? 'warn' : 'ok') : '',
        arriveStop: s ? (s.arriveStop ? '是' : '否') : d,
        obstacleStop: s ? (s.obstacleStop ? '是' : '否') : d,
        cmdStop: s ? (s.cmdStop ? '是' : '否') : d,
        charging: s ? (s.charging === 1 ? '充电中' : '未充电') : d
      };
    }
  },
  watch: {
    steps: {
      deep: true,
      handler() {
        this.checkZones();
      }
    }
  },
  mounted() {
    this.initAgv();
    this.loadPorts();
    this.fetchStatus();
    this.startStatusPolling();
  },
  beforeDestroy() {
    this.stopStatusPolling();
    this.stopWorkflowPolling();
    this.disposeAgv();
  },
  methods: {
    stepIcon(i) {
      return ['el-icon-box', 'el-icon-view', 'el-icon-loading', 'el-icon-circle-check', 'el-icon-finished'][i];
    },
    stateText(state) {
      return { pending: '未开始', active: '进行中', done: '已完成' }[state];
    },
    modeText(m) {
      return ['普通模式', '站点编辑', '站点召回'][m] || '-';
    },
    runText(s) {
      if (!s.stopFlag) return '行驶中';
      if (s.obstacleStop) return '障碍停止';
      if (s.arriveStop) return '到站停止';
      if (s.cmdStop) return '指令停止';
      return '停止';
    },
    canClick(i) {
      return true;
    },

    async loadPorts() {
      try {
        const res = await axios.get('api/agv/ports');
        if (res.data.code === 200) {
          this.ports = res.data.data || [];
          if (!this.portName && this.ports.length === 1) {
            this.portName = this.ports[0].name;
          }
        }
      } catch (e) {
        this.ports = [];
        this.$message.warning('无法获取串口列表，请确认后端服务已启动');
      }
    },
    async fetchStatus() {
      try {
        const res = await axios.get('api/agv/status');
        if (res.data.code === 200) {
          const d = res.data.data || {};
          this.connected = !!d.connected;
          if (d.portName) this.portName = d.portName;
          if (d.status) {
            this.status = d.status;
            this.lastUpdate = d.lastStatusTime ? new Date(d.lastStatusTime).toLocaleTimeString() : '';
          }
        }
      } catch (e) { /* 后端未启动 */ }
    },
    startStatusPolling() {
      this.stopStatusPolling();
      this.statusPollTimer = setInterval(() => {
        if (this.connected) {
          this.fetchStatus();
        }
      }, 1000);
    },
    stopStatusPolling() {
      if (this.statusPollTimer) {
        clearInterval(this.statusPollTimer);
        this.statusPollTimer = null;
      }
    },

    async connect() {
      if (!this.portName) {
        this.$message.warning('请先选择串口');
        return;
      }
      this.connecting = true;
      try {
        const res = await axios.post('api/agv/connect', { portName: this.portName });
        if (res.data.code === 200) {
          this.connected = true;
          this.startStatusPolling();
          this.$message.success('串口已连接');
        } else {
          this.$message.error(res.data.message || '连接失败');
        }
      } catch (e) {
        this.$message.error('连接失败：后端服务未启动或请求异常');
      } finally {
        this.connecting = false;
      }
    },
    async disconnect() {
      try {
        await axios.post('api/agv/disconnect');
      } catch (e) { /* ignore */ }
      this.connected = false;
      this.status = null;
      this.lastUpdate = '';
      this.stopStatusPolling();
    },

    async sendCmd(sub, p1, p2) {
      try {
        console.log(`[AGV] 发送指令: sub=0x${sub.toString(16).padStart(2,'0')} p1=0x${p1.toString(16).padStart(2,'0')} p2=0x${p2.toString(16).padStart(2,'0')}`);
        const res = await axios.post('api/agv/command', { sub, p1, p2 });
        console.log('[AGV] 响应:', res.data);
        return res.data.code === 200;
      } catch (e) {
        console.error('[AGV] 指令发送异常:', e);
        this.$message.error('指令发送失败：后端服务未启动或串口未连接');
        return false;
      }
    },
    queryStatus() {
      axios.post('api/agv/command', { query: true })
        .catch(() => this.$message.warning('查询失败，串口可能未连接'));
    },

    /** AGV 站点导航（sub=0x9D） */
    async agvGoStation(station) {
      const ok = await this.sendCmd(0x9D, station, 0x00);
      if (ok) this.$message.success(`已发送目标站点 ${station}`);
    },

    /** AGV 急停 */
    async agvEmergencyStop() {
      try {
        const res = await axios.post('api/agv/command', { sub: 0x9D, p1: 0, p2: 0x00 });
        // 急停：发送停止指令
        this.$message.warning('AGV 急停指令已发送');
      } catch (e) {
        this.$message.error('急停指令发送失败');
      }
    },

    /** AGV 复位（回 1 号站） */
    async agvReset() {
      try {
        const res = await axios.post('api/agv/command', { sub: 0x9D, p1: 1, p2: 0x00 });
        if (res.data.code === 200) {
        //  this.$message.success('AGV 正在返回 1 号站');
        } else {
          this.$message.error(res.data.message);
        }
      } catch (e) {
        this.$message.error('复位指令发送失败');
      }
    },

    clickStep(i) {
      if (!this.canClick(i)) return;
      for (let j = 0; j < i; j++) {
        if (this.steps[j].state !== 'done') this.steps[j].state = 'done';
      }
      const step = this.steps[i];
      
      // 联动 3D 模型：控制 AGV 行驶到对应站点
      if (this._agvModel) {
        const pos = this._agvModel.position;
        gsap.killTweensOf(pos);
        if (i === 1) {
          // "到达检测区"（2号站）：沿共用线移动到机械臂正前方(机械臂在 X:0)
          gsap.to(pos, {
            x: 0,
            z: 1.5,
            duration: 2.5,
            ease: 'power1.inOut',
            // 手动流程同样在小车到达 2 号站点位的瞬间出第 1 个块
            onComplete: () => {
              if (!this._minted) this._minted = {};
              if (!this._minted[0]) {
                this._minted[0] = true;
                this.mintBlock(0);
              }
            }
          });
        } else if (i === 3) {
          // "检测完成"：移动到分岔口前(X: 1.2)
          gsap.to(pos, {
            x: 1.2,
            z: 1.5,
            duration: 1.5,
            ease: 'power1.inOut'
          });
        } else if (i === 4) {
          // "分拣已完成"：沿划痕线驶到岔口后继续向前，停在支线前端划痕区(7, 4.5)
          gsap.to(pos, {
            x: 7.0,
            z: 4.5,
            duration: 3.0,
            ease: 'power1.inOut'
          });
        }
      }

      if (i === 0 || i === 1) {
        // 到达上料区 / 到达检测区：仅更新流程状态
        step.state = 'active';
      } else if (i === 2) {
        // "检测中"：启动机械臂检测动作(左右俯身 + 相机左右移动拍照)
        step.state = 'active';
        this.runInfiniteInspectionAnimation(true);
      } else if (i === 3) {
        // "检测完成"：停止机械臂并复位
        this.stopInspection();
        step.state = 'done';
      } else if (i === 4) {
        // "分拣已完成"
        step.state = 'done';
      }
    },

    // 兼容旧调用：只做左右拍照的循环动作
    runInspectionAnimation() {
      this.runInfiniteInspectionAnimation(true);
    },

    /**
     * "检测中"扫描控制器 - 可随时重触发。
     * 轨迹(每轮只执行一次下压):
     *   复位 → 转台转到左侧起点 → 下压一次(elbowPitch + headPitch + cameraOut)
     *   → 保持下压, 从左往右停靠 7 次(含第 1 次)并拍照
     *   → 到右端后返回, 右端第 1 次已算一次, 再停靠 6 次并拍照
     *   → 抬起复位, 准备下一轮
     * @param {boolean} loop
     */
    runInfiniteInspectionAnimation(loop = false) {
      // 每次触发都先彻底停掉上一轮,再开新一轮
      this.stopInspection();
      this._scanning = true;
      this._scanLoop = !!loop;

      // 左右扫描停靠点: 共 7 次(含左端第 1 次), 从最左到最右均匀分布
      const photoCount = 7;
      const stops = [];
      for (let i = 0; i < photoCount; i++) {
        const t = photoCount === 1 ? 0 : i / (photoCount - 1);
        stops.push({
          yaw: 28 - t * 56,        // 转台角度: 28°(最左) → -28°(最右)
          camX: -0.15 + t * 0.30,  // 相机平移: -0.15(最左) → 0.15(最右)
          side: 'p' + (i + 1)
        });
      }
      // 从当前站位连续扫到下一站位, 到位后停留拍照
      const sweep = (tl, next) => {
        tl.to(this.robotAngles, {
          turntableYaw: next.yaw,
          cameraX: next.camX,
          duration: 0.8,
          ease: 'power1.inOut'
        })
        .add(() => this.onPhoto(next.side))
        .to({}, { duration: 0.45 });
      };
      const run = () => {
        if (!this._scanning) return;
        const tl = gsap.timeline({
          onComplete: () => { if (this._scanLoop && this._scanning) run(); }
        });
        this._scanTl = tl;

        // 0) 复位到初始姿态
        tl.to(this.robotAngles, {
          turntableYaw: 0, elbowPitch: 0, elbowYaw: 0, elbowRoll: 0,
          headPitch: 0, headYaw: 0, cameraX: 0, cameraOut: 0,
          duration: 0.4, ease: 'power2.out'
        })
        // 1) 转台转到左侧站位（扫描起点）
        .to(this.robotAngles, {
          turntableYaw: stops[0].yaw,
          cameraX: stops[0].camX,
          duration: 0.8,
          ease: 'power1.inOut'
        })
        // 2) 执行一次下压; 下压后保持到两次往返扫描完成再抬起
        .to(this.robotAngles, {
          elbowPitch: 10, headPitch: 10, cameraOut: 0.22,
          duration: 0.9, ease: 'power2.out'
        })
        .add(() => this.onPhoto(stops[0].side))
        .to({}, { duration: 0.4 });
        // 3) 保持下压, 从左往右停靠并拍照: p1(已拍) → p2 ... → p7(右端)
        for (let i = 1; i < stops.length; i++) {
          sweep(tl, stops[i]);
        }
        // 4) 到右端后返回: p7 第 1 次已算一次, 再停靠 6 次: p6 → ... → p1
        for (let i = stops.length - 2; i >= 0; i--) {
          sweep(tl, stops[i]);
        }
        // 5) 抬起复位并回中, 准备下一轮
        tl.to(this.robotAngles, {
          turntableYaw: 0, elbowPitch: 0, headPitch: 0, cameraX: 0, cameraOut: 0,
          duration: 1.0, ease: 'power2.inOut'
        });
      };
      run();
    },

    onPhoto(side) {
      // 在这里接你的真实拍照逻辑：后端拍照指令 / 前端截图 / 事件通知
      const sideText = {
        p1: '第1次停靠(最左)',
        p2: '第2次停靠',
        p3: '第3次停靠',
        p4: '第4次停靠',
        p5: '第5次停靠',
        p6: '第6次停靠',
        p7: '第7次停靠(最右)'
      }[side] || side;
      console.log(`拍照：${sideText}`);
      this.$emit('photo', side);
    },

    stopInspection() {
      this._scanning = false;
      if (this._scanTl) {
        this._scanTl.kill();
        this._scanTl = null;
      }
      gsap.killTweensOf(this.robotAngles);
      Object.assign(this.robotAngles, {
        turntableYaw: 0, elbowPitch: 0, elbowYaw: 0, elbowRoll: 0,
        headPitch: 0, headYaw: 0, cameraX: 0, cameraOut: 0
      });
    },

    completeStep(i) {
      if (i >= 0 && i < this.steps.length) this.steps[i].state = 'done';
      this.pendingStep = -1;
      this.pendingStation = null;
    },

    // ==================== 机械臂控制 ====================
    async connectRobot() {
      this.robotConnecting = true;
      try {
        const res = await axios.post('api/aubo/connect');
        if (res.data.code === 200) {
          this.robotConnected = true;
          this.$message.success('机械臂已连接');
        } else {
          this.$message.error(res.data.message || '连接失败');
        }
      } catch (e) {
        this.$message.error('机械臂连接失败：请确认控制器IP(192.168.1.6)可达');
      } finally {
        this.robotConnecting = false;
      }
    },
    async disconnectRobot() {
      try {
        await axios.post('api/aubo/disconnect');
      } catch (e) { /* ignore */ }
      this.robotConnected = false;
    },
    async setDO(index, value) {
      try {
        const res = await axios.post('api/aubo/setDO', { index, value });
        if (res.data.code === 200) {
          this.$message.success(`DO${index} = ${value ? '开' : '关'}`);
        } else {
          this.$message.error(res.data.message);
        }
      } catch (e) {
        this.$message.error('DO 设置失败');
      }
    },
    async robotMoveHome() {
      try {
        const res = await axios.post('api/aubo/photo/moveToHome');
        res.data.code === 200 ? this.$message.success('已回原位') : this.$message.error(res.data.message);
      } catch (e) { this.$message.error('移动失败'); }
    },
    async robotMovePhoto() {
      try {
        const res = await axios.post('api/aubo/photo/moveToPosition');
        res.data.code === 200 ? this.$message.success('已到拍照位') : this.$message.error(res.data.message);
      } catch (e) { this.$message.error('移动失败'); }
    },
    async robotStop() {
      try {
        const res = await axios.post('api/aubo/stop');
        res.data.code === 200 ? this.$message.success('已发送急停') : this.$message.error(res.data.message);
      } catch (e) { this.$message.error('急停失败'); }
    },

    // ==================== 工作流控制 ====================
    async startWorkflow() {
      try {
        const res = await axios.post('api/workflow/start');
        if (res.data.code === 200) {
          this.$message.success('工作流已启动');
          // 重置前序状态，确保首次状态变迁能被检测到
          this.previousWorkflowState = 'IDLE';
          this.startWorkflowPolling();
        } else {
          this.$message.error(res.data.message);
        }
      } catch (e) { this.$message.error('启动失败'); }
    },
    async stopWorkflow() {
      try {
        await axios.post('api/workflow/stop');
        this.$message.success('工作流已停止');
        this.stopWorkflowPolling();
        this.stopInspection();
      } catch (e) { /* ignore */ }
    },
    async resetWorkflow() {
      try {
        await axios.post('api/workflow/reset');
        this.workflowState = 'IDLE';
        this.previousWorkflowState = 'IDLE';
        this.resetFlow();
        this.$message.success('工作流已重置');
      } catch (e) { /* ignore */ }
    },
    startWorkflowPolling() {
      this.stopWorkflowPolling();
      this.workflowPollTimer = setInterval(() => this.fetchWorkflowStatus(), 1000);
    },
    stopWorkflowPolling() {
      if (this.workflowPollTimer) {
        clearInterval(this.workflowPollTimer);
        this.workflowPollTimer = null;
      }
    },
    async fetchWorkflowStatus() {
      try {
        const res = await axios.get('api/workflow/status');
        if (res.data.code === 200 && res.data.data) {
          const newState = res.data.data.state;
          this.workflowState = newState;
          // 检测状态变迁 → 联动数字孪生
          if (newState !== this.previousWorkflowState) {
            this.syncDigitalTwin(newState);
            this.previousWorkflowState = newState;
          }
          if (newState === 'COMPLETED' || newState === 'ERROR') {
            this.stopWorkflowPolling();
          }
        }
      } catch (e) { /* ignore */ }
    },

    /**
     * 根据工作流状态自动驱动数字孪生 3D 场景
     * 状态变迁时自动：移动 AGV 模型 / 启停机械臂扫描 / 更新流程步骤
     */
    syncDigitalTwin(state) {
      console.log('[DigitalTwin] 状态变迁 →', state);
      switch (state) {
        case 'AGV_TO_STATION2': {
          // AGV 从 1 号站（上料区）驶向检测区（2号站，机械臂正前方 X:0）
          this.animateAgvTo(0, 1.5, 6);
          // 更新流程步骤: 到达上料区→完成, 到达检测区→进行中
          this.setStepsDone(0);
          this.setStepActive(1);
          break;
        }
        case 'SCANNING': {
          // AGV 停在检测区，机械臂开始扫描动画
          this.animateAgvTo(0, 1.5, 0);
          this.setStepsDone(1);
          this.setStepActive(2);
          this.runInfiniteInspectionAnimation(true);
          break;
        }
        case 'COMPLETED': {
          // 拍照完成：停止机械臂动画，AGV 留在检测区，不再驶向7号站（分拣区）
          this.stopInspection();
          this.setStepsDone(3);
          this.setStepActive(4);
          setTimeout(() => this.setStepDone(4), 1500);
          break;
        }
        case 'ERROR': {
          // 异常：停止所有动画
          this.stopInspection();
          break;
        }
        case 'IDLE': {
          // 空闲：不做额外操作（由 resetFlow 处理复位）
          break;
        }
      }
    },

    /** AGV 模型平滑移动到目标位置 */
    animateAgvTo(x, z, duration) {
      if (!this._agvModel) return;
      const pos = this._agvModel.position;
      gsap.killTweensOf(pos);
      gsap.to(pos, {
        x, z,
        duration: duration || 3,
        ease: 'power1.inOut'
      });
    },

    /** AGV 沿划痕线驶到岔口后继续向前，停在支线前端划痕区(7, 4.5) */
    animateAgvToSortZone() {
      if (!this._agvModel) return;
      const pos = this._agvModel.position;
      gsap.killTweensOf(pos);
      gsap.to(pos, { x: 7.0, z: 4.5, duration: 3.0, ease: 'power1.inOut' });
    },

    /** 将指定索引及之前的步骤标记为 done */
    setStepsDone(upToIndex) {
      for (let j = 0; j <= upToIndex && j < this.steps.length; j++) {
        this.steps[j].state = 'done';
      }
    },
    /** 将指定步骤标记为 active */
    setStepActive(index) {
      if (index >= 0 && index < this.steps.length) {
        this.steps[index].state = 'active';
      }
    },
    /** 将指定步骤标记为 done */
    setStepDone(index) {
      if (index >= 0 && index < this.steps.length) {
        this.steps[index].state = 'done';
      }
    },

    resetFlow() {
      this.steps.forEach(s => { s.state = 'pending'; });
      this.pendingStep = -1;
      this.pendingStation = null;
      this.previousWorkflowState = 'IDLE';
      // 流程重置后三个区域可以重新出块，但区块高度只增不减
      this._minted = {};
      if (this._jointNodes) this.stopInspection();
      
      // 流程重置时，让 AGV 回到起点上料区 (X: -7)
      if (this._agvModel) {
        gsap.killTweensOf(this._agvModel.position);
        gsap.to(this._agvModel.position, {
          x: -7,
          z: 1.5,
          duration: 1.5,
          ease: 'power1.inOut'
        });
      }
    },

    initAgv() {
      const el = this.$refs.agvViewer;
      if (!el || !el.clientWidth) return;

      const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true });
      renderer.setPixelRatio(window.devicePixelRatio || 1);
      renderer.setSize(el.clientWidth, el.clientHeight);
      renderer.outputColorSpace = THREE.SRGBColorSpace;
      renderer.toneMapping = THREE.ACESFilmicToneMapping;
      el.appendChild(renderer.domElement);

      const scene = new THREE.Scene();
      const camera = new THREE.PerspectiveCamera(40, el.clientWidth / el.clientHeight, 0.1, 100);
      // 俯视整个检测工位。视线抬高到 y=2 并略微拉远，为机械臂上方的区块链留出画面空间
      camera.position.set(0, 13, 12.5);
      camera.lookAt(0, 2.0, 0);

      const controls = new OrbitControls(camera, renderer.domElement);
      controls.enableDamping = true;
      controls.target.set(0, 2.0, 0);

      scene.add(new THREE.AmbientLight(0xffffff, 2.5)); // 增强环境光，让整体更亮
      const dirLight = new THREE.DirectionalLight(0xffffff, 3.5); // 增强平行光
      dirLight.position.set(5, 10, 7.5);
      scene.add(dirLight);

      // 1. 添加统一颜色的实体地面(放大铺满整个可视区域, 避免露出外围深色地面)
      const floorGeo = new THREE.PlaneGeometry(60, 60);
      const floorMat = new THREE.MeshStandardMaterial({ color: 0x4a5568, roughness: 0.7 }); // 改为亮灰蓝色
      const floor = new THREE.Mesh(floorGeo, floorMat);
      floor.rotation.x = -Math.PI / 2;
      scene.add(floor);

      // 2. 叠加科技感网格
      const grid = new THREE.GridHelper(20, 20, 0x00e5ff, 0x2a3542);
      grid.position.y = 0.01; // 稍微抬高防止 Z-fighting
      grid.material.opacity = 0.15;
      grid.material.transparent = true;
      scene.add(grid);
      scene.add(this.buildIndustrialScene());
      // 机械臂正上方的区块链
      this.initChain(scene);

      // 3. 添加 AGV 运行轨迹：主线一条直线（z = 1.5）：上料区(X:-7) → 检测区(X:0) → 岔口(X:7)；
      // 另在岔口处一条竖向支线(X:7)两头超出主线：后端(远处,左)=合格区(Z:-2.5)，前端(近处,右)=划痕区(Z:4.5)，检测完去划痕区
      // 履带主体(亮蓝色地板轨道, 不受光照影响)
      // 主线范围 [-8.2, 7.0]，长度 15.2，中心点 x = -0.6
      const trackGeo = new THREE.BoxGeometry(15.2, 0.02, 0.4);
      const trackMat = new THREE.MeshBasicMaterial({ color: 0x42a5f5 });
      const track = new THREE.Mesh(trackGeo, trackMat);
      track.position.set(-0.6, 0.02, 1.5);
      scene.add(track);
      // 竖向支线：合格区(7, -2.5) → 岔口(7, 1.5) → 划痕区(7, 4.5)，两头超出主线
      const branchGeo = new THREE.BoxGeometry(0.4, 0.02, 7.4);
      const branch = new THREE.Mesh(branchGeo, trackMat);
      branch.position.set(7.0, 0.02, 1.0);
      scene.add(branch);

      // 放置一段引导线的辅助函数
      const tape = (len, color, x, z, angleY) => {
        const m = new THREE.Mesh(
          new THREE.BoxGeometry(len, 0.025, 0.05),
          new THREE.MeshBasicMaterial({ color })
        );
        m.position.set(x, 0.026, z);
        if (angleY) m.rotation.y = angleY;
        scene.add(m);
      };
      // 共用引导线(金色): 上料区(X:-7) → 检测区(X:0) → 分岔口(X:1.2)
      tape(8.2, 0xffd700, -2.9, 1.5);
      // 划痕线(橙): 分岔口(X:1.2) → 岔口(X:7.0)，再接前端支线到划痕区(Z:4.5)
      tape(5.8, 0xe6a23c, 4.1, 1.5);
      tape(3.0, 0xe6a23c, 7.0, 3.0, Math.PI / 2);
      // 合格线(绿): 后端支线，岔口(Z:1.5) → 合格区(Z:-2.5)
      tape(4.0, 0x22c55e, 7.0, -0.5, Math.PI / 2);

      // 末端卸货区域块(合格区 + 划痕区两个终点)
      const zone = (x, z, color) => {
        const m = new THREE.Mesh(
          new THREE.BoxGeometry(0.9, 0.015, 0.8),
          new THREE.MeshBasicMaterial({ color, transparent: true, opacity: 0.45 })
        );
        m.position.set(x, 0.033, z);
        scene.add(m);
      };
      zone(7.0, -2.5, 0x22c55e); // 合格区(支线后端, 左侧)
      zone(7.0, 4.5, 0xe6a23c); // 划痕区(支线前端, 右侧)

      // 地面文字标牌(两个终点)
      const labelTexture = (text, color) => {
        const cv = document.createElement('canvas');
        cv.width = 512; cv.height = 128;
        const ctx = cv.getContext('2d');
        ctx.fillStyle = 'rgba(10, 16, 24, 0.82)';
        ctx.fillRect(4, 4, cv.width - 8, cv.height - 8);
        ctx.strokeStyle = color;
        ctx.lineWidth = 6;
        ctx.strokeRect(4, 4, cv.width - 8, cv.height - 8);
        ctx.font = 'bold 58px "Microsoft YaHei", sans-serif';
        ctx.textAlign = 'center';
        ctx.textBaseline = 'middle';
        ctx.fillStyle = color;
        ctx.fillText(text, cv.width / 2, cv.height / 2 + 2);
        const tex = new THREE.CanvasTexture(cv);
        tex.colorSpace = THREE.SRGBColorSpace;
        return tex;
      };
      const floorLabel = (text, color, x, z, w = 0.9, h = 0.225) => {
        const mat = new THREE.MeshBasicMaterial({
          map: labelTexture(text, color),
          transparent: true,
          depthWrite: false,
          side: THREE.DoubleSide
        });
        const mesh = new THREE.Mesh(new THREE.PlaneGeometry(w, h), mat);
        mesh.position.set(x, 0.05, z);
        mesh.rotation.x = Math.PI / 2;
        scene.add(mesh);
      };
      floorLabel('合格区', '#67C23A', 7.0, -2.5);
      floorLabel('划痕区', '#E6A23C', 7.0, 4.5);

      // 使用普通变量存储 Three.js 核心对象及关节节点，避免 Vue 响应式污染
      let model = null;
      let robotArm = null;
      this._jointNodes = {};

      const loader = new GLTFLoader();

      // 加载 AGV 小车模型
      loader.load('/model/base_basic_pbr.glb', (gltf) => {
        model = gltf.scene;
        this._agvModel = model; // 绑定到实例上以便进行动画控制
        
        // 初始位置：放置在起点上料区 (X: -7)
        model.position.set(-7, 0.03, 1.5);
        
        model.scale.set(2, 2, 2); // 放大模型的尺寸 (之前是 0.8)
        
        // 车头正对行驶方向(+X)，与直线轨道保持一致
        model.rotation.y = 0;
        
        scene.add(model);
      }, undefined, (error) => {
        console.error('Error loading device model:', error);
      });

      // 加载机械臂模型 (Blender 已重建好父子关节的 jixie_jointed.glb)
      // 层级: ROOT -> J_Turntable -> J_Elbow -> J_Head_A -> J_Camera
      loader.load('/model/jixie_jointed.glb', (gltf) => {
        robotArm = gltf.scene;
        this._jointNodes = {};

        robotArm.traverse((child) => {
          if (child.name === 'J_Turntable') {
            this._jointNodes.j1 = child;      // 转台
            child.userData.baseQuat = child.quaternion.clone();
          } else if (child.name === 'J_Elbow') {
            this._jointNodes.j2 = child;      // 肘部
            child.userData.baseQuat = child.quaternion.clone();
          } else if (child.name === 'J_Head_A') {
            this._jointNodes.headA = child;   // 头部
            child.userData.baseQuat = child.quaternion.clone();
          } else if (child.name === 'J_Camera') {
            this._jointNodes.camera = child;  // 相机挂点(左右平移 + 前后伸出)
            child.userData.baseX = child.position.x;
            child.userData.baseY = child.position.y;
            child.userData.baseZ = child.position.z;
          }
        });

        console.log("=== 绑定的关节节点 ===", this._jointNodes);

        // 将机械臂放置在场景原点
        robotArm.position.set(0, 0, 0);
        robotArm.scale.set(1.5, 1.5, 1);

        // 父子结构修复: 转台旋转只应带动上方的机械臂本体,
        // 转台下方直接挂着的立柱/外壳盒子(root00 / Part_Turntable_Column 等)
        // 属于固定底座, 不应跟着转, 统一改挂到 ROOT / Arm_Root 固定节点下
        let armRoot = robotArm;
        robotArm.traverse((obj) => {
          if (obj.name === 'ROOT' || obj.name === 'Arm_Root') armRoot = obj;
        });
        robotArm.updateMatrixWorld(true);
        const staticParts = [];
        const turntable = this._jointNodes.j1;
        if (turntable) {
          turntable.children.forEach((child) => {
            if (!child.isMesh) return;
            child.geometry.computeBoundingBox();
            const worldBox = child.geometry.boundingBox
              .clone()
              .applyMatrix4(child.matrixWorld);
            const isStaticHousing =
              child.name === 'root00' ||
              child.name === 'Part_Turntable_Column' ||
              worldBox.min.y < 1.0;
            if (isStaticHousing) staticParts.push(child);
          });
        }
        staticParts.forEach((part) => {
          armRoot.attach(part); // 保持世界位姿不变, 从转台改挂到固定底座
          console.log('机械臂父子结构修复：', part.name, '已从 J_Turntable 移到固定底座');
        });

        scene.add(robotArm);
      }, undefined, (error) => {
        console.error('Error loading robot arm model:', error);
      });

      this.agvThree = { renderer, scene, camera, controls, el };

      this.agvResizeObserver = new ResizeObserver(() => {
        const w = el.clientWidth, h = el.clientHeight;
        if (!w || !h) return;
        renderer.setSize(w, h);
        camera.aspect = w / h;
        camera.updateProjectionMatrix();
      });
      this.agvResizeObserver.observe(el);

      const animate = () => {
        this.agvRaf = requestAnimationFrame(animate);
        controls.update();

        // 每一帧将 Vue 响应式状态（角度/位移）同步到真实关节节点
        if (this._jointNodes) {
          const J = this._jointNodes;
          // 1) 转台左右: 在基础姿态上绕本地 Y 叠加偏航
          if (J.j1) {
            J.j1.quaternion
              .copy(J.j1.userData.baseQuat)
              .multiply(
                new THREE.Quaternion().setFromAxisAngle(
                  new THREE.Vector3(0, 1, 0),
                  THREE.MathUtils.degToRad(this.robotAngles.turntableYaw)
                )
              );
          }
          // 2) 肘部: 前伸/下压绕 X, 左右绕 Y, 侧倾绕 Z
          if (J.j2) {
            J.j2.quaternion
              .copy(J.j2.userData.baseQuat)
              .multiply(
                new THREE.Quaternion().setFromEuler(
                  new THREE.Euler(
                    THREE.MathUtils.degToRad(this.robotAngles.elbowPitch),
                    THREE.MathUtils.degToRad(this.robotAngles.elbowYaw),
                    -THREE.MathUtils.degToRad(this.robotAngles.elbowRoll),
                    'XYZ'
                  )
                )
              );
          }
          // 3) 头部: 下压绕 X, 左右绕 Y
          if (J.headA) {
            J.headA.quaternion
              .copy(J.headA.userData.baseQuat)
              .multiply(
                new THREE.Quaternion().setFromEuler(
                  new THREE.Euler(
                    THREE.MathUtils.degToRad(this.robotAngles.headPitch),
                    THREE.MathUtils.degToRad(this.robotAngles.headYaw),
                    0,
                    'XYZ'
                  )
                )
              );
          }
          // 4) 相机挂点: 左右平移 cameraX(米) + 向前伸出 cameraOut(米)
          if (J.camera) {
            const c = J.camera;
            c.position.set(
              c.userData.baseX + this.robotAngles.cameraX,
              c.userData.baseY,
              c.userData.baseZ - this.robotAngles.cameraOut
            );
          }
        }

        renderer.render(scene, camera);
      };
      animate();
    },
    // ==================== 机械臂上方的区块链 ====================
    /** 在机械臂正上方搭一条悬浮链：链杆 + 预置历史区块 */
    initChain(scene) {
      const group = new THREE.Group();
      group.position.set(0, CHAIN_Y, 0);
      scene.add(group);

      // 链杆：细长发光圆柱
      const rod = new THREE.Mesh(
        new THREE.CylinderGeometry(0.035, 0.035, CHAIN_SLOT * CHAIN_MAX, 16),
        new THREE.MeshBasicMaterial({ color: 0x7dd3fc, transparent: true, opacity: 0.55 })
      );
      rod.rotation.z = Math.PI / 2;
      group.add(rod);

      // 链旁说明标牌：让观众一眼看懂这排方块是“区块上链”
      const label = this.makeLabelSprite('区块上链', { fontSize: 64, height: 0.62, border: '#22d3ee' });
      label.position.set(-(CHAIN_SLOT * CHAIN_MAX) / 2 - 1.25, 0, 0);
      group.add(label);

      this._chain = { group, rod, blocks: [] };
      // 预置一串历史区块，让链一开始就是完整的
      for (let i = 0; i < CHAIN_MAX; i++) {
        this._chain.blocks.push(this.makeChainBlock(null));
      }
      this.layoutChain(false);
      // 链建好后补一次区域检查，避免初始化前已触发的步骤丢块
      this.checkZones();
    },

    /** 生成一张带底板的文字贴图精灵（始终面向相机） */
    makeLabelSprite(text, opts) {
      const o = Object.assign({
        fontSize: 64,
        padX: 34,
        padY: 16,
        height: 0.62,
        color: '#f8fafc',
        border: '#22d3ee',
        bg: 'rgba(9,16,28,0.88)'
      }, opts || {});
      const font = '700 ' + o.fontSize + 'px "Microsoft YaHei","PingFang SC",sans-serif';
      const canvas = document.createElement('canvas');
      const ctx = canvas.getContext('2d');
      ctx.font = font;
      const w = Math.ceil(ctx.measureText(text).width) + o.padX * 2;
      const h = o.fontSize + o.padY * 2 + 8;
      canvas.width = w;
      canvas.height = h;
      ctx.font = font;
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';

      // 圆角底板 + 同色描边
      const r = Math.min(20, h / 2 - 2);
      ctx.beginPath();
      ctx.moveTo(2 + r, 2);
      ctx.lineTo(w - 2 - r, 2);
      ctx.quadraticCurveTo(w - 2, 2, w - 2, 2 + r);
      ctx.lineTo(w - 2, h - 2 - r);
      ctx.quadraticCurveTo(w - 2, h - 2, w - 2 - r, h - 2);
      ctx.lineTo(2 + r, h - 2);
      ctx.quadraticCurveTo(2, h - 2, 2, h - 2 - r);
      ctx.lineTo(2, 2 + r);
      ctx.quadraticCurveTo(2, 2, 2 + r, 2);
      ctx.closePath();
      ctx.fillStyle = o.bg;
      ctx.fill();
      ctx.lineWidth = 4;
      ctx.strokeStyle = o.border;
      ctx.stroke();

      // 文字（带同色辉光）
      ctx.shadowColor = o.border;
      ctx.shadowBlur = 16;
      ctx.fillStyle = o.color;
      ctx.fillText(text, w / 2, h / 2 + 2);

      const tex = new THREE.CanvasTexture(canvas);
      tex.colorSpace = THREE.SRGBColorSpace;
      const sprite = new THREE.Sprite(new THREE.SpriteMaterial({
        map: tex,
        transparent: true,
        depthTest: false,
        depthWrite: false
      }));
      const k = o.height / h;
      sprite.scale.set(w * k, h * k, 1);
      sprite.renderOrder = 30;
      return sprite;
    },

    /** 创建一个区块：深色金属外壳 + 铆钉面板 + 发光灯条/芯片 + 散热槽 + 发光棱线 + 底部光环 */
    makeChainBlock(zone) {
      const S = CHAIN_BLOCK;
      const half = S / 2;
      const hot = !!zone;
      const accent = zone ? zone.color : 0x22d3ee;
      const holder = new THREE.Group();

      const shellMat = new THREE.MeshStandardMaterial({ color: 0x18212e, metalness: 0.85, roughness: 0.34 });
      const plateMat = new THREE.MeshStandardMaterial({
        color: 0x2c3b50,
        metalness: 0.72,
        roughness: 0.4,
        emissive: hot ? accent : 0x000000,
        emissiveIntensity: hot ? 0.35 : 0
      });
      const grooveMat = new THREE.MeshStandardMaterial({ color: 0x0a0f16, metalness: 0.4, roughness: 0.85 });
      const glowMat = new THREE.MeshBasicMaterial({ color: accent, transparent: true, opacity: hot ? 1 : 0.6 });
      const lineMat = new THREE.LineBasicMaterial({ color: accent, transparent: true, opacity: hot ? 0.95 : 0.5 });
      const haloMat = new THREE.MeshBasicMaterial({
        color: accent,
        transparent: true,
        opacity: hot ? 0.5 : 0.2,
        side: THREE.DoubleSide,
        depthWrite: false
      });

      // 外壳：硬朗小倒角金属块（不透明，避免像玻璃/果冻）
      const shell = new THREE.Mesh(new RoundedBoxGeometry(S, S, S, 2, 0.07), shellMat);
      holder.add(shell);

      // 正面面板（+z，朝向相机）+ 四角铆钉
      const front = new THREE.Mesh(new THREE.BoxGeometry(S * 0.84, S * 0.84, 0.03), plateMat);
      front.position.z = half;
      holder.add(front);
      [[-1, -1], [1, -1], [-1, 1], [1, 1]].forEach(([sx, sy]) => {
        const bolt = new THREE.Mesh(new THREE.CylinderGeometry(0.035, 0.035, 0.03, 10), grooveMat);
        bolt.rotation.x = Math.PI / 2;
        bolt.position.set(sx * S * 0.36, sy * S * 0.36, half + 0.03);
        holder.add(bolt);
      });

      // 正面：状态灯条 + 三条数据灯条 + 核心芯片
      const topBar = new THREE.Mesh(new THREE.BoxGeometry(S * 0.62, 0.035, 0.02), glowMat);
      topBar.position.set(0, S * 0.31, half + 0.03);
      holder.add(topBar);
      for (let i = 0; i < 3; i++) {
        const bar = new THREE.Mesh(new THREE.BoxGeometry(S * (0.46 - i * 0.09), 0.05, 0.02), glowMat);
        bar.position.set(-S * 0.1, S * 0.13 - i * 0.13, half + 0.03);
        holder.add(bar);
      }
      const chip = new THREE.Mesh(new THREE.BoxGeometry(S * 0.2, S * 0.2, 0.03), glowMat);
      chip.position.set(S * 0.25, -S * 0.2, half + 0.035);
      holder.add(chip);

      // 顶面：散热槽 + 状态指示灯
      for (let i = 0; i < 5; i++) {
        const slot = new THREE.Mesh(new THREE.BoxGeometry(0.06, 0.02, S * 0.66), grooveMat);
        slot.position.set((i - 2) * 0.13, half + 0.005, 0);
        holder.add(slot);
      }
      const lamp = new THREE.Mesh(new THREE.BoxGeometry(0.16, 0.03, 0.16), glowMat);
      lamp.position.set(-S * 0.3, half + 0.02, S * 0.3);
      holder.add(lamp);

      // 两侧面板
      [-1, 1].forEach(sx => {
        const side = new THREE.Mesh(new THREE.BoxGeometry(0.03, S * 0.84, S * 0.84), plateMat);
        side.position.x = sx * half;
        holder.add(side);
      });

      // 发光棱线
      const edges = new THREE.LineSegments(
        new THREE.EdgesGeometry(new THREE.BoxGeometry(S, S, S)),
        lineMat
      );
      holder.add(edges);

      // 底部光环
      const halo = new THREE.Mesh(new THREE.RingGeometry(0.6, 0.7, 48), haloMat);
      halo.rotation.x = -Math.PI / 2;
      halo.position.y = -half + 0.02;
      holder.add(halo);

      this._chain.group.add(holder);
      return { holder, mesh: shell, zone };
    },

    /** 把链上的区块重新排到以机械臂为中轴的位置 */
    layoutChain(animate) {
      const blocks = this._chain.blocks;
      const n = blocks.length;
      blocks.forEach((b, i) => {
        const x = (i - (n - 1) / 2) * CHAIN_SLOT;
        if (animate) {
          gsap.to(b.holder.position, { x, duration: 0.6, ease: 'power2.out' });
        } else {
          b.holder.position.x = x;
        }
      });
    },

    /** 移除最旧的区块（缩小后销毁） */
    removeChainBlock(block) {
      const holder = block.holder;
      gsap.to(holder.scale, {
        x: 0.01, y: 0.01, z: 0.01,
        duration: 0.4,
        ease: 'power2.in',
        onComplete: () => {
          if (!this._chain) return;
          this._chain.group.remove(holder);
          holder.traverse(o => {
            if (o.geometry) o.geometry.dispose();
            if (o.material) {
              if (o.material.map) o.material.map.dispose();
              o.material.dispose();
            }
          });
        }
      });
    },

    /** 到达一个区域：链上追加一个带颜色标记的新区块 */
    mintBlock(zoneIdx) {
      const zone = ZONE_META[zoneIdx];
      if (!zone || !this._chain) return;

      const blocks = this._chain.blocks;
      const block = this.makeChainBlock(zone);
      // 新块从链的右端上方落入
      block.holder.position.set((blocks.length / 2) * CHAIN_SLOT, 1.8, 0);
      block.holder.scale.set(0.2, 0.2, 0.2);
      blocks.push(block);

      while (blocks.length > CHAIN_MAX) {
        this.removeChainBlock(blocks.shift());
      }
      this.layoutChain(true);
      gsap.to(block.holder.position, { y: 0, duration: 0.7, ease: 'bounce.out' });
      gsap.to(block.holder.scale, { x: 1, y: 1, z: 1, duration: 0.6, ease: 'back.out(1.6)' });

      // 出块提示：新区块落位后，上方弹出大号“区块 +1”，停留后淡出
      const tip = this.makeLabelSprite('区块 +1', {
        fontSize: 104,
        padX: 40,
        padY: 20,
        height: 0.86,
        border: zone.css,
        color: '#ffffff'
      });
      tip.position.set(0, 1.0, 0);
      tip.material.opacity = 0;
      block.holder.add(tip);
      gsap.to(tip.material, { opacity: 1, duration: 0.35, delay: 0.65, ease: 'power2.out' });
      gsap.to(tip.position, { y: 1.12, duration: 0.5, delay: 0.65, ease: 'power2.out' });
      gsap.to(tip.material, { opacity: 0, duration: 0.6, delay: 2.8, ease: 'power1.in' });
      gsap.to(tip.position, { y: 1.28, duration: 0.6, delay: 2.8, ease: 'power1.in' });
      console.log('[Chain] 到达「' + zone.name + '」→ 出块');
    },

    /** 检查三个区域是否已到达：到达检测区 / 检测完成 / 分拣已完成 */
    checkZones() {
      if (!this._chain) return;
      if (!this._minted) this._minted = {};
      const s = this.steps;
      // 到达检测区（2号站）：小车到站（步骤「到达检测区」完成）才出块，工作流刚启动时不再立即出块
      if (s[1] && s[1].state === 'done' && !this._minted[0]) {
        this._minted[0] = true;
        this.mintBlock(0);
      }
      if (s[3] && s[3].state === 'done' && !this._minted[3]) {
        this._minted[3] = true;
        this.mintBlock(3);
      }
      if (s[4] && s[4].state === 'done' && !this._minted[4]) {
        this._minted[4] = true;
        this.mintBlock(4);
      }
    },

    buildIndustrialScene() {
      const group = new THREE.Group();

      const metal = new THREE.MeshStandardMaterial({ color: 0x37424f, roughness: 0.55, metalness: 0.8 });
      const orange = new THREE.MeshStandardMaterial({ color: 0xcc6a2b, roughness: 0.6, metalness: 0.1 });
      const crate = new THREE.MeshStandardMaterial({ color: 0x8a6a44, roughness: 0.9 });
      const beltMat = new THREE.MeshStandardMaterial({ color: 0x11161d, roughness: 0.95 });
      const cyanMat = new THREE.MeshStandardMaterial({ color: 0x00e5ff, emissive: 0x00e5ff, emissiveIntensity: 0.85 });

      const box = (w, h, d, mat, x, y, z) => {
        const m = new THREE.Mesh(new THREE.BoxGeometry(w, h, d), mat);
        m.position.set(x, y, z);
        group.add(m);
        return m;
      };
      // 深色工业地面(与上方主地面同色, 保证整体颜色统一)
      const ground = new THREE.Mesh(new THREE.PlaneGeometry(60, 60), new THREE.MeshStandardMaterial({ color: 0x4a5568, roughness: 0.95 }));
      ground.rotation.x = -Math.PI / 2;
      ground.position.y = -0.02;
      group.add(ground);

      // 左侧方形箱体/货架(上料区附近)
      box(0.5, 0.9, 0.5, orange, -6.2, 0.45, -0.4);
      box(0.5, 0.9, 0.5, metal, -6.2, 0.45, 0.35);
      box(1.8, 1.1, 0.5, metal, -5.6, 0.55, -2.5);
      box(0.9, 0.5, 0.4, crate, -6.0, 1.45, -2.5);
      box(1.2, 0.5, 0.4, orange, -5.4, 1.72, -2.5);

      // 工业射灯
      const spot1 = new THREE.SpotLight(0xcfe8ff, 260, 45, 0.55, 0.6);
      spot1.position.set(0, 4.5, 1.0);
      spot1.target.position.set(0, 0.6, 0);
      group.add(spot1);
      group.add(spot1.target);
      const spot2 = new THREE.SpotLight(0xffe2b8, 180, 35, 0.6, 0.7);
      spot2.position.set(2.4, 4.3, -0.8);
      spot2.target.position.set(0.4, 0.5, 0.4);
      group.add(spot2);
      group.add(spot2.target);

      return group;
    },

    disposeAgv() {
      cancelAnimationFrame(this.agvRaf);
      if (this.agvResizeObserver) this.agvResizeObserver.disconnect();
      if (this.agvThree) {
        const { renderer, scene, el } = this.agvThree;
        scene.traverse(obj => {
          if (obj.geometry) obj.geometry.dispose();
          if (obj.material) {
            if (obj.material.map) obj.material.map.dispose();
            obj.material.dispose();
          }
        });
        renderer.dispose();
        if (renderer.domElement && renderer.domElement.parentNode === el) el.removeChild(renderer.domElement);
        this.agvThree = null;
        this._jointNodes = null;
        this._chain = null;
      }
    }
  }
};
</script>

<style scoped>
.agv-page {
  padding: 10px;
  height: calc(100vh - 120px);
  box-sizing: border-box;
  overflow: hidden;
  background-color: #0c1017;
  background-image:
    radial-gradient(ellipse at 50% -10%, rgba(0, 114, 179, .28) 0%, transparent 60%),
    linear-gradient(rgba(0, 229, 255, .035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(0, 229, 255, .035) 1px, transparent 1px);
  background-size: 100% 100%, 34px 34px, 34px 34px;
}
.agv-grid {
  display: grid;
  gap: 10px;
  height: 100%;
  min-height: 0;
  min-width: 0;
  grid-template-columns: 370px minmax(0, 1fr);
  grid-template-rows: minmax(0, 1fr);
  grid-template-areas: "left flow";
}
.area-left { grid-area: left; display: flex; flex-direction: column; gap: 10px; min-height: 0; overflow-y: auto; overflow-x: hidden; }
.card-flow { grid-area: flow; display: flex; flex-direction: column; min-width: 0; min-height: 0; overflow: hidden; }
.card-flow ::v-deep .el-card__body { flex: 1; min-height: 0; overflow: hidden; }
.card-status { flex: 0 1 auto; min-height: 0; display: flex; flex-direction: column; }
.card-status ::v-deep .el-card__body { flex: 1; overflow: auto; }

.area-left ::v-deep .el-card__header { padding: 8px 12px; }
.area-left ::v-deep .el-card__body { padding: 8px 12px 10px; }
.area-left .card-header { font-size: 15px; }
.area-left .card-header > span::before { height: 13px; }

.agv-page ::v-deep .el-card {
  background: linear-gradient(180deg, rgba(23, 30, 40, .95), rgba(15, 20, 28, .95));
  border: 1px solid rgba(0, 229, 255, .16);
  border-radius: 10px;
  box-shadow: 0 6px 20px rgba(0, 0, 0, .35);
  color: #dbe4ee;
}
.agv-page ::v-deep .el-card__header { border-bottom: 1px solid rgba(0, 229, 255, .12); }
.agv-page ::v-deep .el-card__header .el-button--default {
  background: rgba(0, 229, 255, .06);
  border-color: rgba(0, 229, 255, .35);
  color: #9fd8e8;
}

.card-header { display: flex; justify-content: space-between; align-items: center; font-weight: 600; font-size: 16px; color: #e8f1fa; }
.card-header > span::before {
  content: ''; display: inline-block; width: 4px; height: 16px; margin-right: 8px;
  background: #00e5ff; border-radius: 2px; vertical-align: -2px;
  box-shadow: 0 0 8px rgba(0, 229, 255, .8);
}
.muted { color: #8fa0b3; font-size: 12px; }
.hint { margin-top: 2px; font-size: 11px; line-height: 14px; color: #75879c; }
.agv-page ::v-deep .el-form-item { margin-bottom: 5px; }
.agv-page ::v-deep .el-form-item__label { font-size: 13px; line-height: 30px; color: #aeb9c7; }
.agv-page ::v-deep .el-form-item__content { line-height: 30px; }
.agv-page ::v-deep .el-input__inner {
  font-size: 13px;
  background: #0c121b;
  border-color: #2a3542;
  color: #e8f1fa;
}
.agv-page ::v-deep .el-input__inner::placeholder { color: #5c6b7d; }
.agv-page ::v-deep .el-input-number__decrease,
.agv-page ::v-deep .el-input-number__increase {
  background: #131b26;
  border-color: #2a3542;
  color: #aeb9c7;
}
.agv-page ::v-deep .el-button { font-size: 13px; }

/* 流程图 */
.flow-wrap { height: 100%; min-height: 0; display: flex; flex-direction: column; justify-content: space-between; gap: 8px; padding: 2px 0 6px; box-sizing: border-box; overflow: auto; }
.agv-viewer {
  flex: 1; min-height: 160px; width: 100%;
  position: relative; border-radius: 12px; overflow: hidden;
  background-image: url('https://core-normal.traeapi.us/api/ide/v1/text_to_image?prompt=High-angle%20isometric%203D%20render%20of%20a%20bright%20and%20clean%20modern%20industrial%20assembly%20line%20factory%20environment%2C%20well-lit%20with%20daylight%20and%20bright%20overhead%20LEDs%2C%20white%20and%20light%20gray%20epoxy%20floor%2C%20yellow%20safety%20lines%20and%20conveyor%20belt%20tracks%20running%20across%20the%20floor%2C%20bright%20metallic%20structures%2C%20no%20robots%2C%20no%20machinery%20blocking%20the%20center%2C%20highly%20detailed%2C%20photorealistic%2C%208k%20resolution%2C%20unreal%20engine%205%20render%20style&image_size=landscape_16_9');
  background-size: cover;
  background-position: center;
  box-shadow: inset 0 0 34px rgba(34, 211, 238, .12);
  transition: box-shadow .3s, filter .3s;
}
.agv-viewer ::v-deep canvas { display: block; outline: none; }
.agv-viewer.active { box-shadow: inset 0 0 34px rgba(34, 211, 238, .25), 0 0 14px rgba(64, 158, 255, .55); }
.agv-viewer.done { box-shadow: inset 0 0 34px rgba(103, 194, 58, .18), 0 0 12px rgba(103, 194, 58, .5); }
.viewer-tag {
  position: absolute; top: 12px; left: 14px; z-index: 2;
  font-size: 14px; letter-spacing: 2px; color: #7fd4ec;
  text-shadow: 0 0 10px rgba(0, 229, 255, .6);
  pointer-events: none;
}

.flow-row { display: flex; align-items: flex-start; justify-content: center; padding: 0 10px; }
.flow-node {
  display: flex; flex-direction: column; align-items: center;
  width: 120px; flex-shrink: 0;
  cursor: pointer; user-select: none;
}
.flow-node.disabled { cursor: not-allowed; opacity: .45; }
.flow-node:hover .node-circle { border-color: #00e5ff; box-shadow: 0 0 12px rgba(0, 229, 255, .45); }
.flow-node.active:hover .node-circle { border-color: #409EFF; box-shadow: 0 0 12px rgba(64, 158, 255, .6); }
.flow-node.done:hover .node-circle { border-color: #85ce61; box-shadow: 0 0 12px rgba(103, 194, 58, .8); }
.flow-node.disabled:hover .node-circle { border-color: #3a4656; box-shadow: none; }
.node-circle {
  width: 64px; height: 64px; border-radius: 50%;
  display: flex; align-items: center; justify-content: center;
  font-size: 26px; border: 4px solid #3a4656; color: #8fa0b3; background: rgba(255, 255, 255, .04);
  transition: all .3s;
}
.flow-node.active .node-circle { border-color: #409EFF; color: #409EFF; background: rgba(64, 158, 255, .12); animation: pulse 1.2s infinite; }
.flow-node.done .node-circle { border-color: #67C23A; color: #fff; background: #67C23A; box-shadow: 0 0 14px rgba(103, 194, 58, .7); }
.node-label { margin-top: 8px; font-weight: 600; color: #dbe4ee; font-size: 16px; }
.flow-node.pending .node-label { color: #8fa0b3; }
.node-state { font-size: 14px; margin-top: 2px; color: #8fa0b3; }
.flow-node.active .node-state { color: #409EFF; }
.flow-node.done .node-state { color: #67C23A; }
.flow-arrow { flex: 1; min-width: 18px; height: 4px; background: #33404f; margin-top: 32px; position: relative; }
.flow-arrow::after { content: ''; position: absolute; right: -2px; top: -6px; border: 8px solid transparent; border-left-color: #33404f; }
.flow-arrow.lit { background: #67C23A; }
.flow-arrow.lit::after { border-left-color: #67C23A; }

@keyframes pulse {
  0% { box-shadow: 0 0 0 0 rgba(64, 158, 255, .5); }
  70% { box-shadow: 0 0 0 12px rgba(64, 158, 255, 0); }
  100% { box-shadow: 0 0 0 0 rgba(64, 158, 255, 0); }
}

/* 实时状态 */
.status-grid { display: grid; grid-template-columns: repeat(3, 1fr); grid-auto-rows: auto; align-content: start; gap: 6px; }
.status-item {
  display: flex; flex-direction: column; justify-content: center; gap: 2px;
  background: rgba(0, 229, 255, .05);
  border: 1px solid rgba(0, 229, 255, .10);
  border-radius: 6px; padding: 5px 7px;
}
.status-item .k { font-size: 12px; color: #8fa0b3; }
.status-item .v { font-size: 13px; font-weight: 600; color: #eaf3fc; }
.status-item .v.ok { color: #67C23A; }
.status-item .v.warn { color: #E6A23C; }

/* 站号配置 */
.station-cfg { display: flex; align-items: center; gap: 6px; font-weight: normal; }
.station-cfg .el-input-number { width: 78px; }

/* AGV 控制 */
.card-move ::v-deep .el-card__header { padding: 8px 12px; }
.card-move ::v-deep .el-card__body { padding: 10px 12px 12px; }
.station-btns { display: flex; gap: 10px; justify-content: center; flex-wrap: wrap; }
.station-btns .el-button { min-width: 100px; font-weight: 600; font-size: 14px; padding: 10px 16px; }
.agv-btns { display: flex; gap: 10px; justify-content: center; flex-wrap: wrap; }
.agv-btns .el-button { min-width: 140px; font-weight: 600; font-size: 15px; padding: 12px 20px; }

/* 机械臂 + 工作流合并卡片 */
.card-robot ::v-deep .el-card__header { padding: 6px 12px; }
.card-robot ::v-deep .el-card__body { padding: 8px 12px 10px; }
.robot-row { display: flex; flex-direction: column; gap: 6px; }
.robot-section { display: flex; flex-direction: column; gap: 4px; }
.section-title { font-size: 13px; font-weight: 600; color: #aeb9c7; }
.robot-btns { display: flex; gap: 8px; flex-wrap: wrap; }
.robot-btns .el-button { min-width: 90px; font-weight: 600; font-size: 14px; padding: 10px 16px; }

/* 工作流控制 */
.card-workflow ::v-deep .el-card__header { padding: 8px 12px; }
.card-workflow ::v-deep .el-card__body { padding: 10px 12px 12px; }
.workflow-btns { display: flex; gap: 8px; flex-wrap: wrap; }
.workflow-btns .el-button { min-width: 90px; font-weight: 600; font-size: 14px; padding: 10px 16px; }

/* 左侧滚动条 */
.area-left::-webkit-scrollbar { width: 4px; }
.area-left::-webkit-scrollbar-thumb { background: rgba(0, 229, 255, .2); border-radius: 2px; }
.area-left::-webkit-scrollbar-track { background: transparent; }
</style>
