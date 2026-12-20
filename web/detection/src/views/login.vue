<template>
  <div class="login-page">
    <!-- 背景装饰 -->
    <div class="bg-decor" aria-hidden="true">
      <div class="bg-photo" :style="{ backgroundImage: 'url(' + pageBg + ')' }"></div>
      <div class="grid-overlay"></div>
      <div class="glow glow-a"></div>
      <div class="glow glow-b"></div>
      <div class="glow glow-c"></div>
    </div>

    <div class="login-shell">
      <div class="login-card">
        <!-- 左侧品牌区 -->
        <aside class="brand-side">
          <!-- 工业场景背景图：机械臂 + AGV 小车 -->
          <div class="brand-photo" :style="{ backgroundImage: 'url(' + panelBg + ')' }"></div>
          <div class="brand-shade"></div>

          <div class="brand-top">
            <div class="brand-logo">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
                <path d="M10 14a4 4 0 0 0 5.66 0l3-3a4 4 0 0 0-5.66-5.66l-1 1" />
                <path d="M14 10a4 4 0 0 0-5.66 0l-3 3a4 4 0 0 0 5.66 5.66l1-1" />
              </svg>
            </div>
            <h1 class="brand-title">链证溯源系统</h1>
            <p class="brand-sub">汽车半轴多模态跨链追溯 AI 诊断</p>
          </div>

          <ul class="brand-features">
            <li>
              <span class="feat-icon"><i class="el-icon-coin"></i></span>
              <div class="feat-text">
                <strong>区块链存证溯源</strong>
                <em>生产数据上链存证，全程可追溯</em>
              </div>
            </li>
            <li>
              <span class="feat-icon"><i class="el-icon-cpu"></i></span>
              <div class="feat-text">
                <strong>产线设备实时物联</strong>
                <em>设备状态与产线数据实时接入</em>
              </div>
            </li>
            <li>
              <span class="feat-icon"><i class="el-icon-data-analysis"></i></span>
              <div class="feat-text">
                <strong>缺陷智能检测分析</strong>
                <em>AI 视觉识别缺陷并智能分级</em>
              </div>
            </li>
          </ul>

          <div class="brand-foot">
            <span class="ver-pill">V1.2.0</span>
            <span class="ver-text">工业互联网示范平台</span>
          </div>
        </aside>

        <!-- 右侧登录表单 -->
        <section class="form-side">
          <div class="form-head">
            <span class="form-badge"><i class="el-icon-lock"></i>安全登录</span>
            <h2>欢迎登录</h2>
            <p>请输入账号与密码进入系统</p>
          </div>

          <el-form
            :model="user"
            :rules="rules"
            ref="loginRef"
            label-position="top"
            class="login-form"
            autocomplete="off"
            @submit.native.prevent
            @keydown.native="userTouched = true"
            @paste.native="userTouched = true"
            @compositionstart.native="userTouched = true"
          >
            <el-form-item label="账号" prop="account">
              <el-input
                ref="accountInput"
                prefix-icon="el-icon-user"
                placeholder="请输入账号"
                v-model="user.account"
                class="login-input"
                autocomplete="off"
                :readonly="autofillLock"
                @focus="unlockAutofill"
                @keyup.enter.native="login"
              ></el-input>
            </el-form-item>

            <el-form-item label="密码" prop="pwd">
              <el-input
                ref="pwdInput"
                prefix-icon="el-icon-lock"
                show-password
                placeholder="请输入密码"
                v-model="user.pwd"
                class="login-input"
                autocomplete="new-password"
                :readonly="autofillLock"
                @focus="unlockAutofill"
                @keyup.enter.native="login"
              ></el-input>
            </el-form-item>

            <el-form-item label="验证码" prop="code">
              <div class="code-row">
                <el-input
                  placeholder="请输入验证码"
                  prefix-icon="el-icon-circle-check"
                  v-model="user.code"
                  class="login-input code-input"
                  @keyup.enter.native="login"
                ></el-input>
                <div class="code-box" title="点击刷新验证码">
                  <valid-code @update:value="getCode" />
                </div>
              </div>
            </el-form-item>

            <div class="form-meta">
              <span class="forget-password" @click="handleForgetPass">忘记密码？</span>
            </div>

            <el-button
              type="primary"
              class="login-btn"
              :loading="loading"
              @click="login"
            >{{ loading ? '登录中...' : '登 录' }}</el-button>

            <div class="form-tip">
              <i class="el-icon-warning-outline"></i>
              <span>本系统仅供授权人员使用，登录操作将被记录</span>
            </div>
          </el-form>
        </section>
      </div>

      <p class="page-foot">© 2026 链证溯源 · 质驭精工系统</p>
    </div>

    <el-dialog
      title="忘记密码"
      :visible.sync="forgetPassDialogVis"
      width="400px"
      center
      class="forget-dialog"
    >
      <div class="dialog-content">
        <i class="el-icon-info dialog-icon"></i>
        <p>请咨询系统管理员获取密码重置帮助</p>
        <p class="contact-info">联系电话：123-4567-8910</p>
      </div>
      <span slot="footer" class="dialog-footer">
        <el-button type="primary" @click="forgetPassDialogVis = false">确 定</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import ValidCode from "@/components/ValidCode.vue";
