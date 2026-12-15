<template>
  <div class="login-page">
    <!-- 背景装饰 -->
    <div class="bg-decor">
      <div class="grid-overlay"></div>
      <div class="glow glow-a"></div>
      <div class="glow glow-b"></div>
    </div>

    <div class="login-card">
      <!-- 左侧品牌区 -->
      <div class="brand-side">
        <div class="brand-top">
          <div class="brand-logo">
            <i class="el-icon-connection"></i>
          </div>
          <h1 class="brand-title">链证溯源系统</h1>
          <p class="brand-sub">汽车半轴多模态跨链追溯 AI 诊断</p>
        </div>

        <ul class="brand-features">
          <li><i class="el-icon-coin"></i><span>区块链存证溯源</span></li>
          <li><i class="el-icon-cpu"></i><span>产线设备实时物联</span></li>
          <li><i class="el-icon-data-analysis"></i><span>缺陷智能检测分析</span></li>
        </ul>

        <div class="brand-foot">V1.2.0 · 工业互联网示范平台</div>
      </div>

      <!-- 右侧登录表单 -->
      <div class="form-side">
        <div class="form-head">
          <h2>欢迎登录</h2>
          <p>请输入账号与密码进入系统</p>
        </div>

        <el-form :model="user" :rules="rules" ref="loginRef" class="login-form">
          <el-form-item prop="account">
            <el-input
              prefix-icon="el-icon-user"
              placeholder="请输入账号"
              v-model="user.account"
              class="login-input"
            ></el-input>
          </el-form-item>

          <el-form-item prop="pwd">
            <el-input
              prefix-icon="el-icon-lock"
              show-password
              placeholder="请输入密码"
              v-model="user.pwd"
              class="login-input"
              @keyup.enter.native="login"
            ></el-input>
          </el-form-item>

          <el-form-item prop="code">
            <div class="code-row">
              <el-input
                placeholder="请输入验证码"
                prefix-icon="el-icon-circle-check"
                v-model="user.code"
                class="login-input code-input"
                @keyup.enter.native="login"
              ></el-input>
              <div class="code-box">
                <valid-code @update:value="getCode" />
              </div>
            </div>
          </el-form-item>

          <el-button
            type="primary"
            class="login-btn"
            :loading="loading"
            @click="login"
          >{{ loading ? '登录中...' : '登 录' }}</el-button>

          <div class="form-foot">
            <span class="forget-password" @click="handleForgetPass">忘记密码？</span>
          </div>
        </el-form>
      </div>
    </div>

    <p class="page-foot">© 2026 链证溯源 · 质驭精工系统</p>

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
      forgetUserForm: {},
      forgetPassDialogVis: false,
      code: '',
      user: {
        code: '',
        account: 'admin1',
        pwd: '123456',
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
    localStorage.setItem('useradmin1', JSON.stringify(this.user))
  },
  methods: {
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
                // 登录后直接进入设备管理页面
                this.$router.push('/device-manager')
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
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: #0b1220;
  overflow: hidden;
  font-family: 'Microsoft YaHei', 'Segoe UI', sans-serif;
}

/* ============ 背景装饰 ============ */
.bg-decor {
  position: absolute;
  inset: 0;
  pointer-events: none;
}

