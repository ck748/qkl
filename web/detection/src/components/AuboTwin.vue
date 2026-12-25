<template>
  <div class="aubo-twin">
    <div class="twin-toolbar">
      <div class="t-left">
        <i class="el-icon-cpu"></i>
        <span class="t-title">数字孪生 · 6 轴标准姿态</span>
      </div>
      <div class="t-right">
        <span class="twin-link" :class="connected ? 'is-on' : 'is-demo'">
          <span class="dot"></span>{{ connected ? '已连接 · 固定姿态' : '未连接 · 固定姿态' }}
        </span>
        <el-button size="mini" @click="toggleLabels">{{ showLabels ? '隐藏标注' : '显示标注' }}</el-button>
        <el-button size="mini" icon="el-icon-refresh-left" @click="resetView">复位视角</el-button>
      </div>
    </div>

    <div class="twin-body">
      <div class="twin-viewport" ref="viewport">
        <div v-if="!ready" class="twin-loading">正在构建数字孪生模型…</div>
        <svg ref="leaders" class="leader-layer"></svg>
        <div ref="labels" class="labels-layer"></div>
      </div>
    </div>
  </div>
</template>

<script>
import * as THREE from 'three';
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js';

// AUBO-i5 关节名称（基座 / 肩部 / 肘部 / 腕部 1-3）
const JOINT_NAMES = ['基座', '肩部', '肘部', '腕部 1', '腕部 2', '腕部 3'];

// AUBO-i5 结构参数（单位：米）
const D1 = 0.122;   // 基座到肩部轴线高度
const A2 = 0.408;   // 大臂长度
const A3 = 0.376;   // 小臂长度
const D6 = 0.094;   // 末端法兰长度

// 官方标准立姿（弧度）：大臂右上 55°、小臂左上、末端法兰朝左下；模型恒定保持该姿态，不做演示摆动
const REST_POSE = [0, 0.96, 1.309, 0, 1.6, 0];