import axios from "axios";
import panelBg from "@/assets/login-industrial-panel.jpg";
import pageBg from "@/assets/login-industrial-bg.jpg";

const REMEMBER_KEY = 'login_remember_account';

export default {
  name: "Login",
  components: {
    ValidCode
  },
  data() {
    // 验证码校验
    const validateCode = (rule, value, callback) => {
      if (value === '') {
        callback(new Error('请输入验证码'))
      } else if (value.toLowerCase() !== this.code) {
        callback(new Error('验证码错误'))
      } else {
        callback()
      }
    }

    return {
      loading: false,
      // 防浏览器自动填充：初始只读，聚焦后解锁
      autofillLock: true,
      userTouched: false,
      panelBg,
      pageBg,
      forgetUserForm: {},
      forgetPassDialogVis: false,
      code: '',
      user: {
        code: '',
        account: '',
        pwd: '',
        id: 1,
        name: 'admin',
        phoneNumber: '123456789',
        email: '10@qq.com'
      },
      rules: {
        account: [
          { required: true, message: '请输入账号', trigger: 'blur' },
        ],
        pwd: [
          { required: true, message: '请输入密码', trigger: 'blur' },
        ],
        code: [
          { validator: validateCode, trigger: 'blur' }
        ],
      }
    }
  },
  mounted() {
    // 不预填账号密码：清除历史「记住账号」遗留数据，并兜底清掉浏览器自动填充
    localStorage.removeItem(REMEMBER_KEY)
    this.user.account = ''
    this.user.pwd = ''
    this.clearAutofill()
  },
  methods: {
    // 聚焦后解除只读，允许正常输入
    unlockAutofill() {
      this.autofillLock = false
    },
    // 兜底清除浏览器自带的账号密码自动填充（用户已手动输入则不再干预）
    clearAutofill() {
      const clear = () => {
        if (this.userTouched) return
        ['accountInput', 'pwdInput'].forEach(ref => {
          const comp = this.$refs[ref]
          const el = comp && comp.$el ? comp.$el.querySelector('input') : null
          if (!el || !el.value || document.activeElement === el) return
          el.value = ''
          el.dispatchEvent(new Event('input', { bubbles: true }))
        })
      }
      this.$nextTick(clear);
      const delays = [200, 600, 1200, 2500];
      delays.forEach(ms => setTimeout(clear, ms));
    },
    handleForgetPass() {
      this.forgetUserForm = {}
      this.forgetPassDialogVis = true
    },
    getCode(code) {
      this.code = code.toLowerCase();
    },
    login() {
      const user = this.user;
      const account = user.account;
      const pwd = user.pwd;

      this.$refs['loginRef'].validate((valid) => {
        if (valid) {
          this.loading = true;
          axios.post('api/login/in', { account: account, pwd: pwd })
            .then(res => {
              if (res.data.code === 200) {
                localStorage.setItem('useradmin1', JSON.stringify(this.user))
                localStorage.setItem("useradmin", JSON.stringify(res.data.data))
                this.$message.success('登录成功')
                // 登录后直接进入「全流程导览」第一个页面（情景导入）
                this.$router.push('/tour/process-3d')
              } else {
                this.$message.error(res.data.message)
              }
            })
            .catch(error => {
              this.$message.error('登录失败，请稍后重试')
              console.error('登录错误:', error)
            })
            .finally(() => {
              this.loading = false;
            })
        } else {
          this.$message.error("输入格式错误")
        }
      })
    }
  }
}
</script>