.grid-overlay {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(56, 189, 248, 0.06) 1px, transparent 1px),
    linear-gradient(90deg, rgba(56, 189, 248, 0.06) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: radial-gradient(circle at 50% 45%, #000 30%, transparent 78%);
  -webkit-mask-image: radial-gradient(circle at 50% 45%, #000 30%, transparent 78%);
}

.glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(90px);
  opacity: 0.5;
}

.glow-a {
  width: 520px;
  height: 520px;
  top: -160px;
  left: -120px;
  background: #2563eb;
}

.glow-b {
  width: 460px;
  height: 460px;
  bottom: -180px;
  right: -100px;
  background: #0ea5e9;
}

/* ============ 登录卡片 ============ */
.login-card {
  position: relative;
  z-index: 1;
  display: flex;
  width: 960px;
  max-width: calc(100vw - 48px);
  min-height: 560px;
  border-radius: 20px;
  overflow: hidden;
  background: #ffffff;
  box-shadow: 0 30px 70px rgba(2, 8, 23, 0.55);
  animation: card-in 0.5s ease;
}

/* 左侧品牌 */
.brand-side {
  width: 420px;
  flex-shrink: 0;
  padding: 52px 44px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  color: #ffffff;
  background:
    radial-gradient(circle at 85% 12%, rgba(56, 189, 248, 0.35) 0%, transparent 46%),
    linear-gradient(160deg, #1d4ed8 0%, #0f172a 86%);
}

.brand-logo {
  width: 56px;
  height: 56px;
  border-radius: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(255, 255, 255, 0.16);
  border: 1px solid rgba(255, 255, 255, 0.24);
  font-size: 28px;
  margin-bottom: 28px;
}

.brand-title {
  margin: 0;
  font-size: 32px;
  font-weight: 800;
  letter-spacing: 1px;
}

.brand-sub {
  margin: 12px 0 0;
  font-size: 14px;
  line-height: 1.7;
  color: rgba(255, 255, 255, 0.78);
}

.brand-features {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.brand-features li {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 14.5px;
  color: rgba(255, 255, 255, 0.9);
}

.brand-features i {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(255, 255, 255, 0.14);
  font-size: 16px;
}

.brand-foot {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.55);
  letter-spacing: 0.5px;
}

/* 右侧表单 */
.form-side {
  flex: 1;
  min-width: 0;
  padding: 56px 60px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.form-head {
  margin-bottom: 34px;
}

.form-head h2 {
  margin: 0;
  font-size: 28px;
  font-weight: 800;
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
  margin-bottom: 20px;
}

.login-input ::v-deep .el-input__inner {
  height: 46px;
  line-height: 46px;
  border-radius: 10px;
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  padding-left: 42px;
  font-size: 14px;
  color: #0f172a;
  transition: all 0.2s ease;
}

.login-input ::v-deep .el-input__inner:focus {
  background: #ffffff;
  border-color: #2563eb;
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.12);
}

.login-input ::v-deep .el-input__prefix {
  left: 14px;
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
  align-items: center;
  gap: 12px;
}

.code-input {
  flex: 1;
  min-width: 0;
}

.code-box {
  flex-shrink: 0;
  height: 46px;
  display: flex;
  align-items: center;
  padding: 0 6px;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  background: #f8fafc;
  overflow: hidden;
}

/* 登录按钮 */
.login-btn {
  width: 100%;
  height: 48px;
  margin-top: 6px;
  border: none;
  border-radius: 12px;
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 2px;
  color: #ffffff;
  background: linear-gradient(135deg, #3b82f6 0%, #1d4ed8 100%);
  box-shadow: 0 8px 20px rgba(37, 99, 235, 0.32);
  transition: all 0.25s ease;
}

.login-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 26px rgba(37, 99, 235, 0.42);
}

.login-btn:active {
  transform: translateY(0);
}

.form-foot {
  margin-top: 18px;
  text-align: center;
}

.forget-password {
  font-size: 13.5px;
  color: #64748b;
  cursor: pointer;
  transition: color 0.2s ease;
}

.forget-password:hover {
  color: #2563eb;
}

.page-foot {
  position: relative;
  z-index: 1;
  margin: 26px 0 0;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.42);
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
@media (max-width: 900px) {
  .login-card {
    flex-direction: column;
    min-height: 0;
  }

  .brand-side {
    width: 100%;
    padding: 32px 28px;
    gap: 20px;
  }

  .brand-features {
    display: none;
  }

  .form-side {
    padding: 36px 28px;
  }
}
</style>
