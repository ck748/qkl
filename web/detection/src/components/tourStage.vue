<template>
  <div class="tour-stage" :class="{ 'is-immersive': immersive }" ref="stage">
    <!-- 导览标题栏 -->
    <div class="tour-bar">
      <div class="tour-bar__brand">
        <span class="tour-badge">情景导入</span>
        <h2 class="tour-title">全流程导览</h2>
      </div>

      <nav class="tour-tabs">
        <button
          v-for="scene in scenes"
          :key="scene.key"
          type="button"
          class="tour-tab"
          :class="{ 'is-active': scene.key === activeKey }"
          @click="switchScene(scene)"
        >
          <i :class="scene.icon"></i>
          <span class="tour-tab__label">{{ scene.label }}</span>
        </button>
      </nav>

      <div class="tour-bar__actions">
        <el-button size="mini" class="tour-btn" @click="toggleImmersive">
          <i :class="immersive ? 'el-icon-close' : 'el-icon-full-screen'"></i>
          {{ immersive ? '退出全屏' : '全屏演示' }}
        </el-button>
        <el-button size="mini" type="primary" class="tour-btn" @click="enterSystem">
          <i class="el-icon-s-home"></i> 进入系统
        </el-button>
      </div>
    </div>

    <!-- 导览画面：两个页面常驻加载，切换不重载、不丢进度 -->
    <div class="tour-body">
      <iframe
        v-for="scene in scenes"
        :key="scene.key"
        class="tour-frame"
        :class="{ 'is-active': scene.key === activeKey }"
        :src="scene.url"
        :title="scene.label"
        frameborder="0"
        allow="fullscreen"
        allowfullscreen
      ></iframe>
    </div>
  </div>
</template>

<script>
const BASE = process.env.BASE_URL || '/'

const SCENES = [
  {
    key: 'process-3d',
    path: '/tour/process-3d',
    label: '生产全流程 3D',
    icon: 'el-icon-view',
    url: BASE + 'tour/full-process-3d.html'
  },
  {
    key: 'defect-chain',
    path: '/tour/defect-chain',
    label: '缺陷链上存证',
    icon: 'el-icon-share',
    url: BASE + 'tour/defect-chain.html'
  }
]

export default {
  name: 'TourStage',
  data() {
    return {
      immersive: false,
      scenes: SCENES,
      bodyOverflow: ''
    }
  },
  computed: {
    activeKey() {
      const hit = this.scenes.find(item => item.path === this.$route.path)
      return hit ? hit.key : this.scenes[0].key
    }
  },
  mounted() {
    document.addEventListener('fullscreenchange', this.onFullscreenChange)
    document.addEventListener('keydown', this.onKeydown)
  },
  beforeDestroy() {
    document.removeEventListener('fullscreenchange', this.onFullscreenChange)
    document.removeEventListener('keydown', this.onKeydown)
    this.unlockScroll()
  },
  methods: {
    switchScene(scene) {
      if (scene.path !== this.$route.path) {
        this.$router.push(scene.path)
      }
    },
    enterSystem() {
      if (this.immersive) {
        this.exitImmersive()
      }
      this.$router.push('/device-manager')
    },
    toggleImmersive() {
      if (this.immersive) {
        this.exitImmersive()
      } else {
        this.enterImmersive()
      }
    },
    enterImmersive() {
      this.immersive = true
      this.lockScroll()
      const el = this.$refs.stage
      if (el && el.requestFullscreen) {
        const req = el.requestFullscreen()
        if (req && typeof req.catch === 'function') {
          req.catch(() => {})
        }
      }
    },
    exitImmersive() {
      this.immersive = false
      this.unlockScroll()
      if (document.fullscreenElement && document.exitFullscreen) {
        document.exitFullscreen()
      }
    },
    onFullscreenChange() {
      // 浏览器全屏被 ESC 收起时，同步退出沉浸模式
      if (!document.fullscreenElement && this.immersive) {
        this.immersive = false
        this.unlockScroll()
      }
    },
    onKeydown(e) {
      // 未进入浏览器全屏、仅靠样式铺满时，ESC 同样可以退出
      if (e.key === 'Escape' && this.immersive && !document.fullscreenElement) {
        this.exitImmersive()
      }
    },
    lockScroll() {
      this.bodyOverflow = document.body.style.overflow
      document.body.style.overflow = 'hidden'
    },
    unlockScroll() {
      document.body.style.overflow = this.bodyOverflow || ''
    }
  }
}
</script>

<style scoped>
.tour-stage {
  position: relative;
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #0e1216;
  overflow: hidden;
}

/* 全屏演示：盖住主系统侧边栏/顶栏/底栏 */
.tour-stage.is-immersive,
.content-container > .tour-stage.is-immersive {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  width: 100vw;
  height: 100vh !important;
  min-height: 100vh !important;
  padding: 0 !important;
  z-index: 3000;
}

/* ============ 标题栏 ============ */
.tour-bar {
  flex: 0 0 48px;
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 0 16px;
  background: linear-gradient(180deg, #0c1c30 0%, #12233a 100%);
  border-bottom: 1px solid rgba(24, 144, 255, 0.28);
  color: #e8f0f7;
  font-family: 'Microsoft YaHei', 'Segoe UI', sans-serif;
}

.tour-bar__brand {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 0 0 auto;
}

.tour-badge {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11.5px;
  line-height: 18px;
  color: #f0c469;
  background: rgba(224, 170, 56, 0.16);
  border: 1px solid rgba(224, 170, 56, 0.45);
  white-space: nowrap;
}

.tour-title {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 1px;
  color: #ffffff;
  white-space: nowrap;
}

.tour-tabs {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 1 1 auto;
  min-width: 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.tour-tabs::-webkit-scrollbar {
  display: none;
}

.tour-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 14px;
  border-radius: 8px;
  border: 1px solid rgba(120, 160, 200, 0.28);
  background: rgba(32, 42, 52, 0.7);
  color: #b8c7d6;
  font-size: 13px;
  font-family: inherit;
  cursor: pointer;
  white-space: nowrap;
  transition: all 0.2s ease;
}

.tour-tab i {
  font-size: 14px;
}

.tour-tab:hover {
  border-color: rgba(47, 127, 212, 0.75);
  background: rgba(47, 127, 212, 0.22);
  color: #ffffff;
}

.tour-tab.is-active {
  border-color: #1890ff;
  background: linear-gradient(135deg, rgba(24, 144, 255, 0.34), rgba(114, 46, 209, 0.3));
  color: #ffffff;
  font-weight: 600;
  box-shadow: 0 2px 10px rgba(24, 144, 255, 0.28);
}

.tour-bar__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 0 0 auto;
}

.tour-btn {
  font-family: 'Microsoft YaHei', 'Segoe UI', sans-serif;
}

.tour-btn i {
  margin-right: 4px;
}

/* ============ 画面区 ============ */
.tour-body {
  position: relative;
  flex: 1 1 auto;
  min-height: 0;
  background: #0e1216;
}

.tour-frame {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  border: 0;
  opacity: 0;
  visibility: hidden;
  pointer-events: none;
  transition: opacity 0.28s ease;
}

.tour-frame.is-active {
  opacity: 1;
  visibility: visible;
  pointer-events: auto;
}
</style>
</content>