<style scoped>
.login-page {
  position: relative;
  min-height: 100vh;
  display: flex;
  box-sizing: border-box;
  padding: 24px;
  background: radial-gradient(1200px 720px at 50% 0%, #12213f 0%, #0b1220 55%, #070c18 100%);
  overflow: hidden auto;
  font-family: 'Microsoft YaHei', 'Segoe UI', sans-serif;
}

.login-page *,
.login-page *::before,
.login-page *::after {
  box-sizing: border-box;
}

/* ============ 背景装饰 ============ */
.bg-decor {
  position: absolute;
  inset: 0;
  pointer-events: none;
  overflow: hidden;
}

/* 工业场景背景图（清晰版，仅轻微压暗） */
.bg-photo {
  position: absolute;
  inset: 0;
  background-size: cover;
  background-position: center;
  background-repeat: no-repeat;
  opacity: 1;
}

.grid-overlay {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(56, 189, 248, 0.07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(56, 189, 248, 0.07) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: radial-gradient(circle at 50% 42%, #000 28%, transparent 76%);
  -webkit-mask-image: radial-gradient(circle at 50% 42%, #000 28%, transparent 76%);
}

.glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(100px);
  opacity: 0.5;
}

.glow-a {
  width: 560px;
  height: 560px;
  top: -200px;
  left: -140px;
  background: #2563eb;
  opacity: 0.2;
}

.glow-b {
  width: 480px;
  height: 480px;
  bottom: -200px;
  right: -120px;
  background: #0ea5e9;
  opacity: 0.18;
}

.glow-c {
  width: 620px;
  height: 300px;
  top: 42%;
  left: 50%;
  transform: translate(-50%, -50%);
  background: rgba(79, 70, 229, 0.5);
  opacity: 0.14;
}

/* ============ 卡片容器 ============ */
.login-shell {
  position: relative;
  z-index: 1;
  margin: auto;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
}

.login-card {
  position: relative;
  display: flex;
  width: 1000px;
  max-width: 100%;
  border-radius: 24px;
  overflow: hidden;
  background: #ffffff;
  box-shadow:
    0 0 0 1px rgba(148, 163, 184, 0.14),
    0 44px 90px -24px rgba(2, 8, 23, 0.8),
    0 18px 40px -20px rgba(2, 8, 23, 0.6);
  animation: card-in 0.6s cubic-bezier(0.16, 1, 0.3, 1);
}

/* ============ 左侧品牌 ============ */
.brand-side {
  position: relative;
  width: 440px;
  flex-shrink: 0;
  padding: 48px 44px 40px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 32px;
  color: #ffffff;
  background:
    radial-gradient(120% 90% at 100% 0%, rgba(56, 189, 248, 0.32) 0%, transparent 55%),
    radial-gradient(90% 70% at 0% 100%, rgba(37, 99, 235, 0.5) 0%, transparent 62%),
    linear-gradient(155deg, #1d4ed8 0%, #172554 56%, #0f172a 100%);
  overflow: hidden;
}

.brand-photo {
  position: absolute;
  inset: 0;
  background-size: cover;
  background-position: center;
  background-repeat: no-repeat;
}

/* 图片上方蓝色遮罩：上方更重（保证标题可读），下方更轻（露出 AGV 小车） */
.brand-shade {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(120% 90% at 100% 0%, rgba(56, 189, 248, 0.18) 0%, transparent 55%),
    linear-gradient(180deg, rgba(29, 78, 216, 0.54) 0%, rgba(23, 37, 84, 0.42) 50%, rgba(15, 23, 42, 0.3) 100%);
}

.brand-top {
  position: relative;
  z-index: 1;
}

.brand-logo {
  width: 60px;
  height: 60px;
  border-radius: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(145deg, rgba(255, 255, 255, 0.26), rgba(255, 255, 255, 0.08));
  border: 1px solid rgba(255, 255, 255, 0.28);
  box-shadow: 0 12px 26px -10px rgba(2, 8, 23, 0.6);
  margin-bottom: 26px;
}

.brand-logo svg {
  width: 30px;
  height: 30px;
  color: #ffffff;
}

.brand-title {
  margin: 0;
  font-size: 34px;
  font-weight: 800;
  letter-spacing: 1.5px;
  line-height: 1.2;
}

.brand-sub {
  margin: 14px 0 0;
  padding-left: 12px;
  border-left: 2px solid rgba(56, 189, 248, 0.85);
  font-size: 14px;
  line-height: 1.6;
  color: rgba(255, 255, 255, 0.8);
}

.brand-features {
  position: relative;
  z-index: 1;
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.brand-features li {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.12);
  transition: transform 0.25s ease, background-color 0.25s ease;
}

.brand-features li:hover {
  background: rgba(255, 255, 255, 0.14);
  transform: translateX(4px);
}

.feat-icon {
  width: 38px;
  height: 38px;
  flex-shrink: 0;
  border-radius: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  color: #ffffff;
  background: linear-gradient(145deg, rgba(56, 189, 248, 0.4), rgba(37, 99, 235, 0.4));
  border: 1px solid rgba(255, 255, 255, 0.22);
}

.feat-text strong {
  display: block;
  font-size: 14.5px;
  font-weight: 700;
  letter-spacing: 0.3px;
  color: #ffffff;
}

.feat-text em {
  display: block;
  margin-top: 3px;
  font-style: normal;
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.62);
}

.brand-foot {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.62);
}

.ver-pill {
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.2);
  color: rgba(255, 255, 255, 0.92);
  font-weight: 600;
  letter-spacing: 0.5px;
}

/* ============ 右侧表单 ============ */
.form-side {
  flex: 1;
  min-width: 0;
  padding: 46px 52px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  background:
    radial-gradient(560px 280px at 100% 0%, rgba(37, 99, 235, 0.07), transparent 70%),
    #ffffff;
}

.form-head {
  margin-bottom: 22px;
}

.form-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 26px;
  padding: 0 12px;
  margin-bottom: 14px;
  border-radius: 999px;
  background: rgba(37, 99, 235, 0.08);
  color: #2563eb;
  font-size: 12.5px;
  font-weight: 600;
}