export default {
  name: 'AuboTwin',
  props: {
    // 实时关节角仅用于页面右侧读数展示，3D 模型不跟随机械臂运动（恒定标准立姿）
    jointsRad: { type: Array, default: () => [0, 0, 0, 0, 0, 0] },
    connected: { type: Boolean, default: false }
  },
  data() {
    return {
      ready: false,
      showLabels: true,
      activeJoint: -1,
      tcpText: 'X 0.000  Y 0.000  Z 0.000',
      jointList: JOINT_NAMES.map(name => ({ name, deg: 0 }))
    };
  },
  computed: {
    barWidth() {
      return deg => {
        const pct = Math.min(100, Math.abs(deg) / 180 * 100);
        return pct.toFixed(1) + '%';
      };
    }
  },
  watch: {
    showLabels(v) {
      const layer = this.$refs.labels;
      if (layer) layer.style.display = v ? '' : 'none';
      // 引线与标签同显同隐
      const svg = this.$refs.leaders;
      if (svg) svg.style.display = v ? '' : 'none';
    }
  },
  created() {
    // 初始即标准立姿，全程恒定，不随机械臂实时角度变化
    this.current = REST_POSE.slice();
    this.labelEls = [];
    this.leaderEls = [];
    this.jointGroups = [];
    this._sides = [];
  },
  mounted() {
    this.$nextTick(() => this.initThree());
  },
  beforeDestroy() {
    this.disposeThree();
  },
  methods: {
    toggleLabels() {
      this.showLabels = !this.showLabels;
    },
    resetView() {
      this._userMoved = false;
      this.fitCamera();
    },

    // 以静止立姿的包围球为准取景，保证整只机械臂完整落在视口内
    computeBounds() {
      if (!this.robotRoot) return;
      this.robotRoot.updateMatrixWorld(true);
      const sphere = new THREE.Box3().setFromObject(this.robotRoot).getBoundingSphere(new THREE.Sphere());
      this._fitCenter = sphere.center.clone();
      this._fitRadius = sphere.radius;
    },

    // 按画布宽高比自适应相机距离，保证机械臂与 J1-J6 标注完整落在视口内
    fitCamera() {
      if (!this.camera || !this.controls) return;
      const R = this._fitRadius || 0.6;
      const center = this._fitCenter || new THREE.Vector3(0, 0.42, 0);
      const half = THREE.MathUtils.degToRad(this.camera.fov) / 2;
      const aspect = this.camera.aspect || 1;
      const dist = Math.max(R / Math.tan(half), R / (Math.tan(half) * aspect)) * 1.25;
      // 近似正面的 3/4 视角：臂身平面基本正对相机，黑色关节端盖朝向观察者
      const dir = new THREE.Vector3(0.45, 0.32, 1).normalize();
      this.controls.target.copy(center);
      this.camera.position.copy(center).addScaledVector(dir, dist);
      this.controls.maxDistance = Math.max(6, dist * 2);
      this.controls.update();
    },

    initThree() {
      const el = this.$refs.viewport;
      if (!el) return;
      const width = el.clientWidth || 640;
      const height = el.clientHeight || 420;

      const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true });
      renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
      // 第三个参数 false：只设置绘图缓冲，不设置 canvas 的 style，避免 canvas 撑开容器
      renderer.setSize(width, height, false);
      renderer.outputColorSpace = THREE.SRGBColorSpace;
      // 关闭色调映射：灰白机身按材质原色输出，避免 ACES 把外壳颜色压灰
      renderer.toneMapping = THREE.NoToneMapping;
      el.appendChild(renderer.domElement);
      this._lastW = width;
      this._lastH = height;

      const scene = new THREE.Scene();
      const camera = new THREE.PerspectiveCamera(38, width / height, 0.05, 60);

      const controls = new OrbitControls(camera, renderer.domElement);
      controls.enableDamping = true;
      controls.dampingFactor = 0.08;
      controls.minDistance = 0.6;
      controls.maxDistance = 8;
      controls.target.set(0, 0.42, 0);
      controls.addEventListener('start', () => { this._userMoved = true; });
      controls.update();

      // 灯光：受光面总辐照度约等于 π，按材质原色呈现，暗部保留层次
      scene.add(new THREE.AmbientLight(0xffffff, 1.0));
      const hemi = new THREE.HemisphereLight(0xffffff, 0x475569, 0.8);
      scene.add(hemi);
      const key = new THREE.DirectionalLight(0xffffff, 1.6);
      key.position.set(1.5, 3, 4);
      scene.add(key);
      const rim = new THREE.DirectionalLight(0x38bdf8, 0.35);
      rim.position.set(-3, 2, -2);
      scene.add(rim);

      // 地面（浅色场景：网格与底座改用浅灰，避免在白底上发黑）
      const grid = new THREE.GridHelper(4, 24, 0x94a3b8, 0xcbd5e1);
      grid.material.opacity = 0.7;
      grid.material.transparent = true;
      scene.add(grid);
      const pad = new THREE.Mesh(
        new THREE.CylinderGeometry(0.32, 0.34, 0.012, 48),
        new THREE.MeshStandardMaterial({ color: 0xcbd5e1, metalness: 0.2, roughness: 0.7 })
      );
      pad.position.y = -0.006;
      scene.add(pad);

      this.buildRobot(scene);
      this.applyJoints();
      this.computeBounds();

      this.renderer = renderer;
      this.scene = scene;
      this.camera = camera;
      this.controls = controls;
      this._userMoved = false;
      this.fitCamera();

      this.resizeObserver = new ResizeObserver(() => this.handleResize());
      this.resizeObserver.observe(el);

      this.frameCount = 0;
      const animate = () => {
        this.raf = requestAnimationFrame(animate);
        // 恒定保持官方标准立姿：模型不跟随机械臂实时关节角，也没有任何演示摆动
        for (let i = 0; i < 6; i++) {
          this.current[i] += (REST_POSE[i] - this.current[i]) * 0.12;
        }
        this.applyJoints();
        this.updateLabelPositions();

        controls.update();
        renderer.render(scene, camera);

        this.frameCount++;
        if (this.frameCount % 6 === 0) this.syncHud();
      };
      animate();
      this.ready = true;
    },

    // 关节端盖贴图：浅灰圆面 + 散热筋 + 螺钉（对齐现场 i5 实物的灰白外壳）
    makeCapTexture() {
      const size = 256;
      const c = document.createElement('canvas');
      c.width = size;
      c.height = size;
      const g = c.getContext('2d');
      g.fillStyle = '#c3c8d0';
      g.fillRect(0, 0, size, size);
      // 端盖表面的平行散热筋，只在圆内绘制
      g.strokeStyle = '#adb3bc';
      g.lineWidth = 3;
      const ccx = size / 2;
      const ccy = size / 2;
      const rr = size * 0.4;
      for (let y = ccy - rr; y <= ccy + rr; y += 14) {
        const dx = Math.sqrt(Math.max(0, rr * rr - (y - ccy) * (y - ccy)));
        g.beginPath();
        g.moveTo(ccx - dx, y);
        g.lineTo(ccx + dx, y);
        g.stroke();
      }
      g.strokeStyle = '#9aa1ab';
      g.lineWidth = 6;
      g.beginPath();
      g.arc(size / 2, size / 2, size * 0.43, 0, Math.PI * 2);
      g.stroke();
      // 四颗内六角螺钉
      g.fillStyle = '#8b929c';
      [[0.5, 0.16], [0.84, 0.5], [0.5, 0.84], [0.16, 0.5]].forEach(p => {
        g.beginPath();
        g.arc(size * p[0], size * p[1], size * 0.035, 0, Math.PI * 2);
        g.stroke();
        g.fill();
      });
      const tex = new THREE.CanvasTexture(c);
      tex.colorSpace = THREE.SRGBColorSpace;
      return tex;
    },

    // 程序化搭建 AUBO-i5 外观：灰白机身 + 浅灰关节端盖 + 淡银装饰环 + 黑色走线束 + 银色末端法兰
    buildRobot(scene) {
      const body = new THREE.MeshStandardMaterial({ color: 0xc8ccd2, metalness: 0.08, roughness: 0.55 });
      const black = new THREE.MeshStandardMaterial({ color: 0x1b1d21, metalness: 0.35, roughness: 0.5 });
      const silver = new THREE.MeshStandardMaterial({ color: 0xc5cad3, metalness: 0.85, roughness: 0.28 });
      const band = new THREE.MeshStandardMaterial({ color: 0xe3e7ee, metalness: 0.55, roughness: 0.3 });
      const capFace = new THREE.MeshStandardMaterial({ map: this.makeCapTexture(), metalness: 0.2, roughness: 0.55 });

      const mesh = (geo, mat) => new THREE.Mesh(geo, mat);

      // 关节模块：沿 Z 轴的灰白圆柱 + 两端黑色端盖
      const jointModule = (radius, length) => {
        const g = new THREE.Group();
        const shell = mesh(new THREE.CylinderGeometry(radius, radius, length, 48), body);
        shell.rotation.x = Math.PI / 2;
        g.add(shell);

        const capT = 0.016;
        const capGeo = new THREE.CylinderGeometry(radius * 1.02, radius * 1.02, capT, 48);
        const faceGeo = new THREE.CircleGeometry(radius, 48);
        [1, -1].forEach(sign => {
          const cap = mesh(capGeo, black);
          cap.rotation.x = Math.PI / 2;
          cap.position.z = sign * (length / 2 + capT / 2);
          g.add(cap);

          const face = mesh(faceGeo, capFace);
          face.position.z = sign * (length / 2 + capT + 0.0006);
          if (sign < 0) face.rotation.y = Math.PI;
          g.add(face);
        });
        return g;
      };

      // 臂管：沿局部 Y 方向的灰白胶囊体 + 根部淡银装饰环，圆头藏进两端关节壳体
      const arm = (radius, length) => {
        const holder = new THREE.Group();
        const m = mesh(new THREE.CapsuleGeometry(radius, length, 12, 32), body);
        m.position.y = length / 2;
        holder.add(m);
        const ring = mesh(new THREE.TorusGeometry(radius * 1.02, radius * 0.08, 12, 40), band);
        ring.rotation.x = Math.PI / 2;
        ring.position.y = length * 0.16;
        holder.add(ring);
        return holder;
      };

      const root = new THREE.Group();

      // 固定底座（黑色）
      const baseFlange = mesh(new THREE.CylinderGeometry(0.105, 0.11, 0.014, 48), black);
      baseFlange.position.y = 0.007;
      root.add(baseFlange);
      const baseBody = mesh(new THREE.CylinderGeometry(0.082, 0.088, 0.04, 48), black);
      baseBody.position.y = 0.034;
      root.add(baseBody);

      // J1 腰部转台（绕 Y）
      const j1 = new THREE.Group();
      j1.position.y = 0.054;
      root.add(j1);
      const collar = mesh(new THREE.CylinderGeometry(0.08, 0.08, 0.012, 48), black);
      collar.position.y = 0.006;
      j1.add(collar);
      const waist = mesh(new THREE.CylinderGeometry(0.076, 0.078, 0.062, 48), body);
      waist.position.y = 0.043;
      j1.add(waist);

      // J2 肩部（绕 Z），肩部轴线高度 = 0.054 + 0.068 = D1
      const j2 = new THREE.Group();
      j2.position.y = 0.068;
      j1.add(j2);
      j2.add(jointModule(0.072, 0.15));
      j2.add(arm(0.05, A2));

      // J3 肘部（绕 Z）
      const j3 = new THREE.Group();
      j3.position.y = A2;
      j2.add(j3);
      j3.add(jointModule(0.062, 0.13));
      j3.add(arm(0.044, A3 - 0.08));

      // J4 腕部 1（绕小臂轴 Y）
      const j4 = new THREE.Group();
      j4.position.y = A3 - 0.06;
      j3.add(j4);
      const wrist1 = mesh(new THREE.CylinderGeometry(0.048, 0.05, 0.1, 40), body);
      wrist1.position.y = 0.03;
      j4.add(wrist1);
      const wrist1Cap = mesh(new THREE.CylinderGeometry(0.051, 0.051, 0.014, 40), black);
      wrist1Cap.position.y = 0.087;
      j4.add(wrist1Cap);

      // J5 腕部 2（绕 Z）
      const j5 = new THREE.Group();
      j5.position.y = 0.09;
      j4.add(j5);
      j5.add(jointModule(0.045, 0.12));

      // J6 腕部 3 / 末端法兰（绕 Y）
      const j6 = new THREE.Group();
      j6.position.y = 0.03;
      j5.add(j6);
      const flangeRing = mesh(new THREE.CylinderGeometry(0.043, 0.043, 0.018, 40), black);
      flangeRing.position.y = 0.009;
      j6.add(flangeRing);
      const flange = mesh(new THREE.CylinderGeometry(0.039, 0.041, D6 - 0.018, 40), silver);
      flange.position.y = 0.018 + (D6 - 0.018) / 2;
      j6.add(flange);
      const toolCap = mesh(new THREE.CylinderGeometry(0.03, 0.034, 0.022, 32), black);
      toolCap.position.y = D6 + 0.011;
      j6.add(toolCap);

      // TCP 参考点
      this.tcpPoint = new THREE.Object3D();
      this.tcpPoint.position.set(0, D6 + 0.022, 0);
      j6.add(this.tcpPoint);

      this.jointGroups = [j1, j2, j3, j4, j5, j6];

      // J1-J6 标注：标签排在视口左右两侧的固定槽位，用引线连到对应关节
      const layer = this.$refs.labels;
      const svg = this.$refs.leaders;
      const SVG_NS = 'http://www.w3.org/2000/svg';
      this.leaderEls = [];
      this.jointGroups.forEach((group, i) => {
        const el = document.createElement('div');
        el.className = 'joint-label';
        el.innerHTML =
          '<span class="jl-tag">J' + (i + 1) + '</span>' +
          '<span class="jl-val">0.0°</span>';
        if (layer) layer.appendChild(el);
        this.labelEls.push(el);

        const line = document.createElementNS(SVG_NS, 'line');
        const dot = document.createElementNS(SVG_NS, 'circle');
        dot.setAttribute('r', '6');
        if (svg) { svg.appendChild(line); svg.appendChild(dot); }
        this.leaderEls.push({ line, dot });
      });

      scene.add(root);
      this.robotRoot = root;
    },

    // 把当前关节角（弧度）应用到 6 个关节节点
    applyJoints() {
      const g = this.jointGroups;
      if (!g || g.length < 6) return;
      const q = this.current;
      g[0].rotation.y = q[0];
      g[1].rotation.z = -Math.PI / 2 + q[1];  // 零位：大臂水平前伸
      g[2].rotation.z = q[2];
      g[3].rotation.y = q[3];
      g[4].rotation.z = q[4];
      g[5].rotation.y = q[5];
    },

    // 标签位置（屏幕空间）：标签排在视口左右两侧的固定槽位，用引线连到对应关节。
    // 腕部 J4/J5/J6 与腰部 J1/J2 在空间上几乎重合，贴着关节外推必然叠成一列，
    // 所以改为“标签排两侧 + 引线指关节”，同侧标签始终保持固定间距。
    updateLabelPositions() {
      if (!this.camera || !this.jointGroups || this.jointGroups.length < 6) return;
      const w = this._lastW;
      const h = this._lastH;
      if (!w || !h || !this.labelEls.length) return;

      const LW = 72;   // 标签占位宽（与 CSS 里的固定宽度一致）
      const LH = 22;   // 标签占位高
      const GAP = 28;  // 同侧标签最小垂直间距
      const MARGIN = 8;
      const MIN_SEP = 26; // 锚点（引线终点）两两最小间距

      if (!this._proj) this._proj = new THREE.Vector3();
      const v = this._proj;

      const items = [];
      for (let i = 0; i < 6; i++) {
        this.jointGroups[i].getWorldPosition(v);
        v.project(this.camera);
        items.push({
          i,
          sx: (v.x * 0.5 + 0.5) * w,
          sy: (-v.y * 0.5 + 0.5) * h,
          ax: 0,
          ay: 0,
          side: 0,
          lx: 0,
          ly: 0
        });
      }

      // 锚点 = 关节投影点。多个关节在屏幕上几乎重合（例如 J5/J6 只隔十来个像素），
      // 直接连线看起来就是“几条线指向同一处”，所以把锚点互相推开到 MIN_SEP 以上，
      // 推完仍然贴在各自关节附近。
      items.forEach(it => { it.ax = it.sx; it.ay = it.sy; });
      for (let iter = 0; iter < 30; iter++) {
        let moved = false;
        for (let a = 0; a < items.length; a++) {
          for (let b = a + 1; b < items.length; b++) {
            const A = items[a];
            const B = items[b];
            const dx = B.ax - A.ax;
            const dy = B.ay - A.ay;
            const d = Math.hypot(dx, dy);
            if (d >= MIN_SEP) continue;
            let ux = 0;
            let uy = 1;
            if (d > 0.01) { ux = dx / d; uy = dy / d; }
            const push = (MIN_SEP - d) / 2;
            A.ax -= ux * push; A.ay -= uy * push;
            B.ax += ux * push; B.ay += uy * push;
            moved = true;
          }
        }
        if (!moved) break;
      }
      items.forEach(it => {
        it.ax = Math.min(Math.max(it.ax, MARGIN), w - MARGIN);
        it.ay = Math.min(Math.max(it.ay, MARGIN), h - MARGIN);
      });

      // 分侧：按关节屏幕 x 的中位数切，左右各 3 个，避免全挤在同一侧。
      // 带滞回：离分界线不足 HYST 时沿用上一帧的侧别，防止相邻关节在分界线附近来回跳。
      const sorted = items.map(it => it.sx).sort((a, b) => a - b);
      const mid = (sorted[2] + sorted[3]) / 2;
      const HYST = 12;
      items.forEach(it => {
        let side = it.sx < mid ? -1 : 1;
        const prev = this._sides[it.i];
        if (prev && Math.abs(it.sx - mid) < HYST) side = prev;
        this._sides[it.i] = side;
        it.side = side;
      });

      const minY = MARGIN + LH / 2;
      const maxY = h - MARGIN - LH / 2;

      [-1, 1].forEach(side => {
        const group = items.filter(it => it.side === side).sort((a, b) => a.ay - b.ay);
        if (!group.length) return;

        // 自上而下推开，保证相邻标签间距（初始 y 取锚点 y，引线尽量水平不交叉）
        let prev = -Infinity;
        group.forEach(it => {
          let y = Math.min(Math.max(it.ay, minY), maxY);
          if (y - prev < GAP) y = prev + GAP;
          it.ly = y;
          prev = y;
        });

        // 底部溢出时自下而上回推
        let next = Infinity;
        for (let k = group.length - 1; k >= 0; k--) {
          let y = group[k].ly;
          if (next - y < GAP) y = next - GAP;
          if (y < minY) y = minY;
          group[k].ly = y;
          next = y;
        }

        const lx = side < 0 ? MARGIN + LW / 2 : w - MARGIN - LW / 2;
        group.forEach(it => { it.lx = lx; });
      });

      for (let k = 0; k < items.length; k++) {
        const it = items[k];
        const el = this.labelEls[it.i];
        if (el) {
          el.style.transform =
            'translate(' + (it.lx - LW / 2).toFixed(1) + 'px,' + (it.ly - LH / 2).toFixed(1) + 'px)';
        }
        const lead = this.leaderEls && this.leaderEls[it.i];
        if (lead) {
          const edgeX = it.side < 0 ? it.lx + LW / 2 : it.lx - LW / 2;
          lead.line.setAttribute('x1', edgeX.toFixed(1));
          lead.line.setAttribute('y1', it.ly.toFixed(1));
          lead.line.setAttribute('x2', it.ax.toFixed(1));
          lead.line.setAttribute('y2', it.ay.toFixed(1));
          lead.dot.setAttribute('cx', it.ax.toFixed(1));
          lead.dot.setAttribute('cy', it.ay.toFixed(1));
        }
      }
    },

    // 同步侧栏与 3D 标注上的角度读数
    syncHud() {
      const deg = this.current.map(r => THREE.MathUtils.radToDeg(r));
      for (let i = 0; i < 6; i++) {
        this.jointList[i].deg = deg[i];
        const el = this.labelEls[i];
        if (el) {
          const val = el.querySelector('.jl-val');
          if (val) val.textContent = deg[i].toFixed(1) + '°';
        }
      }
      if (this.tcpPoint) {
        const v = new THREE.Vector3();
        this.tcpPoint.getWorldPosition(v);
        this.tcpText = `X ${v.x.toFixed(3)}  Y ${v.y.toFixed(3)}  Z ${v.z.toFixed(3)}`;
      }
    },

    handleResize() {
      if (this._resizeRaf) cancelAnimationFrame(this._resizeRaf);
      this._resizeRaf = requestAnimationFrame(() => {
        const el = this.$refs.viewport;
        if (!el || !this.renderer) return;
        const w = el.clientWidth;
        const h = el.clientHeight;
        if (!w || !h) return;
        if (w === this._lastW && h === this._lastH) return;
        this._lastW = w;
        this._lastH = h;
        this.renderer.setSize(w, h, false);
        this.camera.aspect = w / h;
        this.camera.updateProjectionMatrix();
        // 用户未手动转动视角时，按新宽高比重新取景，避免模型被裁切
        if (!this._userMoved) this.fitCamera();
      });
    },

    disposeThree() {
      if (this.raf) cancelAnimationFrame(this.raf);
      if (this.resizeObserver) this.resizeObserver.disconnect();
      if (this.controls) this.controls.dispose();
      if (this.renderer) {
        this.renderer.dispose();
        if (this.renderer.domElement && this.renderer.domElement.parentNode) {
          this.renderer.domElement.parentNode.removeChild(this.renderer.domElement);
        }
      }
      this.labelEls = [];
      this.jointGroups = [];
    }
  }
};
</script>

