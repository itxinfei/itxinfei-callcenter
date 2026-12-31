<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage as message } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import { login } from '@/apis/auth'
import BrandMark from '@/components/BrandMark.vue'
import { setToken, setUser } from '@/utils/auth'
import { resetPermissions } from '@/utils/permission'
import { useFieldErrors } from '@/composables/useFieldErrors'
import { useDemoCaptcha } from './useDemoCaptcha'

const router = useRouter()
const route = useRoute()
const loading = ref(false)

// 演示构建（vite --mode demo，VITE_DEMO=true）启用纯前端图形码；生产构建不渲染、不校验
const isDemo = import.meta.env.VITE_DEMO === 'true'

const form = reactive({
  loginId: '',
  passWord: '',
  tenantCode: ''
})

const { input: captchaInput, canvasRef, code: captchaCode, message: captchaMsg, ok: captchaOk, refresh: refreshCaptcha, check: checkCaptcha } =
  useDemoCaptcha()

onMounted(() => {
  if (isDemo) refreshCaptcha()
})

if (typeof window !== 'undefined' && /^(localhost|127\.0\.0\.1)$/.test(window.location.hostname)) {
  ;(window as any).__DEMO_CAPTCHA_CODE__ = () => captchaCode.value
}

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

async function onSubmit() {
  resetFieldErrors()
  // 演示模式：先强制校验手动输入的图形码，通过后才走原登录流程
  if (isDemo && !checkCaptcha()) return
  if (!form.loginId.trim()) {
    failField('loginId', '请输入账号')
    return
  }
  if (!form.passWord) {
    failField('passWord', '请输入密码')
    return
  }
  if (!form.tenantCode.trim()) {
    failField('tenantCode', '请输入租户编码')
    return
  }
  loading.value = true
  try {
    const res = await login({
      loginId: form.loginId.trim(),
      passWord: form.passWord,
      tenantCode: form.tenantCode.trim() || undefined
    })
    setToken(res.data.accessToken)
    setUser({ loginId: form.loginId, tenantCode: form.tenantCode })
    resetPermissions()
    message.success('登录成功')
    const redirect = (route.query.redirect as string) || '/dashboard'
    router.push(redirect)
  } catch (error: unknown) {
    const body = error as { msg?: string; message?: string }
    message.error(body?.msg || body?.message || '登录失败，请检查账号密码或服务是否启动')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="login__panel">
    <div class="login__card">
      <div class="login__mobile-brand">
        <BrandMark class="login__mark" />
        <span>心飞呼叫</span>
      </div>

      <p class="login__kicker">管理端登录</p>
      <h2 class="login__title">欢迎回来</h2>
      <p class="login__subtitle">使用系统账号进入呼叫中心</p>

      <el-form label-position="top" :model="form" @submit.prevent="onSubmit">
        <el-form-item label="账号" name="loginId" :error="fieldHelp('loginId')">
          <el-input v-model="form.loginId" size="large" placeholder="请输入账号" clearable>
            <template #prefix><User /></template>
          </el-input>
        </el-form-item>

        <el-form-item label="密码" name="passWord" :error="fieldHelp('passWord')">
          <el-input
            v-model="form.passWord"
            type="password"
            show-password
            size="large"
            placeholder="请输入密码"
            autocomplete="current-password"
            @keyup.enter="onSubmit"
          >
            <template #prefix><Lock /></template>
          </el-input>
        </el-form-item>

        <el-form-item label="租户编码" name="tenantCode" :error="fieldHelp('tenantCode')">
          <el-input
            v-model="form.tenantCode"
            size="large"
            placeholder="请输入租户编码，如 000000"
            clearable
          />
        </el-form-item>

        <!-- 演示模式：纯前端 canvas 图形码，必须手动输入（不预填、不可跳过）；生产模式不渲染 -->
        <el-form-item v-if="isDemo" label="图形验证码" name="demoCaptcha">
          <div class="login__captcha">
            <el-input
              v-model="captchaInput"
              size="large"
              placeholder="输入右图字符"
              autocomplete="off"
              maxlength="4"
              class="login__captcha-input"
              @keyup.enter="onSubmit"
            />
            <canvas
              ref="canvasRef"
              class="login__captcha-canvas"
              width="118"
              height="40"
              title="点击刷新验证码"
              @click="refreshCaptcha"
            ></canvas>
          </div>
          <p v-if="captchaMsg" class="login__captcha-msg" :class="{ 'is-ok': captchaOk }" role="alert">{{ captchaMsg }}</p>
        </el-form-item>

        <el-button
          type="primary"
          size="large"
          :loading="loading"
          class="login__submit xf-w-full"
          @click="onSubmit"
        >
          登录
        </el-button>
      </el-form>

      <p class="login__meta">账号由管理员统一分配，无法登录请联系系统管理员。</p>
    </div>
  </section>
</template>

<style scoped lang="less">
.login__panel {
  display: grid;
  place-items: center;
  padding: var(--xf-gap-3xl);
}

.login__card {
  width: 100%;
  max-width: 420px;
  padding: var(--xf-gap-xl);
  background: var(--xf-surface);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius);
}

.login__mobile-brand {
  display: none;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-lg);

  span {
    font-size: var(--xf-font-lg);
    font-weight: 600;
    color: var(--xf-text-1);
  }
}

.login__mark {
  flex: none;
}

.login__kicker {
  font-size: var(--xf-font-xs);
  letter-spacing: 1px;
  color: var(--xf-text-3);
}

.login__title {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-lg);
  font-weight: 600;
  color: var(--xf-text-1);
}

.login__subtitle {
  margin: var(--xf-gap-xs) 0 var(--xf-gap-lg);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

.login__submit {
  margin-top: var(--xf-gap-xs);
  height: 44px;
  border-radius: var(--xf-radius-sm);
}

.login__captcha {
  display: flex;
  gap: var(--xf-gap);
  align-items: center;
  width: 100%;

  .login__captcha-input {
    flex: 1;
    min-width: 0;
  }
}

.login__captcha-canvas {
  flex: none;
  width: 118px;
  height: 40px;
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius-sm);
  cursor: pointer;
  background: var(--xf-bg);
  display: block;
}

.login__captcha-msg {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-xs);
  line-height: 1.4;
  color: var(--xf-danger);

  &.is-ok {
    color: var(--xf-success);
  }
}

.login__meta {
  margin-top: var(--xf-gap-lg);
  font-size: var(--xf-font-xs);
  line-height: 1.7;
  color: var(--xf-text-3);
}

@media (max-width: 1280px) {
  .login__panel {
    padding: var(--xf-gap-xl);
  }
}

@media (max-width: 960px) {
  .login__panel {
    padding: var(--xf-gap-xl) var(--xf-gap-lg);
  }

  .login__mobile-brand {
    display: flex;
  }
}

@media (min-width: 1600px) {
  .login__card {
    max-width: 460px;
    padding: calc(var(--xf-gap-xl) + var(--xf-gap-xs));
  }
}

@media (max-width: 420px) {
  .login__panel {
    padding: var(--xf-gap-lg) var(--xf-gap);
  }

  .login__card {
    padding: var(--xf-gap-lg);
  }
}
</style>