.form-head h2 {
  margin: 0;
  font-size: 30px;
  font-weight: 800;
  letter-spacing: 0.5px;
  color: #0f172a;
}

.form-head p {
  margin: 8px 0 0;
  font-size: 14px;
  color: #64748b;
}

.login-form {
  width: 100%;
}

.login-form .el-form-item {
  margin-bottom: 18px;
}

.login-form ::v-deep .el-form-item__label {
  padding: 0 0 6px;
  line-height: 1.4;
  font-size: 13px;
  font-weight: 600;
  color: #334155;
}

.login-input ::v-deep .el-input__inner {
  height: 48px;
  line-height: 48px;
  border-radius: 12px;
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  padding-left: 44px;
  font-size: 14px;
  color: #0f172a;
  transition: border-color 0.2s ease, box-shadow 0.2s ease, background-color 0.2s ease;
}

.login-input ::v-deep .el-input__inner:hover {
  border-color: #cbd5e1;
}

.login-input ::v-deep .el-input__inner:focus {
  background: #ffffff;
  border-color: #2563eb;
  box-shadow: 0 0 0 4px rgba(37, 99, 235, 0.12);
}

.login-input ::v-deep .el-input__prefix {
  left: 16px;
  display: flex;
  align-items: center;
  color: #94a3b8;
  font-size: 17px;
}

.login-input ::v-deep .el-input__inner:focus + .el-input__prefix,
.login-input.is-focus ::v-deep .el-input__prefix {
  color: #2563eb;
}

/* 验证码 */
.code-row {
  display: flex;
  align-items: stretch;
  gap: 12px;
}

.code-input {
  flex: 1;
  min-width: 0;
}