<style scoped>
.aubo-twin {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.twin-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 14px;
  border-bottom: 1px solid #e2e8f0;
}

.t-left {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 700;
  color: #0f172a;
}

.t-left i {
  color: #f97316;
}

.t-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.twin-link {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
}

.twin-link .dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: currentColor;
}

.twin-link.is-on {
  background: #ecfdf5;
  color: #059669;
  border: 1px solid #a7f3d0;
}

.twin-link.is-demo {
  background: #fffbeb;
  color: #d97706;
  border: 1px solid #fde68a;
}

.twin-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-wrap: nowrap;
  gap: 0;
}

.twin-viewport {
  position: relative;
  /* 侧栏已移除，3D 视口占满面板；高度由 flex 拉伸，页面变矮时自动收缩 */
  flex: 1 1 auto;
  min-width: 0;
  min-height: 180px;
  overflow: hidden;
  background: radial-gradient(circle at 50% 35%, #ffffff 0%, #e2e8f0 72%);
}

/* canvas 由 three.js 动态创建（不带 scoped 属性），尺寸约束见下方非 scoped 块 */

/* 引线层：位于 canvas 之上、标签层之下 */
.leader-layer {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  z-index: 1;
  pointer-events: none;
  overflow: visible;
}

/* line / circle 是 createElementNS 动态创建的，没有 scoped 属性，样式必须放下方非 scoped 块 */

.labels-layer {
  position: absolute;
  inset: 0;
  /* 必须高于 canvas：canvas 是 appendChild 到 labels-layer 之后的，
     两者都是 absolute 且无 z-index 时后插入的 canvas 会盖住标签（落在模型上的标签会被遮没） */
  z-index: 2;
  pointer-events: none;
  overflow: hidden;
}

.twin-loading {
  position: absolute;
  inset: 0;
  z-index: 3;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #64748b;
  font-size: 12px;
}

/* 3D 场景内的 J1-J6 标注（动态 DOM，样式见下方非 scoped 块） */
</style>

<style>
/* three.js / CSS2DRenderer 动态生成的节点不带 scoped 属性，需全局样式 */

/* canvas 绝对定位 + CSS 尺寸跟随容器：避免 canvas 固有尺寸（已乘 dpr）反向撑开容器，
   同时避免 ResizeObserver 反馈循环 */
.aubo-twin .twin-viewport canvas {
  position: absolute;
  top: 0;
  left: 0;
  width: 100% !important;
  height: 100% !important;
  display: block;
}

.aubo-twin .joint-label {
  position: absolute;
  left: 0;
  top: 0;
  will-change: transform;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  /* 固定宽高：必须与 updateLabelPositions 里的 LW(72) / LH(22) 一致，引线才能准确接在标签边缘 */
  width: 72px;
  height: 22px;
  box-sizing: border-box;
  padding: 0 6px;
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.95);
  border: 1px solid #f97316;
  color: #0f172a;
  font-size: 10.5px;
  white-space: nowrap;
  box-shadow: 0 2px 6px rgba(15, 23, 42, 0.14);
}

.aubo-twin .joint-label .jl-tag {
  color: #ea580c;
  font-weight: 800;
}

.aubo-twin .joint-label .jl-name {
  color: #64748b;
}

.aubo-twin .joint-label .jl-val {
  color: #0f172a;
  font-weight: 700;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}

/* 引线：浅色场景下改用深灰，在白色背景与灰白机身上都看得清；
   关节标记用空心圆环——模型自带黑色圆端盖，实心点容易和它们混在一起 */
.aubo-twin .leader-layer line {
  stroke: #334155;
  stroke-width: 1.5;
  stroke-linecap: round;
}

.aubo-twin .leader-layer circle {
  fill: rgba(249, 115, 22, 0.35);
  stroke: #334155;
  stroke-width: 1.6;
}
</style>