.code-box {
  width: 132px;
  flex-shrink: 0;
  height: 48px;
  border-radius: 12px;
  border: 1px solid #e2e8f0;
  background: linear-gradient(145deg, #f8fafc 0%, #eef2f7 100%);
  overflow: hidden;
  cursor: pointer;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.code-box:hover {
  border-color: #93c5fd;
  box-shadow: 0 0 0 4px rgba(37, 99, 235, 0.08);
}

.code-box ::v-deep .valid-code-container {
  height: 100%;
  border: none;
  border-radius: 0;
  background: transparent;
  box-shadow: none;
}

.code-box ::v-deep .valid-code-container:hover {
  transform: none;
  box-shadow: none;
}

.code-row .code-box ::v-deep .valid-code-container::after {
  display: none;
}

.code-box ::v-deep .valid-code-wrapper {
  padding: 0;
}

.code-box ::v-deep .code-char {
  font-size: 24px !important;
  letter-spacing: 2px;
}

/* 忘记密码 */
.form-meta {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  margin: 2px 0 18px;
}

.forget-password {
  font-size: 13.5px;
  color: #2563eb;
  cursor: pointer;
  transition: color 0.2s ease;
}

.forget-password:hover {
  color: #1d4ed8;
  text-decoration: underline;
}

/* 登录按钮 */
.login-btn {
  position: relative;
  width: 100%;
  height: 50px;
  border: none;
  border-radius: 12px;
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 4px;
  color: #ffffff;
  background: linear-gradient(135deg, #3b82f6 0%, #2563eb 55%, #1d4ed8 100%);
  box-shadow: 0 12px 26px -10px rgba(37, 99, 235, 0.7);
  overflow: hidden;
  transition: transform 0.25s ease, box-shadow 0.25s ease;
}

.login-btn::after {
  content: '';
  position: absolute;
  top: 0;
  left: -120%;
  width: 60%;
  height: 100%;
  background: linear-gradient(100deg, transparent, rgba(255, 255, 255, 0.38), transparent);
  transform: skewX(-20deg);
  transition: left 0.6s ease;
}

.login-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 16px 30px -10px rgba(37, 99, 235, 0.8);
}

.login-btn:hover::after {
  left: 150%;
}

.login-btn:active {
  transform: translateY(0);
}

.login-btn.is-loading::after {
  display: none;
}

.form-tip {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px dashed #e2e8f0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  font-size: 12.5px;
  color: #94a3b8;
}

.form-tip i {
  font-size: 14px;
  color: #cbd5e1;
}

.page-foot {
  margin: 26px 0 0;
  font-size: 12px;
  letter-spacing: 0.5px;
  color: rgba(255, 255, 255, 0.42);
  text-align: center;
}

/* 忘记密码弹窗 */
.dialog-content {
  text-align: center;
  padding: 24px 20px 8px;
}

.dialog-icon {
  font-size: 46px;
  color: #2563eb;
  margin-bottom: 16px;
}

.dialog-content p {
  margin: 0 0 10px;
  color: #64748b;
  line-height: 1.6;
}

.contact-info {
  color: #0f172a !important;
  font-weight: 700;
  font-size: 16px;
}

.dialog-footer {
  display: flex;
  justify-content: center;
}

@keyframes card-in {
  from {
    opacity: 0;
    transform: translateY(24px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* 响应式 */
@media (max-width: 980px) {
  .login-card {
    flex-direction: column;
    width: 520px;
  }

  .brand-side {
    width: 100%;
    padding: 32px 28px;
    gap: 22px;
  }

  .brand-title {
    font-size: 28px;
  }

  .form-side {
    padding: 36px 28px;
  }
}

@media (max-width: 520px) {
  .login-page {
    padding: 20px 14px;
  }

  .login-card {
    border-radius: 18px;
  }

  .brand-side {
    padding: 26px 22px;
  }

  .brand-title {
    font-size: 24px;
  }

  .feat-text em {
    display: none;
  }

  .form-side {
    padding: 28px 22px;
  }

  .form-head h2 {
    font-size: 25px;
  }

  .code-box {
    width: 108px;
  }
}
</style>
